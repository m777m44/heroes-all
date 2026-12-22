package com.heroes.gpt;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v82.2: إدارة جلسات الوكيل المتزامنة — مكتوبة لبنية HEROES
 * (بدل نسخة buddy المرتبطة بـBuddyService/Triggers).
 * كل محادثة لها جلسة مستقلة؛ يمكن تشغيل عدة جلسات في نفس الوقت.
 */
final class Sessions {

    static final class Session {
        public final String id;
        public final String chatId;
        public String title;
        public volatile boolean running;
        public volatile boolean cancelled;
        public volatile long startedAt;
        public volatile String lastNote = "";
        public final List<String> steps = new ArrayList<>();

        Session(String id, String chatId, String title) {
            this.id = id;
            this.chatId = chatId;
            this.title = title;
        }
    }

    private static final Map<String, Session> ACTIVE = new LinkedHashMap<>();

    private Sessions() { }

    /** يبدأ جلسة لمحادثة — لو فيه جلسة شغّالة لنفس المحادثة تُعاد. */
    static synchronized Session begin(String chatId, String title) {
        Session existing = ACTIVE.get(chatId);
        if (existing != null && existing.running) return existing;
        Session s = new Session("s_" + System.currentTimeMillis() + "_" + Math.abs(chatId.hashCode() % 1000),
                chatId, title);
        s.running = true;
        s.startedAt = System.currentTimeMillis();
        ACTIVE.put(chatId, s);
        return s;
    }

    /** ينتهي الجلسة (نجاحًا أو خطأ). */
    static synchronized void end(String chatId) {
        Session s = ACTIVE.get(chatId);
        if (s != null) {
            s.running = false;
            s.lastNote = "";
        }
        ACTIVE.remove(chatId);
    }

    /** يلغي جلسة جارية. */
    static synchronized void cancel(String chatId) {
        Session s = ACTIVE.get(chatId);
        if (s != null) {
            s.cancelled = true;
            s.running = false;
        }
        ACTIVE.remove(chatId);
    }

    static synchronized Session get(String chatId) { return ACTIVE.get(chatId); }

    static synchronized boolean isRunning(String chatId) {
        Session s = ACTIVE.get(chatId);
        return s != null && s.running;
    }

    static synchronized int activeCount() {
        int n = 0;
        for (Session s : ACTIVE.values()) if (s.running) n++;
        return n;
    }

    static synchronized List<Session> all() { return new ArrayList<>(ACTIVE.values()); }

    /** يضيف خطوة لجلسة المحادثة (للعرض في الواجهة). */
    static synchronized void note(String chatId, String step) {
        Session s = ACTIVE.get(chatId);
        if (s == null) return;
        s.lastNote = step;
        if (s.steps.size() < 200) s.steps.add(step);
    }
}
