package com.heroes.gpt;

import android.content.Context;
import android.content.res.AssetManager;

import org.tensorflow.lite.Interpreter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

/**
 * v80.3: نموذج محلي (TFLite) للمهام البسيطة عند انقطاع الإنترنت.
 * يعمل فقط إذا وُضع ملف .tflite في assets/models/ — وإلا يرجع false بهدوء.
 */
final class LocalModel {

    private static Interpreter interpreter;
    private static String modelName = "";
    private static boolean tried = false;

    private LocalModel() { }

    /** هل يوجد نموذج محلي جاهز؟ */
    static boolean available(Context c) {
        ensure(c);
        return interpreter != null;
    }

    static String name() { return modelName; }

    private static synchronized void ensure(Context c) {
        if (tried) return;
        tried = true;
        try {
            AssetManager am = c.getAssets();
            String[] files = am.list("models");
            if (files == null) return;
            for (String f : files) {
                if (!f.toLowerCase().endsWith(".tflite")) continue;
                File out = new File(c.getFilesDir(), f);
                if (!out.exists() || out.length() == 0) {
                    InputStream in = am.open("models/" + f);
                    FileOutputStream os = new FileOutputStream(out);
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    os.close();
                    in.close();
                }
                ByteBuffer bb;
                try (java.io.FileInputStream is = new java.io.FileInputStream(out);
                     FileChannel ch = is.getChannel()) {
                    bb = ch.map(FileChannel.MapMode.READ_ONLY, 0, ch.size());
                    bb.order(ByteOrder.nativeOrder());
                }
                interpreter = new Interpreter(bb);
                modelName = f;
                return;
            }
        } catch (Throwable ignored) {
            interpreter = null;
        }
    }

    /** تصنيف نصي بسيط: يعيد فئات بسيطة أو null لو النموذج غير مناسب. */
    static String classify(Context c, String text) {
        ensure(c);
        if (interpreter == null || text == null) return null;
        try {
            int[] shape = interpreter.getInputTensor(0).shape();
            int len = 1;
            for (int d : shape) len *= d;
            ByteBuffer in = ByteBuffer.allocateDirect(len * 4).order(ByteOrder.nativeOrder());
            int words = Math.max(1, Math.min(len, text.split("\\s+").length));
            for (int i = 0; i < len; i++) {
                in.putFloat(i < words ? (float) Math.min(1.0, text.length() / 100.0) : 0f);
            }
            int outLen = 1;
            for (int d : interpreter.getOutputTensor(0).shape()) outLen *= d;
            float[][] out = new float[1][Math.max(1, outLen)];
            interpreter.run(in, out);
            int best = 0;
            for (int i = 1; i < out[0].length; i++) if (out[0][i] > out[0][best]) best = i;
            return "class_" + best + " (" + String.format(java.util.Locale.US, "%.2f", out[0][best]) + ")";
        } catch (Throwable t) {
            return null;
        }
    }
}
