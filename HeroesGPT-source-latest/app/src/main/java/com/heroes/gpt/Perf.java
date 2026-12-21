package com.heroes.gpt;

import android.content.Context;
import android.os.SystemClock;

/** قياسات أداء حقيقية بالمللي ثانية — تُخزَّن وتُعرض في شاشة التشخيص. */
final class Perf {

    private static final String PREFIX = "perf_";
    private static final long APP_START = SystemClock.elapsedRealtime();

    private Perf() { }

    static long sinceStart() { return SystemClock.elapsedRealtime() - APP_START; }

    /** يسجّل مدة مرحلة باسمها. */
    static void mark(Context c, String key, long ms) {
        try { Stores.setSetting(c, PREFIX + key, String.valueOf(ms)); } catch (Throwable ignored) { }
    }

    static long read(Context c, String key) {
        try {
            String v = Stores.setting(c, PREFIX + key);
            return v == null || v.isEmpty() ? -1 : Long.parseLong(v);
        } catch (Throwable t) { return -1; }
    }

    /** سطر تقرير لكل مقياس. */
    static String report(Context c) {
        String[][] keys = {
                {"startup", "إقلاع التطبيق"},
                {"console", "بناء شاشة الدردشة"},
                {"skills", "تحميل 1002 مهارة"},
                {"apis", "تحميل 147 واجهة"},
                {"update_check", "فحص التحديث"},
        };
        StringBuilder sb = new StringBuilder("القياسات (مللي ثانية):\n");
        for (String[] k : keys) {
            long v = read(c, k[0]);
            sb.append("• ").append(k[1]).append(": ")
              .append(v < 0 ? "لم يُقس" : (v + " ms"))
              .append('\n');
        }
        sb.append("• منذ بدء التشغيل: ").append(sinceStart()).append(" ms\n");
        return sb.toString();
    }
}
