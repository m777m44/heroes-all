package com.heroes.gpt;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * صحة المزوّدين: يتذكّر من فشل ومتى، ويرتّب المزوّدين المجانيين
 * بحيث يُجرَّب السليم أولًا — فلا يضيع الوقت على مزوّد ساقط.
 */
final class ProviderHealth {

    private static final String PREFIX = "ph_";
    private static final long COOL_DOWN_MS = 10 * 60 * 1000L;   // 10 دقائق

    private ProviderHealth() { }

    private static String key(Provider p) {
        String id = p == null ? "" : (p.id == null ? "" : p.id);
        if (id.isEmpty()) id = p == null || p.base == null ? "unknown" : p.base;
        return PREFIX + Math.abs(id.hashCode());
    }

    static void recordFailure(Context c, Provider p) {
        try {
            String k = key(p);
            String v = Stores.setting(c, k);
            int fails = 0;
            long last = 0;
            if (v != null && v.contains("|")) {
                String[] parts = v.split("\\|");
                fails = Integer.parseInt(parts[0]);
                last = Long.parseLong(parts[1]);
            }
            fails = Math.min(99, fails + 1);
            Stores.setSetting(c, k, fails + "|" + System.currentTimeMillis());
        } catch (Throwable ignored) { }
    }

    static void recordSuccess(Context c, Provider p) {
        try { Stores.setSetting(c, key(p), "0|" + System.currentTimeMillis()); } catch (Throwable ignored) { }
    }

    /** درجة الصحة: أقل = أفضل. المزوّد الساقط حديثًا يُؤجَّل. */
    static int score(Context c, Provider p) {
        try {
            String v = Stores.setting(c, key(p));
            if (v == null || !v.contains("|")) return 0;
            String[] parts = v.split("\\|");
            int fails = Integer.parseInt(parts[0]);
            long last = Long.parseLong(parts[1]);
            if (fails == 0) return 0;
            boolean cooling = (System.currentTimeMillis() - last) < COOL_DOWN_MS;
            return cooling ? 100 + fails : fails;      // ساقط حديثًا = آخر الطابور
        } catch (Throwable t) {
            return 0;
        }
    }

    /** يرتّب قائمة مزوّدين: الأصح أولًا مع الحفاظ على ترتيبهم الأصلي عند التساوي. */
    static List<Provider> order(Context c, List<Provider> in) {
        if (in == null || in.size() < 2) return in;
        List<Provider> out = new ArrayList<>(in);
        try {
            Collections.sort(out, new Comparator<Provider>() {
                @Override public int compare(Provider a, Provider b) {
                    return Integer.compare(score(c, a), score(c, b));
                }
            });
        } catch (Throwable ignored) { }
        return out;
    }

    /** ملخص قصير للحالة. */
    static String summary(Context c, List<Provider> ps) {
        if (ps == null || ps.isEmpty()) return "لا مزوّدين";
        StringBuilder sb = new StringBuilder();
        for (Provider p : ps) {
            int s = score(c, p);
            sb.append(s >= 100 ? "✗ " : (s > 0 ? "△ " : "✓ "))
              .append(p.name == null ? "?" : p.name).append('\n');
        }
        return sb.toString().trim();
    }
}
