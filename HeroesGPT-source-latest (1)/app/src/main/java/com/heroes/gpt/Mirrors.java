package com.heroes.gpt;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * v84.5: مرايا النسخ الاحتياطي — عدة أهداف للنسخ (محلي · HuggingFace · GitHub).
 * تخزين الإعدادات فقط؛ الرفع يتم عبر الأدوات المتصلة.
 */
final class Mirrors {

    static final String LOCAL = "local";
    static final String HF = "hf";
    static final String GITHUB = "github";

    static final class Mirror {
        public final String id;
        public final String kind;
        public final String target;
        public final boolean enabled;
        public long lastAt;

        Mirror(String id, String kind, String target, boolean enabled, long lastAt) {
            this.id = id; this.kind = kind; this.target = target;
            this.enabled = enabled; this.lastAt = lastAt;
        }

        public String label() {
            return (enabled ? "✅ " : "⏸ ") + kindLabel(kind) + " · " + target;
        }
    }

    private Mirrors() { }

    static String kindLabel(String kind) {
        if (HF.equals(kind)) return "HuggingFace";
        if (GITHUB.equals(kind)) return "GitHub";
        return "محلي";
    }

    private static JSONArray load(Context c) {
        try {
            String raw = Stores.setting(c, "backup_mirrors");
            if (raw == null || raw.trim().isEmpty()) return new JSONArray();
            return new JSONArray(raw);
        } catch (Throwable t) { return new JSONArray(); }
    }

    private static void save(Context c, JSONArray arr) {
        try { Stores.setSetting(c, "backup_mirrors", arr.toString()); } catch (Throwable ignored) { }
    }

    static List<Mirror> all(Context c) {
        List<Mirror> out = new ArrayList<>();
        try {
            JSONArray arr = load(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(new Mirror(o.optString("id"), o.optString("kind", LOCAL),
                        o.optString("target", ""), o.optBoolean("enabled", true),
                        o.optLong("lastAt", 0)));
            }
        } catch (Throwable ignored) { }
        return out;
    }

    static void add(Context c, String kind, String target) {
        try {
            JSONArray arr = load(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && target.equals(o.optString("target"))
                        && kind.equals(o.optString("kind"))) return;   // مكرر
            }
            arr.put(new JSONObject()
                    .put("id", "mir_" + System.currentTimeMillis())
                    .put("kind", kind == null ? LOCAL : kind)
                    .put("target", target == null ? "" : target)
                    .put("enabled", true)
                    .put("lastAt", 0));
            save(c, arr);
        } catch (Throwable ignored) { }
    }

    static void remove(Context c, String id) {
        try {
            JSONArray arr = load(c);
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !id.equals(o.optString("id"))) out.put(o);
            }
            save(c, out);
        } catch (Throwable ignored) { }
    }

    static void setEnabled(Context c, String id, boolean on) {
        try {
            JSONArray arr = load(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && id.equals(o.optString("id"))) o.put("enabled", on);
            }
            save(c, arr);
        } catch (Throwable ignored) { }
    }

    /** يسجّل أن نسخة رُفعت إلى مرآة. */
    static void markSynced(Context c, String id) {
        try {
            JSONArray arr = load(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && id.equals(o.optString("id"))) {
                    o.put("lastAt", System.currentTimeMillis());
                }
            }
            save(c, arr);
        } catch (Throwable ignored) { }
    }

    static List<Mirror> enabled(Context c) {
        List<Mirror> out = new ArrayList<>();
        for (Mirror m : all(c)) if (m.enabled) out.add(m);
        return out;
    }

    static int count(Context c) { return all(c).size(); }

    static String report(Context c) {
        List<Mirror> list = all(c);
        if (list.isEmpty()) return "لا مرايا — أضف هدفًا للنسخ.";
        StringBuilder sb = new StringBuilder();
        for (Mirror m : list) {
            sb.append("• ").append(m.label());
            if (m.lastAt > 0) sb.append(" · آخر رفع ").append(Helpers.ago(m.lastAt));
            sb.append('\n');
        }
        return sb.toString();
    }
}
