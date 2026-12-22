package com.heroes.gpt;

import android.content.Context;
import android.content.Intent;
import android.app.PendingIntent;
import android.widget.RemoteViews;

/**
 * v84.2: أزرار الودجت القابلة للتخصيص — 4 أزرار يختار المستخدم وظيفتها.
 * تُخزَّن في الإعدادات وتُبنى عند تحديث الودجت.
 */
final class WidgetActions {

    static final String OPEN_APP = "open";
    static final String BUBBLE = "bubble";
    static final String NEW_CHAT = "new_chat";
    static final String BACKUP = "backup";
    static final String SHELL = "shell";
    static final String STATUS = "status";

    static final String[] IDS = {OPEN_APP, BUBBLE, NEW_CHAT, BACKUP, SHELL, STATUS};
    static final String[] NAMES = {"فتح التطبيق", "الفقاعة", "محادثة جديدة",
            "نسخ احتياطي", "طرفية", "حالة الجهاز"};

    private WidgetActions() { }

    /** الأفعال المختارة للأزرار الأربعة. */
    static String[] chosen(Context c) {
        String raw = Prefs.str(c, "widget_actions", OPEN_APP + "," + BUBBLE + "," + NEW_CHAT + "," + BACKUP);
        String[] parts = raw.split(",");
        String[] out = new String[4];
        for (int i = 0; i < 4; i++) {
            out[i] = i < parts.length && !parts[i].trim().isEmpty() ? parts[i].trim() : OPEN_APP;
        }
        return out;
    }

    static void setChosen(Context c, int slot, String action) {
        if (slot < 0 || slot > 3) return;
        String[] cur = chosen(c);
        cur[slot] = valid(action) ? action : OPEN_APP;
        Prefs.set(c, "widget_actions", String.join(",", cur));
    }

    static boolean valid(String a) {
        for (String id : IDS) if (id.equals(a)) return true;
        return false;
    }

    static String label(String action) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(action)) return NAMES[i];
        return NAMES[0];
    }

    /** يبني PendingIntent لفعل. */
    static PendingIntent pending(Context c, String action, int code) {
        try {
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
            if (BUBBLE.equals(action)) {
                return PendingIntent.getService(c, code,
                        new Intent(c, FloatingBubbleService.class), flags);
            }
            Intent i = new Intent(c, ConsoleActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            i.putExtra("widget_action", action);
            return PendingIntent.getActivity(c, code, i, flags);
        } catch (Throwable t) { return null; }
    }

    /** يربط الأفعال بأزرار الودجت. */
    static void bind(Context c, RemoteViews v, int[] buttonIds) {
        try {
            String[] acts = chosen(c);
            for (int i = 0; i < buttonIds.length && i < 4; i++) {
                PendingIntent pi = pending(c, acts[i], 100 + i);
                if (pi != null) v.setOnClickPendingIntent(buttonIds[i], pi);
                try { v.setTextViewText(buttonIds[i], label(acts[i])); } catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) { }
    }
}
