package com.heroes.gpt;

import android.content.Context;
import android.util.TypedValue;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * v82.7: أدوات مساعدة مشتركة — مكتوبة لبنية HEROES.
 * كل الدوال آمنة: لا ترمي استثناءات ولا تعيد null.
 */
final class Helpers {

    private Helpers() { }

    // ——— وحدات الشاشة ———

    static int dp(Context c, float v) {
        try {
            return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                    c.getResources().getDisplayMetrics()));
        } catch (Throwable t) { return Math.round(v * 3f); }
    }

    // ——— نصوص ———

    static String cut(String s, int max) {
        if (s == null) return "";
        if (max <= 0 || s.length() <= max) return s;
        return s.substring(0, max) + "…";
    }

    static String oneLine(String s) {
        if (s == null) return "";
        return s.replace('\n', ' ').replace('\r', ' ').replaceAll("\\s+", " ").trim();
    }

    static String orEmpty(String s) { return s == null ? "" : s; }

    static boolean blank(String s) { return s == null || s.trim().isEmpty(); }

    // ——— أرقام ———

    static int toInt(String s, int def) {
        try { return Integer.parseInt(s == null ? "" : s.trim()); }
        catch (Throwable t) { return def; }
    }

    static long toLong(String s, long def) {
        try { return Long.parseLong(s == null ? "" : s.trim()); }
        catch (Throwable t) { return def; }
    }

    /** حجم مقروء: 1.2 MB · 340 KB · 87 B */
    static String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    /** مدة مقروءة: 3ث · 2د 10ث · 1س 5د */
    static String duration(long ms) {
        long s = ms / 1000;
        if (s < 60) return s + "ث";
        long m = s / 60;
        if (m < 60) return m + "د " + (s % 60) + "ث";
        return (m / 60) + "س " + (m % 60) + "د";
    }

    /** وقت منسّق من timestamp. */
    static String time(long at) {
        try {
            return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(at));
        } catch (Throwable t) { return ""; }
    }

    static String dateTime(long at) {
        try {
            return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(at));
        } catch (Throwable t) { return ""; }
    }

    /** منذ كم: «الآن» · «3د» · «2س» · «5ي» */
    static String ago(long at) {
        long d = Math.max(0, System.currentTimeMillis() - at);
        long s = d / 1000;
        if (s < 45) return "الآن";
        if (s < 3600) return (s / 60) + "د";
        if (s < 86400) return (s / 3600) + "س";
        return (s / 86400) + "ي";
    }

    // ——— منطق ———

    static int clamp(int v, int lo, int hi) { return v < lo ? lo : (v > hi ? hi : v); }

    static float clamp(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }

    static String percent(long part, long total) {
        if (total <= 0) return "0%";
        return Math.round(part * 100.0 / total) + "%";
    }
}
