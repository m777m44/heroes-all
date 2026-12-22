package com.heroes.gpt;

import android.content.Context;

/**
 * v82.5: مركز إعدادات موحّد — واجهة مصنّفة فوق مخزن HEROES.
 * يمنع الأخطاء الشائعة: قيم مفقودة، أنواع خاطئة، مفاتيح مبعثرة.
 */
final class Prefs {

    // مفاتيح مركزية
    static final String K_ACCENT = "accent_preset";
    static final String K_SURFACE = "surface_preset";
    static final String K_TEAM_MODE = "team_mode";
    static final String K_WAKE_WORD = "wake_word_on";
    static final String K_BG_POWER = "background_shared_power";
    static final String K_AUTO_PLAN = "auto_plan_enabled";
    static final String K_KEEP_AWAKE = "keep_awake";
    static final String K_REVIEW = "auto_review_code";
    static final String K_DEEP_THINK = "deep_think_enabled";
    static final String K_LOCALE = "app_locale";

    private Prefs() { }

    // ——— قراءة مصنّفة ———

    static String str(Context c, String key, String def) {
        try {
            String v = Stores.setting(c, key);
            return (v == null || v.isEmpty()) ? def : v;
        } catch (Throwable t) { return def; }
    }

    static boolean bool(Context c, String key, boolean def) {
        try {
            String v = Stores.setting(c, key);
            if (v == null || v.isEmpty()) return def;
            return "1".equals(v) || "true".equalsIgnoreCase(v);
        } catch (Throwable t) { return def; }
    }

    static int num(Context c, String key, int def) {
        try {
            String v = Stores.setting(c, key);
            if (v == null || v.isEmpty()) return def;
            return Integer.parseInt(v.trim());
        } catch (Throwable t) { return def; }
    }

    // ——— كتابة آمنة ———

    static void set(Context c, String key, String value) {
        try { Stores.setSetting(c, key, value == null ? "" : value); } catch (Throwable ignored) { }
    }

    static void set(Context c, String key, boolean value) {
        set(c, key, value ? "1" : "0");
    }

    static void set(Context c, String key, int value) {
        set(c, key, String.valueOf(value));
    }

    static void toggle(Context c, String key, boolean def) {
        set(c, key, !bool(c, key, def));
    }

    // ——— اختصارات جاهزة ———

    static boolean keepAwake(Context c) { return bool(c, K_KEEP_AWAKE, true); }
    static boolean autoReview(Context c) { return bool(c, K_REVIEW, true); }
    static boolean wakeWord(Context c) { return bool(c, K_WAKE_WORD, false); }
    static boolean deepThink(Context c) { return bool(c, K_DEEP_THINK, false); }
    static boolean backgroundSharedPower(Context c) { return bool(c, K_BG_POWER, false); }
    static void setBackgroundSharedPower(Context c, boolean v) { set(c, K_BG_POWER, v); }
    static boolean autoPlan(Context c) { return bool(c, K_AUTO_PLAN, true); }
    static String accent(Context c) { return str(c, K_ACCENT, "heroes_orb"); }
    static String surface(Context c) { return str(c, K_SURFACE, "deep"); }
    static String teamMode(Context c) { return str(c, K_TEAM_MODE, "chat"); }

    /** تصدير كل المفاتيح المعروفة كنص — للنسخ الاحتياطي والتقارير. */
    static String dump(Context c) {
        StringBuilder sb = new StringBuilder();
        String[] keys = {K_ACCENT, K_SURFACE, K_TEAM_MODE, K_WAKE_WORD, K_BG_POWER,
                K_AUTO_PLAN, K_KEEP_AWAKE, K_REVIEW, K_DEEP_THINK, K_LOCALE};
        for (String k : keys) sb.append(k).append('=').append(str(c, k, "")).append('\n');
        return sb.toString();
    }
}
