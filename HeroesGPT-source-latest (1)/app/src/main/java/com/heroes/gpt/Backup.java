package com.heroes.gpt;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** نسخ احتياطي/استعادة لكل بيانات التطبيق (محادثات · إعدادات · مشاريع). */
final class Backup {

    private Backup() { }

    /** ينشئ ملف zip بكل بيانات التطبيق ويعيد مساره. */
    static File export(Context c) throws Exception {
        File dir = new File(c.getCacheDir(), "backup");
        if (!dir.exists()) dir.mkdirs();
        String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                .format(new java.util.Date());
        File out = new File(dir, "HEROES-backup-" + stamp + ".zip");

        ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(out));
        File data = c.getFilesDir().getParentFile();     // /data/data/<pkg>
        addDir(zos, new File(data, "shared_prefs"), "shared_prefs");
        addDir(zos, c.getFilesDir(), "files");
        zos.close();
        return out;
    }

    private static void addDir(ZipOutputStream zos, File dir, String prefix) throws Exception {
        if (dir == null || !dir.exists()) return;
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File f : kids) {
            if (f.isDirectory()) { addDir(zos, f, prefix + "/" + f.getName()); continue; }
            FileInputStream in = new FileInputStream(f);
            zos.putNextEntry(new ZipEntry(prefix + "/" + f.getName()));
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
            zos.closeEntry();
            in.close();
        }
    }

    /** يستعيد نسخة احتياطية من ملف zip مختار. */
    static int restore(Context c, Uri uri) throws Exception {
        File data = c.getFilesDir().getParentFile();
        InputStream raw = c.getContentResolver().openInputStream(uri);
        if (raw == null) return 0;
        ZipInputStream zis = new ZipInputStream(raw);
        int count = 0;
        ZipEntry e;
        byte[] buf = new byte[8192];
        while ((e = zis.getNextEntry()) != null) {
            String name = e.getName();
            if (name.contains("..")) continue;
            File target;
            if (name.startsWith("shared_prefs/")) {
                target = new File(new File(data, "shared_prefs"), name.substring("shared_prefs/".length()));
            } else if (name.startsWith("files/")) {
                target = new File(c.getFilesDir(), name.substring("files/".length()));
            } else {
                continue;
            }
            File parent = target.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            FileOutputStream out = new FileOutputStream(target);
            int n;
            while ((n = zis.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            count++;
        }
        zis.close();
        return count;
    }

    // ——— v84.0: نسخ احتياطي تلقائي مجدول ———

    private static final String K_LAST = "backup_last_at";
    private static final String K_INTERVAL_H = "backup_interval_hours";
    private static final String K_KEEP = "backup_keep_count";

    /** كل كم ساعة نأخذ نسخة؟ (0 = معطّل) */
    static int intervalHours(Context c) {
        return Prefs.num(c, K_INTERVAL_H, 24);
    }

    static void setIntervalHours(Context c, int h) {
        Prefs.set(c, K_INTERVAL_H, Math.max(0, h));
    }

    static int keepCount(Context c) {
        return Math.max(1, Prefs.num(c, K_KEEP, 5));
    }

    /** متى آخر نسخة؟ */
    static long lastAt(Context c) {
        return Helpers.toLong(Prefs.str(c, K_LAST, "0"), 0L);
    }

    /** هل حان وقت نسخة جديدة؟ */
    static boolean isDue(Context c) {
        int h = intervalHours(c);
        if (h <= 0) return false;
        long last = lastAt(c);
        if (last <= 0) return true;
        return System.currentTimeMillis() - last >= h * 3_600_000L;
    }

    /** يأخذ نسخة إن حان الوقت — يعيد الملف أو null. */
    static File autoIfDue(Context c) {
        try {
            if (!isDue(c)) return null;
            File f = export(c);
            Prefs.set(c, K_LAST, String.valueOf(System.currentTimeMillis()));
            prune(c);
            Events.state("auto-backup " + Helpers.size(f.length()));
            return f;
        } catch (Throwable t) { return null; }
    }

    /** يحتفظ بآخر N نسخة فقط. */
    static int prune(Context c) {
        int removed = 0;
        try {
            File dir = new File(c.getCacheDir(), "backup");
            if (!dir.exists()) return 0;
            File[] all = dir.listFiles((d, n) -> n.startsWith("HEROES-backup-") && n.endsWith(".zip"));
            if (all == null) return 0;
            java.util.Arrays.sort(all, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            int keep = keepCount(c);
            for (int i = keep; i < all.length; i++) {
                if (all[i].delete()) removed++;
            }
        } catch (Throwable ignored) { }
        return removed;
    }

    /** كل النسخ الموجودة (الأحدث أولًا). */
    static java.util.List<File> list(Context c) {
        java.util.List<File> out = new java.util.ArrayList<>();
        try {
            File dir = new File(c.getCacheDir(), "backup");
            File[] all = dir.listFiles((d, n) -> n.startsWith("HEROES-backup-") && n.endsWith(".zip"));
            if (all == null) return out;
            java.util.Arrays.sort(all, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            for (File f : all) out.add(f);
        } catch (Throwable ignored) { }
        return out;
    }

    /** وصف حالة النسخ التلقائي. */
    static String status(Context c) {
        int h = intervalHours(c);
        if (h <= 0) return "النسخ التلقائي معطّل";
        long last = lastAt(c);
        return "كل " + h + "س · آخر نسخة: "
                + (last <= 0 ? "لم تُؤخذ بعد" : Helpers.ago(last))
                + " · محفوظ " + list(c).size();
    }

}
