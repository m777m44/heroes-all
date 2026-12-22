package com.heroes.gpt;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * v84.3: شاشة الترحيب — خطوات أول تشغيل تُتخطّى بعد الإكمال.
 */
final class Onboarding {

    static final String S_WELCOME = "welcome";
    static final String S_PROVIDER = "provider";
    static final String S_OVERLAY = "overlay";
    static final String S_ACCESS = "access";
    static final String S_DONE = "done";

    private Onboarding() { }

    static boolean done(Context c) { return Prefs.bool(c, "onboarding_done", false); }
    static void finish(Context c) { Prefs.set(c, "onboarding_done", true); }
    static void reset(Context c) { Prefs.set(c, "onboarding_done", false); }

    /** الخطوات التي لم تُكتمل بعد. */
    static List<String> pending(Context c) {
        List<String> out = new ArrayList<>();
        try {
            if (!hasProvider(c)) out.add(S_PROVIDER);
            if (!hasOverlay(c)) out.add(S_OVERLAY);
            if (!hasAccess(c)) out.add(S_ACCESS);
        } catch (Throwable ignored) { }
        return out;
    }

    static boolean hasProvider(Context c) {
        try { return Connections.readyCount(c) > 0; } catch (Throwable t) { return false; }
    }

    static boolean hasOverlay(Context c) {
        try {
            return android.provider.Settings.canDrawOverlays(c);
        } catch (Throwable t) { return false; }
    }

    static boolean hasAccess(Context c) {
        try {
            return BuddyAccessibilityService.isEnabledInSettings(c);
        } catch (Throwable t) { return false; }
    }

    /** هل نحتاج عرض الترحيب؟ */
    static boolean shouldShow(Context c) {
        return !done(c) && !pending(c).isEmpty();
    }

    /** نص الخطوة بالعربية. */
    static String text(String step) {
        switch (step) {
            case S_PROVIDER: return "أضف مفتاح مزوّد واحدًا على الأقل (أو استخدم مزوّدًا مجانيًا بلا مفتاح).";
            case S_OVERLAY: return "اسمح بالرسم فوق التطبيقات لتظهر الفقاعة العائمة.";
            case S_ACCESS: return "فعّل خدمة الوصول حتى يستطيع الوكيل التحكّم في الهاتف.";
            case S_WELCOME: return "مرحبًا بك في HEROES GPT — مساعد يعمل على جهازك.";
            default: return "كل شيء جاهز.";
        }
    }

    /** نسبة الإنجاز 0..100. */
    static int progress(Context c) {
        int total = 3, ok = 0;
        try {
            if (hasProvider(c)) ok++;
            if (hasOverlay(c)) ok++;
            if (hasAccess(c)) ok++;
        } catch (Throwable ignored) { }
        return Math.round(ok * 100f / total);
    }

    /** ملخص للعرض. */
    static String summary(Context c) {
        List<String> p = pending(c);
        if (p.isEmpty()) return "✅ كل الإعدادات مكتملة — " + progress(c) + "%";
        StringBuilder sb = new StringBuilder("متبقٍ " + p.size() + " خطوة (" + progress(c) + "%):\n");
        for (String s : p) sb.append("• ").append(text(s)).append('\n');
        return sb.toString();
    }
}
