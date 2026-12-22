package com.heroes.gpt;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * v83.1: صورة وجه مخصّصة للفقاعة — تُحفظ داخل التطبيق وتبقى بعد التحديث.
 * تُصغَّر إلى 256px لتظهر حادة على أي شاشة.
 */
final class FacePicture {

    private static final int SIDE = 256;
    private static final String NAME = "face_custom.png";

    private FacePicture() { }

    static File file(Context c) { return new File(c.getFilesDir(), NAME); }

    static boolean has(Context c) {
        try { File f = file(c); return f.exists() && f.length() > 0; }
        catch (Throwable t) { return false; }
    }

    /** يحفظ الصورة المختارة (مُصغَّرة) ويعيد نجاح العملية. */
    static boolean save(Context c, Uri uri) {
        try {
            InputStream in = c.getContentResolver().openInputStream(uri);
            if (in == null) return false;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, opts);
            in.close();

            int sample = 1;
            while ((opts.outWidth / sample) > SIDE * 2 || (opts.outHeight / sample) > SIDE * 2) sample *= 2;

            InputStream in2 = c.getContentResolver().openInputStream(uri);
            if (in2 == null) return false;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = Math.max(1, sample);
            Bitmap bmp = BitmapFactory.decodeStream(in2, null, o2);
            in2.close();
            if (bmp == null) return false;

            int w = bmp.getWidth(), h = bmp.getHeight();
            int side = Math.min(w, h);
            Bitmap square = Bitmap.createBitmap(bmp, (w - side) / 2, (h - side) / 2, side, side);
            Bitmap scaled = Bitmap.createScaledBitmap(square, SIDE, SIDE, true);

            FileOutputStream out = new FileOutputStream(file(c));
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            if (square != bmp) bmp.recycle();
            Events.state("face saved");
            return true;
        } catch (Throwable t) { return false; }
    }

    /** يرجع للوجه الافتراضي. */
    static void clear(Context c) {
        try { file(c).delete(); } catch (Throwable ignored) { }
    }

    /** مسار الصورة إن وُجدت، أو null. */
    static String path(Context c) {
        return has(c) ? file(c).getAbsolutePath() : null;
    }
}
