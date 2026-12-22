package com.heroes.gpt;

import android.content.Context;
import android.os.PowerManager;

/**
 * v81.2: إبقاء الجهاز مستيقظًا أثناء العمل الطويل — نسخة مكتوبة لبنية HEROES
 * (بدل نسخة buddy المرتبطة بـBuddyService/Sessions/Triggers).
 */
final class KeepAwake {

    private static PowerManager.WakeLock wake;
    private static int holders = 0;

    private KeepAwake() { }

    /** يمنع النوم أثناء مهمة جارية. آمن للاستدعاء المتكرر. */
    static synchronized void acquire(Context c) {
        holders++;
        if (wake != null && wake.isHeld()) return;
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HEROES:work");
            wake.setReferenceCounted(false);
            wake.acquire(30 * 60 * 1000L);   // سقف 30 دقيقة — لا يترك الجهاز مستيقظًا للأبد
        } catch (Throwable ignored) { }
    }

    /** يُحرّر عند انتهاء آخر مهمة. */
    static synchronized void release() {
        holders = Math.max(0, holders - 1);
        if (holders > 0) return;
        try {
            if (wake != null && wake.isHeld()) wake.release();
        } catch (Throwable ignored) { }
        wake = null;
    }

    /** هل هناك مهمة تُبقي الجهاز مستيقظًا؟ */
    static synchronized boolean active() {
        try { return wake != null && wake.isHeld(); } catch (Throwable t) { return false; }
    }

    static synchronized int holders() { return holders; }
}
