package com.heroes.gpt;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * v83.5: مشغّل أوامر آمن — بديل مبسّط لـPty في buddy.
 * ينفّذ أمرًا واحدًا، بحد زمني، بسقف إخراج، وبلا أوامر مدمّرة.
 */
final class ShellRunner {

    static final int MAX_OUTPUT = 64 * 1024;   // 64KB
    static final long TIMEOUT_MS = 20_000L;

    static final class Result {
        public final int code;
        public final String out;
        public final String err;
        public final boolean timedOut;
        public final long ms;

        Result(int code, String out, String err, boolean timedOut, long ms) {
            this.code = code; this.out = out; this.err = err;
            this.timedOut = timedOut; this.ms = ms;
        }

        public boolean ok() { return code == 0 && !timedOut; }

        public String text() {
            StringBuilder sb = new StringBuilder();
            if (!out.isEmpty()) sb.append(out);
            if (!err.isEmpty()) sb.append(sb.length() > 0 ? "\n" : "").append(err);
            if (timedOut) sb.append("\n[انتهى الوقت]");
            if (sb.length() == 0) sb.append("[لا إخراج]");
            return sb.toString();
        }
    }

    private ShellRunner() { }

    /** أوامر ممنوعة — حماية من الكوارث. */
    static boolean isForbidden(String cmd) {
        if (cmd == null) return true;
        String c = cmd.toLowerCase(java.util.Locale.ROOT);
        String[] bad = {"rm -rf /", "mkfs", "dd if=", ":(){", "shutdown", "reboot",
                "> /dev/block", "chmod -R 777 /", "wipe", "format c:"};
        for (String b : bad) if (c.contains(b)) return true;
        return false;
    }

    /** ينفّذ أمرًا في مساحة عمل التطبيق. */
    static Result run(android.content.Context c, String command) {
        long t0 = System.currentTimeMillis();
        if (command == null || command.trim().isEmpty()) {
            return new Result(1, "", "أمر فارغ", false, 0);
        }
        if (isForbidden(command)) {
            Events.error("shell blocked: " + Helpers.cut(command, 40));
            return new Result(126, "", "أمر ممنوع", false, 0);
        }
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("/system/bin/sh", "-c", command);
            try {
                java.io.File work = new java.io.File(c.getFilesDir(), "workspace");
                if (!work.exists()) work.mkdirs();
                pb.directory(work);
            } catch (Throwable ignored) { }
            pb.redirectErrorStream(false);
            p = pb.start();

            StringBuilder out = new StringBuilder();
            StringBuilder err = new StringBuilder();
            Thread to = drain(p.getInputStream(), out);
            Thread te = drain(p.getErrorStream(), err);
            boolean done = p.waitFor(TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (!done) {
                p.destroyForcibly();
                to.join(500); te.join(500);
                return new Result(-1, cut(out), cut(err), true, System.currentTimeMillis() - t0);
            }
            to.join(500); te.join(500);
            int code = p.exitValue();
            Events.tool("shell exit=" + code);
            return new Result(code, cut(out), cut(err), false, System.currentTimeMillis() - t0);
        } catch (Throwable t) {
            return new Result(1, "", String.valueOf(t.getMessage()), false,
                    System.currentTimeMillis() - t0);
        } finally {
            try { if (p != null) p.destroy(); } catch (Throwable ignored) { }
        }
    }

    private static Thread drain(java.io.InputStream in, StringBuilder sink) {
        Thread th = new Thread(() -> {
            try {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
                String line;
                while ((line = r.readLine()) != null) {
                    synchronized (sink) {
                        if (sink.length() < MAX_OUTPUT) sink.append(line).append('\n');
                    }
                }
            } catch (Throwable ignored) { }
        });
        th.setDaemon(true);
        th.start();
        return th;
    }

    private static String cut(StringBuilder sb) {
        synchronized (sb) {
            String s = sb.toString();
            return s.length() > MAX_OUTPUT ? s.substring(0, MAX_OUTPUT) + "\n[…مقطوع]" : s;
        }
    }

    /** الأوامر الجاهزة المفيدة. */
    static List<String> presets() {
        List<String> l = new ArrayList<>();
        l.add("pwd");
        l.add("ls -la");
        l.add("df -h /data");
        l.add("getprop ro.build.version.release");
        l.add("dumpsys battery | head -5");
        return l;
    }
}
