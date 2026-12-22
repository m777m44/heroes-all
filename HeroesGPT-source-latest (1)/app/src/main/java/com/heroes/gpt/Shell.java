package com.heroes.gpt;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

/**
 * مشغّل أوامر شل حقيقي — بيستخدم /system/bin/sh الموجود في أندرويد،
 * فبيشتغل من غير روت وبدون أي مكتبة. نفس الكود بيتختبر على الكمبيوتر بـ /bin/sh.
 */
public final class Shell {

    public static final String ANDROID_SH = "/system/bin/sh";

    /** حد أقصى لحجم المخرجات عشان الذاكرة. */
    private static final int MAX_CHARS = 200_000;

    private Shell() { }

    public interface Sink {
        void onLine(String line);
    }

    public static final class Result {
        public final int exit;
        public final String out;
        public final boolean timedOut;

        Result(int exit, String out, boolean timedOut) {
            this.exit = exit;
            this.out = out;
            this.timedOut = timedOut;
        }
    }

    /** ينفّذ الأمر ويرجّع المخرجات كاملة. */
    public static Result run(String sh, String cmd, int timeoutMs) {
        final StringBuilder sb = new StringBuilder();
        int code = stream(sh, cmd, timeoutMs, new Sink() {
            @Override public void onLine(String line) {
                if (sb.length() < MAX_CHARS) sb.append(line).append('\n');
            }
        });
        return new Result(code, sb.toString(), code == -2);
    }

    /**
     * ينفّذ الأمر سطرًا بسطر. يرجّع كود الخروج، أو -1 لو الأمر فاضي،
     * أو -2 لو اتجاوز الوقت المحدد.
     */
    public static int stream(String sh, String cmd, int timeoutMs, final Sink sink) {
        if (cmd == null || cmd.trim().isEmpty()) return -1;
        Process p = null;
        Thread reader = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(sh, "-c", cmd);
            pb.redirectErrorStream(true);
            p = pb.start();
            try { p.getOutputStream().close(); } catch (Throwable ignored) { }

            final BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            reader = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        String line;
                        int count = 0;
                        while ((line = r.readLine()) != null) {
                            if (sink != null) sink.onLine(line);
                            if (++count > 20_000) break;
                        }
                    } catch (Throwable ignored) { }
                }
            }, "shell-reader");
            reader.setDaemon(true);
            reader.start();

            if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                try { reader.join(400); } catch (Throwable ignored) { }
                if (sink != null) sink.onLine("[انتهى الوقت المسموح — تم إيقاف الأمر]");
                return -2;
            }
            try { reader.join(600); } catch (Throwable ignored) { }
            return p.exitValue();
        } catch (Throwable t) {
            if (sink != null) sink.onLine("[خطأ] " + t.getClass().getSimpleName() + ": " + t.getMessage());
            return -3;
        } finally {
            if (p != null) {
                try { p.destroy(); } catch (Throwable ignored) { }
            }
        }
    }
}
