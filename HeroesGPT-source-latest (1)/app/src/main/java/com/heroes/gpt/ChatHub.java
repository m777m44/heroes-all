package com.heroes.gpt;

import android.content.Context;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * v83.7: مركز المحادثات — فهرس موحّد: بحث · وسوم · تثبيت · ترتيب.
 * مكتوب لبنية HEROES فوق Stores.SavedChat.
 */
final class ChatHub {

    private static final String KEY = "chat_hub_meta";

    static final class Entry {
        public final String id;
        public final String title;
        public final String text;
        public final long at;
        public boolean pinned;
        public final Set<String> tags = new LinkedHashSet<>();

        Entry(String id, String title, String text, long at) {
            this.id = id; this.title = title == null ? "" : title;
            this.text = text == null ? "" : text; this.at = at;
        }

        public String label() {
            return (pinned ? "📌 " : "") + (title.isEmpty() ? "(بلا عنوان)" : title);
        }
    }

    private ChatHub() { }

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

    /** كل المحادثات مفهرسة مع الوسوم والتثبيت. */
    static List<Entry> all(Context c) {
        List<Entry> out = new ArrayList<>();
        try {
            JSONObject meta = load(c);
            List<Stores.SavedChat> chats = Stores.activeChats(c);
            if (chats == null) return out;
            for (Stores.SavedChat sc : chats) {
                if (sc == null) continue;
                Entry e = new Entry(sc.id, sc.title, sc.text, sc.updatedAt);
                JSONObject m = meta.optJSONObject(sc.id);
                if (m != null) {
                    e.pinned = m.optBoolean("pinned", false);
                    org.json.JSONArray t = m.optJSONArray("tags");
                    if (t != null) {
                        for (int i = 0; i < t.length(); i++) {
                            String s = t.optString(i, "");
                            if (!s.isEmpty()) e.tags.add(s);
                        }
                    }
                }
                out.add(e);
            }
            sort(out);
        } catch (Throwable ignored) { }
        return out;
    }

    private static void sort(List<Entry> list) {
        Collections.sort(list, (a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            return Long.compare(b.at, a.at);
        });
    }

    /** بحث نصي في العنوان والنص والوسوم. */
    static List<Entry> search(Context c, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return all(c);
        List<Entry> out = new ArrayList<>();
        for (Entry e : all(c)) {
            if (e.title.toLowerCase(Locale.ROOT).contains(q)
                    || e.text.toLowerCase(Locale.ROOT).contains(q)) { out.add(e); continue; }
            for (String t : e.tags) if (t.toLowerCase(Locale.ROOT).contains(q)) { out.add(e); break; }
        }
        return out;
    }

    /** يثبّت/يفكّ تثبيت محادثة. */
    static void togglePin(Context c, String chatId) {
        try {
            JSONObject meta = load(c);
            JSONObject m = meta.optJSONObject(chatId);
            if (m == null) { m = new JSONObject(); meta.put(chatId, m); }
            m.put("pinned", !m.optBoolean("pinned", false));
            save(c, meta);
        } catch (Throwable ignored) { }
    }

    /** يضيف وسمًا. */
    static void addTag(Context c, String chatId, String tag) {
        if (tag == null || tag.trim().isEmpty()) return;
        try {
            JSONObject meta = load(c);
            JSONObject m = meta.optJSONObject(chatId);
            if (m == null) { m = new JSONObject(); meta.put(chatId, m); }
            org.json.JSONArray arr = m.optJSONArray("tags");
            if (arr == null) arr = new org.json.JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                if (tag.trim().equals(arr.optString(i))) return;   // مكرر
            }
            arr.put(tag.trim());
            m.put("tags", arr);
            save(c, meta);
        } catch (Throwable ignored) { }
    }

    static void removeTag(Context c, String chatId, String tag) {
        try {
            JSONObject meta = load(c);
            JSONObject m = meta.optJSONObject(chatId);
            if (m == null) return;
            org.json.JSONArray arr = m.optJSONArray("tags");
            if (arr == null) return;
            org.json.JSONArray out = new org.json.JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                if (!String.valueOf(tag).equals(arr.optString(i))) out.put(arr.optString(i));
            }
            m.put("tags", out);
            save(c, meta);
        } catch (Throwable ignored) { }
    }

    /** كل الوسوم المستخدمة. */
    static Set<String> tags(Context c) {
        Set<String> out = new LinkedHashSet<>();
        for (Entry e : all(c)) out.addAll(e.tags);
        return out;
    }

    static List<Entry> pinned(Context c) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : all(c)) if (e.pinned) out.add(e);
        return out;
    }

    static int count(Context c) { return all(c).size(); }
}
