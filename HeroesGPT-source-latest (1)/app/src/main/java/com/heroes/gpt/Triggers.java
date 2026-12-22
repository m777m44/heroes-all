package com.heroes.gpt;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.PowerManager;

import java.util.ArrayList;
import java.util.List;

/**
 * v82.3: محفّزات تلقائية — مكتوبة لبنية HEROES
 * (بدل نسخة buddy المرتبطة بـBuddyService/Sessions).
 * الشروط: شحن · بطارية منخفضة · واي فاي · شاشة مطفأة · وقت محدد.
 */
final class Triggers {

    static final String T_CHARGING = "charging";
    static final String T_BATTERY_LOW = "battery_low";
    static final String T_WIFI = "wifi";
    static final String T_SCREEN_OFF = "screen_off";
    static final String T_TIME = "time";

    private Triggers() { }

    /** حالة كل شرط الآن. */
    static boolean charging(Context c) {
        try {
            Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i == null) return false;
            int s = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            return s == BatteryManager.BATTERY_STATUS_CHARGING || s == BatteryManager.BATTERY_STATUS_FULL;
        } catch (Throwable t) { return false; }
    }

    static int batteryLevel(Context c) {
        try {
            Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i == null) return -1;
            int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            return scale <= 0 ? lvl : (int) (lvl * 100L / scale);
        } catch (Throwable t) { return -1; }
    }

    static boolean batteryLow(Context c) {
        int l = batteryLevel(c);
        return l >= 0 && l <= 20;
    }

    static boolean wifi(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected()
                    && ni.getType() == android.net.ConnectivityManager.TYPE_WIFI;
        } catch (Throwable t) { return false; }
    }

    static boolean screenOff(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm != null && !pm.isInteractive();
        } catch (Throwable t) { return false; }
    }

    static boolean locked(Context c) {
        try {
            android.app.KeyguardManager km = (android.app.KeyguardManager)
                    c.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isKeyguardLocked();
        } catch (Throwable t) { return false; }
    }

    /** هل الوقت الآن داخل نطاق [from,to] بالساعات؟ يدعم عبور منتصف الليل. */
    static boolean inHourRange(int fromHour, int toHour) {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (fromHour == toHour) return true;
        if (fromHour < toHour) return h >= fromHour && h < toHour;
        return h >= fromHour || h < toHour;   // يعبر منتصف الليل
    }

    /** كل الشروط التي تتحقق الآن من قائمة مسماة. */
    static List<String> fired(Context c, List<String> wanted) {
        List<String> out = new ArrayList<>();
        if (wanted == null) return out;
        for (String w : wanted) {
            if (w == null) continue;
            boolean on;
            switch (w) {
                case T_CHARGING: on = charging(c); break;
                case T_BATTERY_LOW: on = batteryLow(c); break;
                case T_WIFI: on = wifi(c); break;
                case T_SCREEN_OFF: on = screenOff(c); break;
                case T_TIME: on = true; break;
                default: on = false;
            }
            if (on) out.add(w);
        }
        return out;
    }

    /** وصف حالة الجهاز — للوكيل وللعرض. */
    static String describe(Context c) {
        int lvl = batteryLevel(c);
        return "battery=" + (lvl < 0 ? "?" : lvl + "%")
                + " · charging=" + (charging(c) ? "yes" : "no")
                + " · wifi=" + (wifi(c) ? "yes" : "no")
                + " · screen=" + (screenOff(c) ? "off" : "on")
                + " · locked=" + (locked(c) ? "yes" : "no");
    }
}
