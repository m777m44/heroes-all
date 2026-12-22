package com.heroes.gpt;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * v82.6: سجل أحداث التطبيق — مكتوب لبنية HEROES.
 * يحفظ آخر 300 حدث في الذاكرة للعرض والتشخيص، بلا كتابة على القرص.
 */
final class Events {

    static final String START = "start";
    static final String DONE = "done";
    static final String ERROR = "error";
    static final String TOOL = "tool";
    static final String STATE = "state";
    static final String NOTE = "note";

    static final class Event {
        public final long at;
        public final String kind;
        public final String text;

        Event(long at, String kind, String text) {
            this.at = at;
            this.kind = kind;
            this.text = text;
        }

        @Override public String toString() {
            return new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                    .format(new java.util.Date(at)) + " [" + kind + "] " + text;
        }
    }

    private static final int MAX = 300;
    private static final LinkedList<Event> LOG = new LinkedList<>();
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private Events() { }

    static void add(String kind, String text) {
        synchronized (LOG) {
            LOG.addFirst(new Event(System.currentTimeMillis(),
                    kind == null ? NOTE : kind, text == null ? "" : text));
            while (LOG.size() > MAX) LOG.removeLast();
        }
        notifyListeners();
    }

    static void start(String what) { add(START, what); }
    static void done(String what) { add(DONE, what); }
    static void error(String what) { add(ERROR, what); }
    static void tool(String what) { add(TOOL, what); }
    static void state(String what) { add(STATE, what); }

    /** آخر n حدث (الأحدث أولًا). */
    static List<Event> recent(int n) {
        synchronized (LOG) {
            int k = Math.max(0, Math.min(n, LOG.size()));
            return new ArrayList<>(LOG.subList(0, k));
        }
    }

    static int size() { synchronized (LOG) { return LOG.size(); } }

    static void clear() {
        synchronized (LOG) { LOG.clear(); }
        notifyListeners();
    }

    /** آخر الأخطاء فقط. */
    static List<Event> errors(int n) {
        List<Event> out = new ArrayList<>();
        for (Event e : recent(MAX)) {
            if (ERROR.equals(e.kind)) out.add(e);
            if (out.size() >= n) break;
        }
        return out;
    }

    /** تقرير نصي جاهز للنسخ. */
    static String report(int n) {
        StringBuilder sb = new StringBuilder();
        for (Event e : recent(n)) sb.append(e).append('\n');
        return sb.length() == 0 ? "لا أحداث." : sb.toString();
    }

    static void addListener(Runnable r) {
        if (r != null) LISTENERS.add(r);
    }

    static void removeListener(Runnable r) {
        LISTENERS.remove(r);
    }

    private static void notifyListeners() {
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            try { r.run(); } catch (Throwable ignored) { }
        }
    }
}
