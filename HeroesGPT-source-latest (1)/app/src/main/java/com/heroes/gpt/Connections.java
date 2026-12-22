package com.heroes.gpt;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * v83.2: إدارة اتصالات المزوّدين — مكتوبة لبنية HEROES.
 * تتحقق من صحة المفاتيح، تكتشف المزوّدين الجاهزين، وتخفي المفاتيح في السجلات.
 */
final class Connections {

    static final class Conn {
        public final String id;
        public final String name;
        public final boolean ready;
        public final String model;
        public final boolean keyless;

        Conn(String id, String name, boolean ready, String model, boolean keyless) {
            this.id = id; this.name = name; this.ready = ready;
            this.model = model; this.keyless = keyless;
        }

        public String label() {
            return (ready ? "✅ " : "⚠️ ") + name + (model == null || model.isEmpty() ? "" : " · " + model);
        }
    }

    private Connections() { }

    /** كل المزوّدين مع حالة الجاهزية. */
    static List<Conn> all(Context c) {
        List<Conn> out = new ArrayList<>();
        try {
            List<Provider> list = Stores.providers(c);
            if (list == null) return out;
            for (Provider p : list) {
                if (p == null) continue;
                out.add(new Conn(String.valueOf(p.id), String.valueOf(p.name),
                        ready(p), String.valueOf(p.model), p.noKeyNeeded));
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** هل المزوّد جاهز؟ (بلا مفتاح أو بمفتاح غير فارغ) */
    static boolean ready(Provider p) {
        try {
            if (p == null) return false;
            if (p.noKeyNeeded) return true;
            return p.key != null && !p.key.trim().isEmpty();
        } catch (Throwable t) { return false; }
    }

    static int readyCount(Context c) {
        int n = 0;
        for (Conn x : all(c)) if (x.ready) n++;
        return n;
    }

    /** يحفظ مفتاحًا لمزوّد بعد تنظيفه. */
    static boolean setKey(Context c, String providerId, String key) {
        try {
            List<Provider> list = Stores.providers(c);
            if (list == null) return false;
            String clean = key == null ? "" : key.trim();
            for (Provider p : list) {
                if (p != null && String.valueOf(p.id).equals(providerId)) {
                    p.key = clean;
                    Stores.saveProviders(c, list);
                    Events.state("key set for " + p.name);
                    return true;
                }
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /** يمسح مفتاح مزوّد. */
    static boolean clearKey(Context c, String providerId) {
        return setKey(c, providerId, "");
    }

    /** إخفاء أي مفتاح يظهر في نص — للأمان في السجلات والعرض. */
    static String redact(String text) {
        if (text == null) return "";
        return text.replaceAll("(?i)(sk-|gsk_|hf_|ghp_|AIza)[A-Za-z0-9_\\-]{8,}", "$1••••");
    }

    /** تقرير حالة الاتصالات. */
    static String report(Context c) {
        List<Conn> list = all(c);
        if (list.isEmpty()) return "لا مزوّدين مضافين.";
        StringBuilder sb = new StringBuilder();
        int ready = 0;
        for (Conn x : list) {
            if (x.ready) ready++;
            sb.append(x.label()).append('\n');
        }
        sb.append("\nجاهز: ").append(ready).append(" / ").append(list.size());
        return sb.toString();
    }

    /** تصدير الحالة كـJSON (بلا مفاتيح). */
    static String export(Context c) {
        try {
            JSONArray arr = new JSONArray();
            for (Conn x : all(c)) {
                arr.put(new JSONObject().put("id", x.id).put("name", x.name)
                        .put("ready", x.ready).put("model", x.model));
            }
            return arr.toString();
        } catch (Throwable t) { return "[]"; }
    }
}
