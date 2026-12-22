package com.heroes.gpt;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * v82.8: علامات مرجعية على الرسائل — مكتوبة لبنية HEROES.
 * تُخزَّن في الإعدادات كمصفوفة JSON، وتُحفظ عبر الجلسات.
 */
final class Marks {

    private static final String KEY = "message_marks";
    private static final int MAX = 200;

    static final class Mark {
        public final String id;
        public final String chatId;
        public final String text;
        public final long at;

        Mark(String id, String chatId, String text, long at) {
            this.id = id; this.chatId = chatId; this.text = text; this.at = at;
        }
    }

    private Marks() { }

    private static JSONArray load(Context c) {
        try {
            String raw = Stores.setting(c, KEY);
            if (raw == null || raw.trim().isEmpty()) return new JSONArray();
            return new JSONArray(raw);
        } catch (Throwable t) { return new JSONArray(); }
    }

    private static void save(Context c, JSONArray arr) {
        try {
            while (arr.length() > MAX) arr.remove(0);
            Stores.setSetting(c, KEY, arr.toString());
        } catch (Throwable ignored) { }
    }

    /** يضيف علامة على نص رسالة. */
    static void add(Context c, String chatId, String text) {
        if (text == null || text.trim().isEmpty()) return;
        try {
            JSONArray arr = load(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && text.equals(o.optString("text"))
                        && String.valueOf(chatId).equals(o.optString("chat"))) return;  // مكرر
            }
            arr.put(new JSONObject()
                    .put("id", "m_" + System.currentTimeMillis())
                    .put("chat", String.valueOf(chatId))
                    .put("text", text)
                    .put("at", System.currentTimeMillis()));
            save(c, arr);
            Events.state("mark + " + Helpers.cut(Helpers.oneLine(text), 40));
        } catch (Throwable ignored) { }
    }

    /** يزيل علامة بالنص. */
    static void remove(Context c, String text) {
        try {
            JSONArray arr = load(c);
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !text.equals(o.optString("text"))) out.put(o);
            }
            save(c, out);
        } catch (Throwable ignored) { }
    }

    static boolean has(Context c, String text) {
        try {
            JSONArray arr = load(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && text.equals(o.optString("text"))) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /** كل العلامات (الأحدث أولًا). */
    static List<Mark> all(Context c) {
        List<Mark> out = new ArrayList<>();
        try {
            JSONArray arr = load(c);
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(new Mark(o.optString("id"), o.optString("chat"),
                        o.optString("text"), o.optLong("at")));
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** علامات محادثة معيّنة. */
    static List<Mark> forChat(Context c, String chatId) {
        List<Mark> out = new ArrayList<>();
        for (Mark m : all(c)) if (m.chatId.equals(String.valueOf(chatId))) out.add(m);
        return out;
    }

    static int count(Context c) { return all(c).size(); }

    static void clear(Context c) {
        try { Stores.setSetting(c, KEY, "[]"); } catch (Throwable ignored) { }
    }

    /** تقرير نصي للعرض. */
    static String report(Context c) {
        List<Mark> list = all(c);
        if (list.isEmpty()) return "لا علامات محفوظة.";
        StringBuilder sb = new StringBuilder();
        for (Mark m : list) {
            sb.append("★ ").append(Helpers.oneLine(m.text)).append('\n');
        }
        return sb.toString();
    }
}
