package com.heroes.gpt;

import android.content.Context;

/** v80.8: توافق تخطيط تلقائي (AutoPlan) مع إعدادات HEROES. */
final class Auto {
    private Auto() { }

    static boolean enabled(Context c) {
        try { return !"0".equals(Stores.setting(c, "auto_plan_enabled")); }
        catch (Throwable t) { return true; }
    }

    static void setEnabled(Context c, boolean v) {
        try { Stores.setSetting(c, "auto_plan_enabled", v ? "1" : "0"); }
        catch (Throwable ignored) { }
    }
}
