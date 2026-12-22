package com.heroes.gpt;

import android.content.Context;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * v83.8: حدود معدّل زمنية — نافذة دقيقة/ساعة + تهدئة.
 * تكمّل Limits (الحد اليومي) بتحكّم أدق في الاندفاع.
 */
final class RateLimits {

    private static final int PER_MINUTE = 12;
    private static final int PER_HOUR = 120;
    private static final long COOLDOWN_MS = 1500L;

    private static final Deque<Long> HITS = new ArrayDeque<>();
    private static long lastHit = 0L;

    private RateLimits() { }

    private static void prune(long now) {
        while (!HITS.isEmpty() && now - HITS.peekFirst() > 3_600_000L) HITS.pollFirst();
    }

    static int perMinute(Context c) { return Prefs.num(c, "rate_per_minute", PER_MINUTE); }
    static int perHour(Context c) { return Prefs.num(c, "rate_per_hour", PER_HOUR); }
    static long cooldownMs(Context c) { return Prefs.num(c, "rate_cooldown_ms", (int) COOLDOWN_MS); }

    /** هل يمكن إرسال طلب الآن؟ يعيد 0 = نعم، أو عدد الثواني المتبقية. */
    static synchronized int waitSeconds(Context c) {
        long now = System.currentTimeMillis();
        prune(now);

        long cd = cooldownMs(c);
        if (cd > 0 && now - lastHit < cd) {
            return (int) Math.max(1, (cd - (now - lastHit)) / 1000);
        }

        int inMinute = 0;
        for (long t : HITS) if (now - t <= 60_000L) inMinute++;
        int limMin = perMinute(c);
        if (limMin > 0 && inMinute >= limMin) return 60;

        int limHour = perHour(c);
        if (limHour > 0 && HITS.size() >= limHour) return 3600;

        return 0;
    }

    /** يسجّل طلبًا تم إرساله. */
    static synchronized void hit() {
        long now = System.currentTimeMillis();
        HITS.addLast(now);
        lastHit = now;
        prune(now);
    }

    static synchronized int countLastMinute() {
        long now = System.currentTimeMillis();
        int n = 0;
        for (long t : HITS) if (now - t <= 60_000L) n++;
        return n;
    }

    static synchronized int countLastHour() {
        prune(System.currentTimeMillis());
        return HITS.size();
    }

    static synchronized void reset() {
        HITS.clear();
        lastHit = 0L;
    }

    /** وصف الحالة. */
    static String status(Context c) {
        int w = waitSeconds(c);
        if (w > 0) return "انتظر " + w + "ث (حد المعدّل)";
        return countLastMinute() + "/" + perMinute(c) + " في الدقيقة · "
                + countLastHour() + "/" + perHour(c) + " في الساعة";
    }
}
