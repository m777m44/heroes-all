package com.heroes.gpt;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v83.0: مزوّد ملفات موحّد — سرد · مشاركة · نوع MIME · حذف آمن.
 * يستخدم FileProvider الموجود في المانيفست (authority: <pkg>.fileprovider).
 */
final class FilesProvider {

    static final class Entry {
        public final String name;
        public final long bytes;
        public final boolean dir;
        public final String mime;

        Entry(String name, long bytes, boolean dir, String mime) {
            this.name = name; this.bytes = bytes; this.dir = dir; this.mime = mime;
        }

        public String label() {
            return (dir ? "📁 " : "📄 ") + name + (dir ? "" : "  " + Helpers.size(bytes));
        }
    }

    private FilesProvider() { }

    /** مجلد العمل الخاص بالتطبيق (مشاريع/ملفات). */
    static File root(Context c) {
        File f = new File(c.getFilesDir(), "workspace");
        if (!f.exists()) f.mkdirs();
        return f;
    }

    /** سرد محتويات مجلد. */
    static List<Entry> list(Context c, File dir) {
        List<Entry> out = new ArrayList<>();
        try {
            File[] kids = (dir == null ? root(c) : dir).listFiles();
            if (kids == null) return out;
            java.util.Arrays.sort(kids, (a, b) -> {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            });
            for (File k : kids) {
                out.add(new Entry(k.getName(), k.isDirectory() ? 0 : k.length(),
                        k.isDirectory(), mime(k.getName())));
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** نوع MIME من الامتداد. */
    static String mime(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".html") || n.endsWith(".htm")) return "text/html";
        if (n.endsWith(".css")) return "text/css";
        if (n.endsWith(".js")) return "application/javascript";
        if (n.endsWith(".json")) return "application/json";
        if (n.endsWith(".md") || n.endsWith(".txt")) return "text/plain";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".gif")) return "image/gif";
        if (n.endsWith(".pdf")) return "application/pdf";
        if (n.endsWith(".zip")) return "application/zip";
        if (n.endsWith(".apk")) return "application/vnd.android.package-archive";
        if (n.endsWith(".mp4")) return "video/mp4";
        if (n.endsWith(".mp3")) return "audio/mpeg";
        return "application/octet-stream";
    }

    /** Uri آمن للمشاركة عبر FileProvider. */
    static Uri uriFor(Context c, File f) {
        try {
            return androidx.core.content.FileProvider.getUriForFile(
                    c, c.getPackageName() + ".fileprovider", f);
        } catch (Throwable t) { return null; }
    }

    /** يشارك ملفًا عبر أي تطبيق. */
    static boolean share(Context c, File f) {
        try {
            Uri u = uriFor(c, f);
            if (u == null) return false;
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(mime(f.getName()));
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(Intent.createChooser(i, "مشاركة").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Events.state("share " + f.getName());
            return true;
        } catch (Throwable t) { return false; }
    }

    /** حذف آمن داخل مساحة التطبيق فقط. */
    static boolean delete(Context c, File f) {
        try {
            if (f == null) return false;
            String base = c.getFilesDir().getCanonicalPath();
            if (!f.getCanonicalPath().startsWith(base)) return false;   // خارج المساحة
            return f.delete();
        } catch (Throwable t) { return false; }
    }

    /** حفظ نص كملف في مساحة العمل. */
    static File write(Context c, String name, String content) {
        try {
            File f = new File(root(c), name);
            java.io.FileWriter w = new java.io.FileWriter(f, false);
            w.write(content == null ? "" : content);
            w.close();
            return f;
        } catch (Throwable t) { return null; }
    }

    /** قراءة نص من ملف في مساحة العمل. */
    static String read(Context c, String name) {
        try {
            File f = new File(root(c), name);
            if (!f.exists()) return "";
            byte[] b = new byte[(int) Math.min(f.length(), 2_000_000)];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int n = in.read(b);
            in.close();
            return n <= 0 ? "" : new String(b, 0, n, "UTF-8");
        } catch (Throwable t) { return ""; }
    }
}
