package com.heroes.gpt;

import android.content.Context;

import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v83.4: عدّاد استهلاك لكل مزوّد مع حدود يومية — مكتوب لبنية HEROES.
 * يمنع تجاوز الحد، ويصف الحالة للوكيل قبل أي طلب.
 */
final class Usage {

    private static final String KEY = "usage_counters";
    static final int DEFAULT_DAILY_LIMIT = 200;

    static final class Stat {
        public int calls;
        public int failures;
        public long chars;
        public long lastAt;

        public int successes() { return Math.max(0, calls - failures); }
    }

    private Usage() { }

    private static String day() {
        return new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                .format(new java.util.Date());
    }

    private static JSONObject load(Context c) {
        try {
            String raw = Stores.setting(c, KEY);
            if (raw == null || raw.trim().isEmpty()) return new JSONObject();
            return new JSONObject(raw);
        } catch (Throwable t) { return new JSONObject(); }
    }

    private static void save(Context c, JSONObject o) {
        try { Stores.setSetting(c, KEY, o.toString()); } catch (Throwable ignored) { }
    }

    /** يسجّل طلبًا لمزوّد. */
    static synchronized void record(Context c, String provider, boolean ok, int chars) {
        try {
            JSONObject root = load(c);
            String d = day();
            JSONObject today = root.optJSONObject(d);
            if (today == null) { today = new JSONObject(); root.put(d, today); }
            JSONObject s = today.optJSONObject(provider == null ? "?" : provider);
            if (s == null) { s = new JSONObject(); today.put(provider == null ? "?" : provider, s); }
            s.put("calls", s.optInt("calls") + 1);
            if (!ok) s.put("failures", s.optInt("failures") + 1);
            s.put("chars", s.optLong("chars") + Math.max(0, chars));
            s.put("lastAt", System.currentTimeMillis());
            // احتفظ بآخر 7 أيام فقط
            if (root.length() > 7) {
                java.util.Iterator<String> it = root.keys();
                java.util.List<String> keys = new java.util.ArrayList<>();
                while (it.hasNext()) keys.add(it.next());
                java.util.Collections.sort(keys);
                for (int i = 0; i < keys.size() - 7; i++) root.remove(keys.get(i));
            }
            save(c, root);
        } catch (Throwable ignored) { }
    }

    /** استهلاك اليوم لمزوّد. */
    static Stat today(Context c, String provider) {
        Stat st = new Stat();
        try {
            JSONObject today = load(c).optJSONObject(day());
            if (today == null) return st;
            JSONObject s = today.optJSONObject(provider == null ? "?" : provider);
            if (s == null) return st;
            st.calls = s.optInt("calls");
            st.failures = s.optInt("failures");
            st.chars = s.optLong("chars");
            st.lastAt = s.optLong("lastAt");
        } catch (Throwable ignored) { }
        return st;
    }

    /** كل مزوّدي اليوم. */
    static Map<String, Stat> todayAll(Context c) {
        Map<String, Stat> out = new LinkedHashMap<>();
        try {
            JSONObject today = load(c).optJSONObject(day());
            if (today == null) return out;
            java.util.Iterator<String> it = today.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject s = today.optJSONObject(k);
                if (s == null) continue;
                Stat st = new Stat();
                st.calls = s.optInt("calls");
                st.failures = s.optInt("failures");
                st.chars = s.optLong("chars");
                st.lastAt = s.optLong("lastAt");
                out.put(k, st);
            }
        } catch (Throwable ignored) { }
        return out;
    }

    static int limit(Context c) {
        return Prefs.num(c, "usage_daily_limit", DEFAULT_DAILY_LIMIT);
    }

    /** هل تجاوز المزوّد حده اليومي؟ */
    static boolean overLimit(Context c, String provider) {
        int lim = limit(c);
        if (lim <= 0) return false;   // 0 = بلا حد
        return today(c, provider).calls >= lim;
    }

    /** نسبة الاستهلاك 0..100. */
    static int percent(Context c, String provider) {
        int lim = limit(c);
        if (lim <= 0) return 0;
        return Math.min(100, Math.round(today(c, provider).calls * 100f / lim));
    }

    static void reset(Context c) {
        try { Stores.setSetting(c, KEY, "{}"); } catch (Throwable ignored) { }
    }

    /** تقرير نصي. */
    static String report(Context c) {
        Map<String, Stat> all = todayAll(c);
        if (all.isEmpty()) return "لا استهلاك اليوم.";
        StringBuilder sb = new StringBuilder();
        int lim = limit(c);
        for (Map.Entry<String, Stat> e : all.entrySet()) {
            Stat s = e.getValue();
            sb.append("• ").append(e.getKey()).append(": ")
              .append(s.calls).append(lim > 0 ? "/" + lim : "")
              .append(" طلب · ").append(s.failures).append(" فشل · ")
              .append(s.chars).append(" حرف\n");
        }
        return sb.toString();
    }
}
