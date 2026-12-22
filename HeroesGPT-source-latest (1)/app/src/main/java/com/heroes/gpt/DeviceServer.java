package com.heroes.gpt;

import android.content.Context;

import java.security.MessageDigest;
import java.util.UUID;

/**
 * هوية السيرفر لكل جهاز: معرّف ثابت للجهاز + عنوان سيرفر + توكن، محفوظة لكل حساب.
 * التطبيق يستخدمها في الاتصال بسيرفر المستخدم الخاص (لو مُعرَّف)، وإلا يعمل محليًا.
 */
final class DeviceServer {

    private static final String KEY_ID = "device_id";
    private static final String KEY_URL = "server_url";
    private static final String KEY_TOKEN = "server_token";

    private DeviceServer() { }

    /** معرّف ثابت للجهاز — يُنشأ مرة واحدة ويبقى. */
    static String deviceId(Context c) {
        try {
            String v = Stores.setting(c, KEY_ID);
            if (v != null && !v.isEmpty()) return v;
            String raw = "";
            try {
                raw = android.provider.Settings.Secure.getString(
                        c.getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
            } catch (Throwable ignored) { }
            if (raw == null || raw.isEmpty()) raw = UUID.randomUUID().toString();
            String id = sha256(raw).substring(0, 24);
            Stores.setSetting(c, KEY_ID, id);
            return id;
        } catch (Throwable t) {
            return "unknown";
        }
    }

    /** مفتاح الحساب على السيرفر: معرّف الجهاز + الحساب النشط. */
    static String accountKey(Context c) {
        String acc = "";
        try {
            Accounts.Acc a = Accounts.active(c);
            if (a != null) acc = a.id;
        } catch (Throwable ignored) { }
        return sha256(deviceId(c) + ":" + acc).substring(0, 32);
    }

    static String serverUrl(Context c) {
        try { String v = Stores.setting(c, KEY_URL); return v == null ? "" : v; } catch (Throwable t) { return ""; }
    }

    static void setServerUrl(Context c, String url) {
        try { Stores.setSetting(c, KEY_URL, url == null ? "" : url.trim()); } catch (Throwable ignored) { }
    }

    static String token(Context c) {
        try { String v = Stores.setting(c, KEY_TOKEN); return v == null ? "" : v; } catch (Throwable t) { return ""; }
    }

    static void setToken(Context c, String t) {
        try { Stores.setSetting(c, KEY_TOKEN, t == null ? "" : t.trim()); } catch (Throwable ignored) { }
    }

    /** يعمل على سيرفر خاص؟ */
    static boolean hasServer(Context c) {
        String u = serverUrl(c);
        return u.startsWith("http://") || u.startsWith("https://");
    }

    private static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return "0000000000000000000000000000000000000000";
        }
    }
}
