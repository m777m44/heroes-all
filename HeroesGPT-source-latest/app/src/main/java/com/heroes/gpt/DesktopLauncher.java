package com.heroes.gpt;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * يشغّل خدمات سطح مكتب Debian كعمليات مستقلة يملكها التطبيق،
 * فتبقى حيّة بعد انتهاء السكربت (proot يقتل أبناءه عند خروجه).
 */
final class DesktopLauncher {

    private static final List<Process> LIVE = new ArrayList<>();
    private static volatile boolean started = false;

    private DesktopLauncher() { }

    static synchronized boolean isRunning() {
        for (Process p : LIVE) {
            try { if (p.isAlive()) return true; } catch (Throwable ignored) { }
        }
        return false;
    }

    static synchronized void stop(Context c) {
        for (Process p : LIVE) {
            try { p.destroy(); } catch (Throwable ignored) { }
        }
        LIVE.clear();
        started = false;
        // نظّف أي بقايا داخل الجذر
        try {
            LinuxSandbox.runInRootfs(c, root(c),
                    "pkill -f Xvfb 2>/dev/null; pkill -f x11vnc 2>/dev/null; "
                    + "pkill -f websockify 2>/dev/null; pkill -f startxfce4 2>/dev/null; "
                    + "rm -f /tmp/.X1-lock; true", 20000L, null);
        } catch (Throwable ignored) { }
    }

    private static File root(Context c) {
        return new File(LinuxSandbox.workspaceDir(c), "debian");
    }

    /** يبدأ الخدمات الأربع كعمليات منفصلة. */
    static synchronized String start(Context c) {
        File r = root(c);
        if (!new File(r, "bin/sh").exists()) return "ROOTFS_MISSING";
        // لا نثق بالعمليات وحدها — لازم المنفذ مفتوح فعليًا
        if (isRunning() && portOpen(5900)) return "ALREADY";
        stop(c);
        StringBuilder log = new StringBuilder();
        try {
            spawn(c, r, "Xvfb :1 -screen 0 1280x720x24 -ac -nolisten tcp", "xvfb");
            Thread.sleep(3000);
            spawn(c, r, "env DISPLAY=:1 dbus-launch --exit-with-session startxfce4", "xfce");
            Thread.sleep(2500);
            spawn(c, r, "x11vnc -display :1 -forever -shared -nopw -rfbport 5900 -noxdamage -repeat -noshm", "vnc");
            Thread.sleep(3000);
            spawn(c, r, "websockify --web=/usr/share/novnc 6080 localhost:5900", "novnc");
            Thread.sleep(2000);
            started = true;
            log.append("STARTED=").append(LIVE.size()).append('\n');
        } catch (Throwable t) {
            log.append("ERR=").append(t.getClass().getSimpleName()).append('\n');
        }
        return log.toString().trim();
    }

    /** يشغّل أمرًا داخل Debian كعملية دائمة. */
    private static void spawn(Context c, File root, String guestCmd, String tag) throws Exception {
        File script = new File(c.getCacheDir(), "desk_" + tag + ".sh");
        java.io.FileOutputStream fo = new java.io.FileOutputStream(script);
        fo.write(("#!/bin/sh\n" + guestCmd + "\n").getBytes("UTF-8"));
        fo.flush();
        fo.close();

        File proot = new File(c.getApplicationInfo().nativeLibraryDir, "libproot.so");
        File loader = new File(c.getApplicationInfo().nativeLibraryDir, "libproot-loader.so");
        List<String> cmd = new ArrayList<>();
        cmd.add(proot.getAbsolutePath());
        cmd.add("--link2symlink");
        cmd.add("-0");
        cmd.add("-r");
        cmd.add(root.getAbsolutePath());
        for (String host : new String[]{"/dev", "/proc", "/sys"}) {
            if (new File(host).exists()) { cmd.add("-b"); cmd.add(host); }
        }
        cmd.add("-b");
        cmd.add(script.getAbsolutePath());
        cmd.add("-w");
        cmd.add("/root");
        cmd.add("/bin/sh");
        cmd.add(script.getAbsolutePath());

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(
                new File(c.getCacheDir(), "desk_" + tag + ".log")));
        Map<String, String> env = pb.environment();
        env.put("PROOT_LOADER", loader.getAbsolutePath());
        env.put("PROOT_TMP_DIR", c.getCacheDir().getAbsolutePath());
        env.put("HOME", "/root");
        env.put("PATH", SandboxScript.GUEST_PATH);
        LIVE.add(pb.start());
    }

    /** هل المنفذ مفتوح على 127.0.0.1؟ */
    static boolean portOpen(int port) {
        java.net.Socket s = new java.net.Socket();
        try {
            s.connect(new java.net.InetSocketAddress("127.0.0.1", port), 700);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            try { s.close(); } catch (Throwable ignored) { }
        }
    }

}
