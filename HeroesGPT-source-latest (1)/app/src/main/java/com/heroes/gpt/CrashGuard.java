package com.heroes.gpt;

import android.content.Context;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * v80.2: تقارير أعطال محلية بلا خدمات خارجية.
 * يلتقط الاستثناءات غير المعالجة، يحفظ آخر 5 أعطال في ملف، ويعرضها داخل التطبيق.
 */
final class CrashGuard {

    private static final String FILE = "crashes.log";
    private static final int MAX_BYTES = 200_000;

    private CrashGuard() { }

    /** يثبّت المعالج — يُستدعى مرة واحدة من App.onCreate. */
    static void install(final Context ctx) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try { record(ctx, t, e); } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    private static void record(Context ctx, Thread t, Throwable e) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        sw.append("=== ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date())).append(" ===\n");
        sw.append("thread: ").append(t == null ? "?" : t.getName()).append('\n');
        e.printStackTrace(pw);
        pw.flush();
        sw.append("\n\n");

        File f = new File(ctx.getFilesDir(), FILE);
        String old = "";
        try {
            if (f.exists() && f.length() < MAX_BYTES) {
                byte[] b = new byte[(int) f.length()];
                java.io.FileInputStream in = new java.io.FileInputStream(f);
                int n = in.read(b);
                in.close();
                if (n > 0) old = new String(b, 0, n, "UTF-8");
            }
        } catch (Throwable ignored) { }
        try {
            java.io.FileWriter w = new java.io.FileWriter(f, false);
            w.write(sw.toString() + old);
            w.close();
        } catch (Throwable ignored) { }
    }

    /** آخر سجل أعطال (أو رسالة فارغة). */
    static String read(Context c) {
        try {
            File f = new File(c.getFilesDir(), FILE);
            if (!f.exists()) return "";
            byte[] b = new byte[(int) Math.min(f.length(), 60_000)];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int n = in.read(b);
            in.close();
            return n <= 0 ? "" : new String(b, 0, n, "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    static void clear(Context c) {
        try { new File(c.getFilesDir(), FILE).delete(); } catch (Throwable ignored) { }
    }
}
