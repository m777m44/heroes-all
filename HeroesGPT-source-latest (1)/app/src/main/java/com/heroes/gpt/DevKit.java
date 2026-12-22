package com.heroes.gpt;

import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;

/**
 * أدوات المطوّر — كلها دوال نقية تعمل أوفلاين، وكلها مغطاة باختبارات على الـ JVM.
 */
public final class DevKit {

    private DevKit() { }

    // ---------- Base64 ----------
    public static String b64Encode(String text) {
        try {
            return javaB64((text == null ? "" : text).getBytes("UTF-8"));
        } catch (Exception e) {
            return "";
        }
    }

    /** Base64 مستقل عن أندرويد عشان الكود يتختبر على الكمبيوتر. */
    private static final char[] B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();

    public static String javaB64(byte[] data) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < data.length; i += 3) {
            int b0 = data[i] & 0xFF;
            int b1 = i + 1 < data.length ? data[i + 1] & 0xFF : 0;
            int b2 = i + 2 < data.length ? data[i + 2] & 0xFF : 0;
            sb.append(B64[b0 >> 2]);
            sb.append(B64[((b0 & 0x03) << 4) | (b1 >> 4)]);
            sb.append(i + 1 < data.length ? B64[((b1 & 0x0F) << 2) | (b2 >> 6)] : '=');
            sb.append(i + 2 < data.length ? B64[b2 & 0x3F] : '=');
        }
        return sb.toString();
    }

    public static byte[] javaUnB64(String s) {
        if (s == null) throw new IllegalArgumentException("نص فاضي");
        String clean = s.replaceAll("\\s", "");
        if (clean.length() % 4 != 0) throw new IllegalArgumentException("طول Base64 غير صحيح");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < clean.length(); i += 4) {
            int v = 0;
            int pad = 0;
            for (int j = 0; j < 4; j++) {
                char c = clean.charAt(i + j);
                int d;
                if (c == '=') { d = 0; pad++; }
                else {
                    d = indexOfB64(c);
                    if (d < 0) throw new IllegalArgumentException("حرف غير صحيح في Base64: " + c);
                }
                v = (v << 6) | d;
            }
            out.write((v >> 16) & 0xFF);
            if (pad < 2) out.write((v >> 8) & 0xFF);
            if (pad < 1) out.write(v & 0xFF);
        }
        return out.toByteArray();
    }

    private static int indexOfB64(char c) {
        for (int i = 0; i < B64.length; i++) if (B64[i] == c) return i;
        return -1;
    }

    public static String b64Decode(String text) {
        try {
            return new String(javaUnB64(text), "UTF-8");
        } catch (Exception e) {
            throw new IllegalArgumentException(e.getMessage() == null ? "Base64 غير صحيح" : e.getMessage());
        }
    }

    // ---------- Hash ----------
    public static String hash(String algo, String text) {
        try {
            MessageDigest md = MessageDigest.getInstance(algo);
            byte[] d = md.digest((text == null ? "" : text).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b & 0xFF));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String sha256(String text) { return hash("SHA-256", text); }

    public static String md5(String text) { return hash("MD5", text); }

    // ---------- URL ----------
    public static String urlEncode(String text) {
        try {
            return java.net.URLEncoder.encode(text == null ? "" : text, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    public static String urlDecode(String text) {
        try {
            return java.net.URLDecoder.decode(text == null ? "" : text, "UTF-8");
        } catch (Exception e) {
            throw new IllegalArgumentException("نص URL غير صحيح");
        }
    }

    // ---------- JSON ----------
    /** ينسّق JSON بمسافتين، ويرمي استثناء لو الأقواس مش متوازنة. */
    public static String jsonPretty(String text) {
        return jsonFormat(text, true);
    }

    public static String jsonMinify(String text) {
        return jsonFormat(text, false);
    }

    private static String jsonFormat(String src, boolean pretty) {
        if (src == null || src.trim().isEmpty()) throw new IllegalArgumentException("نص فاضي");
        StringBuilder out = new StringBuilder();
        int depth = 0;
        boolean inStr = false;
        boolean esc = false;
        String indent = "  ";
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (inStr) {
                out.append(c);
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == '"') inStr = false;
                continue;
            }
            switch (c) {
                case '"':
                    inStr = true;
                    out.append(c);
                    break;
                case '{':
                case '[':
                    depth++;
                    out.append(c);
                    if (pretty) { newline(out, depth, indent); }
                    break;
                case '}':
                case ']':
                    depth--;
                    if (depth < 0) throw new IllegalArgumentException("أقواس زيادة عند " + i);
                    if (pretty) { newline(out, depth, indent); }
                    out.append(c);
                    break;
                case ',':
                    out.append(c);
                    if (pretty) { newline(out, depth, indent); }
                    break;
                case ':':
                    out.append(pretty ? ": " : ":");
                    break;
                case ' ': case '\t': case '\n': case '\r':
                    if (!pretty) break;
                    out.append(c);
                    break;
                default:
                    out.append(c);
            }
        }
        if (inStr) throw new IllegalArgumentException("نص غير مغلق");
        if (depth != 0) throw new IllegalArgumentException("أقواس غير متوازنة");
        String s = out.toString();
        return pretty ? s.replaceAll("\\n\\s*\\n", "\n") : s.replaceAll("\\s{2,}", " ").trim();
    }

    private static void newline(StringBuilder out, int depth, String indent) {
        out.append('\n');
        for (int i = 0; i < depth; i++) out.append(indent);
    }

    // ---------- UUID / time ----------
    public static String uuid() {
        return UUID.randomUUID().toString();
    }

    public static String tsToDate(long seconds) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(seconds * 1000L)) + " UTC";
    }

    public static long dateToTs(String text) {
        String s = text == null ? "" : text.trim();
        String[] patterns = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd"};
        for (String p : patterns) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(p, Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("UTC"));
                f.setLenient(false);
                return f.parse(s).getTime() / 1000L;
            } catch (Exception ignored) { }
        }
        throw new IllegalArgumentException("صيغة التاريخ غير مفهومة — استخدم 2026-12-17 18:30:00");
    }
}
