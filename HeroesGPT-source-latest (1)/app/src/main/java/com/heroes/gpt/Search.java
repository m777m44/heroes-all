package com.heroes.gpt;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v84.8: بحث شامل — يبحث في المحادثات · العلامات · الملفات · الأحداث · النماذج.
 */
final class Search {

    static final String K_CHAT = "chat";
    static final String K_MARK = "mark";
    static final String K_FILE = "file";
    static final String K_EVENT = "event";
    static final String K_MODEL = "model";

    static final class Hit {
        public final String kind;
        public final String title;
        public final String detail;
        public final int score;

        Hit(String kind, String title, String detail, int score) {
            this.kind = kind; this.title = title; this.detail = detail; this.score = score;
        }

        public String label() {
            String icon;
            switch (kind) {
                case K_CHAT: icon = "💬"; break;
                case K_MARK: icon = "★"; break;
                case K_FILE: icon = "📄"; break;
                case K_EVENT: icon = "⚡"; break;
                case K_MODEL: icon = "🧠"; break;
                default: icon = "•";
            }
            return icon + " " + title;
        }
    }

    private Search() { }

    /** بحث شامل مرتّب بالأهمية. */
    static List<Hit> all(Context c, String query) {
        List<Hit> out = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return out;

        // المحادثات
        try {
            for (ChatHub.Entry e : ChatHub.all(c)) {
                int s = 0;
                if (e.title.toLowerCase(Locale.ROOT).contains(q)) s += 100;
                if (e.text.toLowerCase(Locale.ROOT).contains(q)) s += 40;
                for (String t : e.tags) if (t.toLowerCase(Locale.ROOT).contains(q)) s += 60;
                if (s > 0) out.add(new Hit(K_CHAT, e.label(), Helpers.cut(e.text, 80), s));
            }
        } catch (Throwable ignored) { }

        // العلامات
        try {
            for (Marks.Mark m : Marks.all(c)) {
                if (m.text.toLowerCase(Locale.ROOT).contains(q)) {
                    out.add(new Hit(K_MARK, Helpers.cut(Helpers.oneLine(m.text), 50),
                            Helpers.ago(m.at), 80));
                }
            }
        } catch (Throwable ignored) { }

        // الملفات
        try {
            for (FilesProvider.Entry f : FilesProvider.list(c, null)) {
                if (f.name.toLowerCase(Locale.ROOT).contains(q)) {
                    out.add(new Hit(K_FILE, f.name, Helpers.size(f.bytes), 70));
                }
            }
        } catch (Throwable ignored) { }

        // الأحداث
        try {
            for (Events.Event e : Events.recent(200)) {
                if (e.text.toLowerCase(Locale.ROOT).contains(q)) {
                    out.add(new Hit(K_EVENT, Helpers.cut(e.text, 60), e.kind, 30));
                }
            }
        } catch (Throwable ignored) { }

        // النماذج
        try {
            for (Models.Model m : Models.available(c)) {
                if (m.id.toLowerCase(Locale.ROOT).contains(q)
                        || m.family.toLowerCase(Locale.ROOT).contains(q)) {
                    out.add(new Hit(K_MODEL, m.label(), m.provider, 50));
                }
            }
        } catch (Throwable ignored) { }

        out.sort((a, b) -> Integer.compare(b.score, a.score));
        return out;
    }

    /** أول n نتيجة. */
    static List<Hit> top(Context c, String query, int n) {
        List<Hit> all = all(c, query);
        return all.size() <= n ? all : new ArrayList<>(all.subList(0, n));
    }

    /** عدد النتائج لكل نوع. */
    static String summary(Context c, String query) {
        List<Hit> hits = all(c, query);
        if (hits.isEmpty()) return "لا نتائج عن: " + query;
        int chats = 0, marks = 0, files = 0, events = 0, models = 0;
        for (Hit h : hits) {
            switch (h.kind) {
                case K_CHAT: chats++; break;
                case K_MARK: marks++; break;
                case K_FILE: files++; break;
                case K_EVENT: events++; break;
                case K_MODEL: models++; break;
            }
        }
        StringBuilder sb = new StringBuilder(hits.size() + " نتيجة:");
        if (chats > 0) sb.append(" 💬").append(chats);
        if (marks > 0) sb.append(" ★").append(marks);
        if (files > 0) sb.append(" 📄").append(files);
        if (events > 0) sb.append(" ⚡").append(events);
        if (models > 0) sb.append(" 🧠").append(models);
        return sb.toString();
    }
}
