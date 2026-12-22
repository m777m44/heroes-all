package com.heroes.gpt;

import java.util.HashMap;
import java.util.Map;

/**
 * v80.4: قاطع دائرة لكل مزوّد — يمنع إرسال طلبات لمزوّد معطّل لفترة،
 * ويُبعد المزوّدين البطيئين تدريجيًا. مع تأخير أسّي بين المحاولات.
 */
final class CircuitBreaker {

    private static final int FAIL_THRESHOLD = 3;        // 3 إخفاقات متتالية = فتح
    private static final long OPEN_MS = 90_000L;        // يُتجاهل 90 ثانية

    private static final Map<String, int[]> FAILS = new HashMap<>();   // key -> [fails]
    private static final Map<String, long[]> OPENED = new HashMap<>(); // key -> [openedAt]

    private CircuitBreaker() { }

    static synchronized boolean isOpen(String key) {
        long[] o = OPENED.get(key);
        if (o == null) return false;
        if (System.currentTimeMillis() - o[0] > OPEN_MS) {
            OPENED.remove(key);
            FAILS.remove(key);
            return false;
        }
        return true;
    }

    static synchronized void success(String key) {
        FAILS.remove(key);
        OPENED.remove(key);
    }

    static synchronized void failure(String key) {
        int[] f = FAILS.get(key);
        if (f == null) { f = new int[]{0}; FAILS.put(key, f); }
        f[0]++;
        if (f[0] >= FAIL_THRESHOLD) OPENED.put(key, new long[]{System.currentTimeMillis()});
    }

    /** تأخير أسّي: 400ms · 800ms · 1600ms (بحد أقصى 4 ثوانٍ). */
    static long backoff(int attempt) {
        long ms = 400L << Math.max(0, Math.min(attempt, 3));
        return Math.min(ms, 4000L);
    }

    static String key(Provider p) {
        if (p == null) return "none";
        try { return String.valueOf(p.id) + "|" + p.model; } catch (Throwable t) { return "p"; }
    }
}
