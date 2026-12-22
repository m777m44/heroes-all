package com.heroes.gpt;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * v82.9: خصوصية — يبيّن ما تبقّى من بياناتك على الجهاز، ويمسحه عند الطلب.
 * مكتوب لبنية HEROES (بدل نسخة buddy).
 */
final class PrivateLeft {

    static final class Item {
        public final String label;
        public final long bytes;
        public final File path;

        Item(String label, long bytes, File path) {
            this.label = label; this.bytes = bytes; this.path = path;
        }
    }

    private PrivateLeft() { }

    /** يجمع كل ما تبقّى من بيانات محلية. */
    static List<Item> scan(Context c) {
        List<Item> out = new ArrayList<>();
        if (c == null) return out;
        try {
            add(out, "المحادثات والإعدادات", new File(c.getFilesDir().getParentFile(), "shared_prefs"));
            add(out, "ملفات التطبيق", c.getFilesDir());
            add(out, "الذاكرة المؤقتة", c.getCacheDir());
            add(out, "قاعدة البيانات", new File(c.getFilesDir().getParentFile(), "databases"));
        } catch (Throwable ignored) { }
        return out;
    }

    private static void add(List<Item> out, String label, File dir) {
        try {
            if (dir == null || !dir.exists()) return;
            long size = sizeOf(dir);
            if (size > 0) out.add(new Item(label, size, dir));
        } catch (Throwable ignored) { }
    }

    static long sizeOf(File f) {
        try {
            if (f == null || !f.exists()) return 0;
            if (f.isFile()) return f.length();
            File[] kids = f.listFiles();
            if (kids == null) return 0;
            long total = 0;
            for (File k : kids) total += sizeOf(k);
            return total;
        } catch (Throwable t) { return 0; }
    }

    /** الحجم الكلي. */
    static long total(Context c) {
        long t = 0;
        for (Item i : scan(c)) t += i.bytes;
        return t;
    }

    /** يمسح الذاكرة المؤقتة فقط — آمن. */
    static long clearCache(Context c) {
        long freed = 0;
        try {
            File cache = c.getCacheDir();
            freed = sizeOf(cache);
            deleteChildren(cache);
        } catch (Throwable ignored) { }
        Events.state("cache cleared " + Helpers.size(freed));
        return freed;
    }

    private static void deleteChildren(File dir) {
        try {
            File[] kids = dir.listFiles();
            if (kids == null) return;
            for (File k : kids) {
                if (k.isDirectory()) { deleteChildren(k); k.delete(); }
                else k.delete();
            }
        } catch (Throwable ignored) { }
    }

    /** تقرير: ماذا تبقّى وكم حجمه. */
    static String report(Context c) {
        List<Item> items = scan(c);
        if (items.isEmpty()) return "لا بيانات محلية متبقية.";
        StringBuilder sb = new StringBuilder();
        long t = 0;
        for (Item i : items) {
            sb.append("• ").append(i.label).append(" — ").append(Helpers.size(i.bytes)).append('\n');
            t += i.bytes;
        }
        sb.append("\nالإجمالي: ").append(Helpers.size(t));
        return sb.toString();
    }
}
