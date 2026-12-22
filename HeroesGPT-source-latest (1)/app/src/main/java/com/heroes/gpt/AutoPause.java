package com.heroes.gpt;

import android.content.Context;

/**
 * v82.4: إيقاف تلقائي مؤقت للعمل عند قفل الشاشة أو انخفاض البطارية،
 * واستئناف تلقائي عند العودة — مكتوب لبنية HEROES فوق Triggers.
 */
final class AutoPause {

    private static volatile boolean paused = false;
    private static volatile String reason = "";

    private AutoPause() { }

    /** يُستدعى دوريًا من الخدمة/الشاشة — يقرر الإيقاف أو الاستئناف. */
    static synchronized void evaluate(Context c) {
        try {
            boolean wantPause;
            String why;
            if (Triggers.locked(c) || Triggers.screenOff(c)) {
                wantPause = true; why = "الشاشة مقفلة";
            } else if (Triggers.batteryLow(c) && !Triggers.charging(c)) {
                wantPause = true; why = "بطارية منخفضة";
            } else {
                wantPause = false; why = "";
            }
            if (wantPause != paused) {
                paused = wantPause;
                reason = why;
            }
        } catch (Throwable ignored) { }
    }

    static boolean paused() { return paused; }
    static String reason() { return reason; }

    /** هل نسمح ببدء مهمة جديدة الآن؟ */
    static boolean allowStart(Context c) {
        evaluate(c);
        return !paused;
    }

    /** وصف مختصر للعرض. */
    static String status() {
        return paused ? "موقوف مؤقتًا — " + reason : "يعمل";
    }
}
