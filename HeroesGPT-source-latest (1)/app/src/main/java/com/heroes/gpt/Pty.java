package com.heroes.gpt;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * v84.7: طرفية تفاعلية — جلسة شل طويلة العمر مع إدخال/إخراج مباشر.
 * مبنية على ProcessBuilder، بحد إخراج وحماية من الأوامر المدمّرة.
 */
final class Pty {

    private static final int MAX_LINES = 500;

    private Process proc;
    private OutputStreamWriter stdin;
    private final List<String> lines = new ArrayList<>();
    private boolean running;

    interface Listener {
        void onLine(String line);
        void onExit(int code);
    }

    /** يفتح جلسة جديدة. */
    boolean open(Context c, Listener l) {
        try {
            if (running) return true;
            ProcessBuilder pb = new ProcessBuilder("/system/bin/sh");
            try {
                java.io.File work = new java.io.File(c.getFilesDir(), "workspace");
                if (!work.exists()) work.mkdirs();
                pb.directory(work);
            } catch (Throwable ignored) { }
            pb.redirectErrorStream(true);
            proc = pb.start();
            stdin = new OutputStreamWriter(proc.getOutputStream(), "UTF-8");
            running = true;

            final Listener cb = l;
            Thread reader = new Thread(() -> {
                try {
                    BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), "UTF-8"));
                    String line;
                    while ((line = r.readLine()) != null) {
                        synchronized (lines) {
                            lines.add(line);
                            while (lines.size() > MAX_LINES) lines.remove(0);
                        }
                        if (cb != null) cb.onLine(line);
                    }
                } catch (Throwable ignored) { }
                int code = 0;
                try { code = proc.waitFor(); } catch (Throwable ignored) { }
                running = false;
                if (cb != null) cb.onExit(code);
            });
            reader.setDaemon(true);
            reader.start();
            Events.state("pty open");
            return true;
        } catch (Throwable t) { running = false; return false; }
    }

    /** ينفّذ سطرًا. */
    boolean exec(String command) {
        if (!running || stdin == null) return false;
        if (ShellRunner.isForbidden(command)) {
            append("⛔ أمر ممنوع");
            return false;
        }
        try {
            stdin.write(command == null ? "" : command);
            stdin.write("\n");
            stdin.flush();
            return true;
        } catch (Throwable t) { return false; }
    }

    private void append(String s) {
        synchronized (lines) {
            lines.add(s);
            while (lines.size() > MAX_LINES) lines.remove(0);
        }
    }

    /** آخر n سطر. */
    List<String> tail(int n) {
        synchronized (lines) {
            int from = Math.max(0, lines.size() - Math.max(1, n));
            return new ArrayList<>(lines.subList(from, lines.size()));
        }
    }

    List<String> all() { synchronized (lines) { return new ArrayList<>(lines); } }

    boolean running() { return running; }

    void close() {
        running = false;
        try { if (stdin != null) stdin.close(); } catch (Throwable ignored) { }
        try { if (proc != null) proc.destroy(); } catch (Throwable ignored) { }
        proc = null; stdin = null;
        Events.state("pty close");
    }

    void clear() { synchronized (lines) { lines.clear(); } }
}
