package com.heroes.gpt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * حسابات محلية للتطبيق: كل حساب باسورد مختلف، والباسوردات متخزّنة كـ SHA-256 + ملح عشوائي.
 * البيانات محفوظة على الجهاز فقط، ومفيش أي إرسال للشبكة.
 */
final class Accounts {

    static final class Acc {
        String id;
        String name;
        String salt;
        String hash;
    }

    private static final String FILE = "heroes_accounts";
    private static final String K_LIST = "list";
    private static final String K_ACTIVE = "active";
    private static final String K_LOCK = "lock_enabled";

    private Accounts() { }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((s == null ? "" : s).getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format(Locale.US, "%02x", x & 0xFF));
            return b.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String salt() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format(Locale.US, "%02x", x & 0xFF));
        return s.toString();
    }

    static List<Acc> list(Context c) {
        List<Acc> out = new ArrayList<Acc>();
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(K_LIST, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Acc a = new Acc();
                a.id = o.optString("id");
                a.name = o.optString("name");
                a.salt = o.optString("salt");
                a.hash = o.optString("hash");
                out.add(a);
            }
        } catch (Throwable ignored) { }
        return out;
    }

    private static void save(Context c, List<Acc> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Acc a : list) {
                JSONObject o = new JSONObject();
                o.put("id", a.id);
                o.put("name", a.name);
                o.put("salt", a.salt);
                o.put("hash", a.hash);
                arr.put(o);
            }
            prefs(c).edit().putString(K_LIST, arr.toString()).apply();
        } catch (Throwable ignored) { }
    }

    /** يضيف حساب ويخليه النشط. */
    static Acc add(Context c, String name, String password) {
        List<Acc> all = list(c);
        Acc a = new Acc();
        a.id = "acc" + System.currentTimeMillis();
        a.name = (name == null || name.trim().isEmpty()) ? "حساب " + (all.size() + 1) : name.trim();
        a.salt = salt();
        a.hash = sha256(a.salt + password);
        all.add(a);
        save(c, all);
        setActive(c, a.id);
        prefs(c).edit().putBoolean(K_LOCK, true).apply();
        return a;
    }

    static boolean verify(Acc a, String password) {
        return a != null && a.hash.equals(sha256(a.salt + password));
    }

    static Acc byId(Context c, String id) {
        for (Acc a : list(c)) if (a.id.equals(id)) return a;
        return null;
    }

    static String activeId(Context c) { return prefs(c).getString(K_ACTIVE, ""); }

    static void setActive(Context c, String id) { prefs(c).edit().putString(K_ACTIVE, id).apply(); }

    static Acc active(Context c) { return byId(c, activeId(c)); }

    static boolean hasAny(Context c) { return !list(c).isEmpty(); }

    static boolean lockEnabled(Context c) { return prefs(c).getBoolean(K_LOCK, false); }

    static void setLockEnabled(Context c, boolean on) { prefs(c).edit().putBoolean(K_LOCK, on).apply(); }

    static void changePassword(Context c, Acc a, String newPassword) {
        if (a == null) return;
        List<Acc> all = list(c);
        for (Acc x : all) {
            if (x.id.equals(a.id)) {
                x.salt = salt();
                x.hash = sha256(x.salt + newPassword);
            }
        }
        save(c, all);
    }
}
