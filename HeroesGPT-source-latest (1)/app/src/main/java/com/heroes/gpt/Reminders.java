package com.heroes.gpt;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * v84.9: تذكيرات محلية — جدولة إشعار في وقت محدد، بلا شبكة.
 * تُخزَّن في الإعدادات وتُجدول عبر AlarmManager.
 */
final class Reminders {

    static final String CHANNEL = "heroes_reminders";

    static final class Reminder {
        public final String id;
        public final String text;
        public final long at;

        Reminder(String id, String text, long at) {
            this.id = id; this.text = text; this.at = at;
        }

        public String label() {
            return "⏰ " + Helpers.time(at) + " — " + Helpers.cut(text, 50);
        }
    }

    private Reminders() { }

    private static JSONArray load(Context c) {
        try {
            String raw = Stores.setting(c, "reminders");
            if (raw == null || raw.trim().isEmpty()) return new JSONArray();
            return new JSONArray(raw);
        } catch (Throwable t) { return new JSONArray(); }
    }

    private static void save(Context c, JSONArray arr) {
        try { Stores.setSetting(c, "reminders", arr.toString()); } catch (Throwable ignored) { }
    }

    /** يضيف تذكيرًا ويجدوله. */
    static String add(Context c, String text, long at) {
        try {
            String id = "r_" + System.currentTimeMillis();
            JSONArray arr = load(c);
            arr.put(new JSONObject().put("id", id)
                    .put("text", text == null ? "" : text)
                    .put("at", at));
            save(c, arr);
            schedule(c, id, text, at);
            Events.state("reminder + " + Helpers.time(at));
            return id;
        } catch (Throwable t) { return null; }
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
            cancel(c, id);
        } catch (Throwable ignored) { }
    }

    static List<Reminder> all(Context c) {
        List<Reminder> out = new ArrayList<>();
        try {
            JSONArray arr = load(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(new Reminder(o.optString("id"), o.optString("text"), o.optLong("at")));
            }
            out.sort((a, b) -> Long.compare(a.at, b.at));
        } catch (Throwable ignored) { }
        return out;
    }

    /** القادمة فقط. */
    static List<Reminder> upcoming(Context c) {
        List<Reminder> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Reminder r : all(c)) if (r.at > now) out.add(r);
        return out;
    }

    private static PendingIntent intent(Context c, String id, String text) {
        Intent i = new Intent(c, Fire.class);
        i.putExtra("id", id);
        i.putExtra("text", text);
        return PendingIntent.getBroadcast(c, Math.abs(id.hashCode()), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c, String id, String text, long at) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = intent(c, id, text);
            if (Build.VERSION.SDK_INT >= 23) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (Throwable ignored) { }
    }

    static void cancel(Context c, String id) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am != null) am.cancel(intent(c, id, ""));
        } catch (Throwable ignored) { }
    }

    /** مستقبِل الإشعار. */
    public static class Fire extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            try {
                String text = i.getStringExtra("text");
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm == null) return;
                if (Build.VERSION.SDK_INT >= 26) {
                    nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                            "تذكيرات", NotificationManager.IMPORTANCE_HIGH));
                }
                Notification.Builder b = Build.VERSION.SDK_INT >= 26
                        ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
                b.setContentTitle("HEROES تذكير")
                 .setContentText(text == null ? "" : text)
                 .setSmallIcon(android.R.drawable.ic_popup_reminder)
                 .setAutoCancel(true);
                nm.notify(Math.abs(String.valueOf(i.getStringExtra("id")).hashCode()), b.build());
            } catch (Throwable ignored) { }
        }
    }

    static String report(Context c) {
        List<Reminder> up = upcoming(c);
        if (up.isEmpty()) return "لا تذكيرات قادمة.";
        StringBuilder sb = new StringBuilder();
        for (Reminder r : up) sb.append(r.label()).append('\n');
        return sb.toString();
    }
}
