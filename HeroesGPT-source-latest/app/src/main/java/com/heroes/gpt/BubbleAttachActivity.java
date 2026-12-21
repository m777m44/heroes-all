package com.heroes.gpt;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import java.io.InputStream;

/**
 * منتقي ملفات حقيقي للفقاعة العائمة: يقرأ الملف المختار ويسلّمه للخدمة.
 */
public class BubbleAttachActivity extends Activity {

    private static final int REQ = 4411;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(i,
                    AppLocale.t(this, "Pick a file", "اختر ملفًا")), REQ);
        } catch (Throwable t) {
            finish();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            String name = "file";
            String text = "";
            try {
                String[] proj = {android.provider.OpenableColumns.DISPLAY_NAME};
                android.database.Cursor c = getContentResolver().query(uri, proj, null, null, null);
                if (c != null) {
                    if (c.moveToFirst()) name = c.getString(0);
                    c.close();
                }
            } catch (Throwable ignored) { }
            try {
                InputStream in = getContentResolver().openInputStream(uri);
                if (in != null) {
                    byte[] buf = new byte[16384];
                    int n = in.read(buf);
                    in.close();
                    if (n > 0) {
                        String s = new String(buf, 0, Math.min(n, 16000), "UTF-8");
                        // نرسل النص فقط لو يبدو نصًا مقروءًا
                        int printable = 0;
                        for (int k = 0; k < s.length(); k++) {
                            char ch = s.charAt(k);
                            if (ch >= 32 || ch == '\n' || ch == '\r' || ch == '\t') printable++;
                        }
                        if (printable > s.length() * 0.85) text = s;
                    }
                }
            } catch (Throwable ignored) { }
            final String fName = name;
            final String fText = text;
            final String mime = String.valueOf(getContentResolver().getType(uri));
            if (mime.startsWith("image/")) {
                // v78.1: تحليل الصورة بنموذج بصري وإرسال الوصف إلى الفقاعة
                final Uri fUri = uri;
                new Thread(() -> {
                    String desc = describeImage(fUri, fName);
                    try { FloatingBubbleService.deliverAttachment(fName, desc); } catch (Throwable ignored) { }
                }).start();
            } else if (fText != null && !fText.trim().isEmpty()) {
                // v78.2: تحليل الملف عبر منظومة الوكلاء الكاملة (سياق + مهارات + أدوات)
                new Thread(() -> {
                    String analysis = analyzeWithAgents(fName, fText);
                    try { FloatingBubbleService.deliverAttachment(fName, analysis); } catch (Throwable ignored) { }
                }).start();
            } else {
                try {
                    FloatingBubbleService.deliverAttachment(fName, fText);
                } catch (Throwable ignored) { }
            }
            Toast.makeText(this, name, Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    /** يصف صورة عبر نموذج متعدد الوسائط ويعيد الوصف نصيًا. */
    private String describeImage(Uri uri, String name) {
        try {
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return "";
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            byte[] bytes = bos.toByteArray();
            if (bytes.length > 3500000) return AppLocale.t(this, "Image too large (max 3.5MB).",
                    "الصورة كبيرة جدًا (الحد 3.5 ميجا).");
            String b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);
            String mime = String.valueOf(getContentResolver().getType(uri));
            if (!mime.startsWith("image/")) mime = "image/jpeg";

            org.json.JSONArray content = new org.json.JSONArray();
            content.put(new org.json.JSONObject().put("type", "text").put("text",
                    AppLocale.t(this, "Describe this image in detail, in Arabic.", "صف هذه الصورة بالتفصيل بالعربية.")));
            content.put(new org.json.JSONObject().put("type", "image_url")
                    .put("image_url", new org.json.JSONObject().put("url", "data:" + mime + ";base64," + b64)));

            // v78.2: جرّب كل المزوّدات المتاحة حتى ينجح أحدها
            java.util.List<Provider> all = Stores.providers(this);
            Provider first = HeroesAllAgent.pickProvider(this, null);
            if (first != null) {
                all.remove(first);
                all.add(0, first);
            }
            for (Provider p : all) {
                try {
                    String out = Api.chatParts(p,
                            "You are a precise image describer. Answer in the user's language.", content);
                    if (out != null && !out.trim().isEmpty()) return out.trim();
                } catch (Throwable ignored) { }
            }
            return AppLocale.t(this, "No vision provider could read the image.",
                    "لم يتمكن أي مزوّد من قراءة الصورة.");
        } catch (Throwable t) {
            return AppLocale.t(this, "Could not read the image.", "تعذّر قراءة الصورة.");
        }
    }


    /** يحلّل ملفًا نصيًا باستخدام منظومة HEROES الكاملة (وكلاء + سياق + مهارات). */
    private String analyzeWithAgents(String name, String text) {
        try {
            final StringBuilder out = new StringBuilder();
            final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            String prompt = AppLocale.t(this,
                    "Analyze the attached file and give a precise summary, key points, and any problems.\n\nFile: ",
                    "حلّل الملف المرفق وأعطني ملخصًا دقيقًا ونقاطًا مهمة وأي مشاكل.\n\nالملف: ")
                    + name + "\n\n" + (text.length() > 12000 ? text.substring(0, 12000) + "…" : text);
            Provider p = HeroesAllAgent.pickProvider(this, null);
            HeroesAllAgent.run(this, p, prompt, "", HeroesAllAgent.TEAM_HEROES, false,
                    new HeroesAllAgent.Callbacks() {
                        @Override public void onDelta(String chunk) { if (chunk != null) out.append(chunk); }
                        @Override public void onDone(String answer, java.util.List<String> steps) {
                            if (answer != null && !answer.trim().isEmpty()) {
                                out.setLength(0);
                                out.append(answer);
                            }
                            latch.countDown();
                        }
                        @Override public void onThinking(String label, String icon) { }
                        @Override public void onError(String msg) { latch.countDown(); }
                        @Override public void onTeamUpdate(String a, String b, String c, String d) { }
                        @Override public void onStep(String stepLine) { }
                    });
            try { latch.await(90, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable ignored) { }
            String r = out.toString().trim();
            return r.isEmpty() ? text : r;
        } catch (Throwable t) {
            return text;
        }
    }

}
