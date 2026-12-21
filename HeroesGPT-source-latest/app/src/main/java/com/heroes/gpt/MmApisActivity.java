package com.heroes.gpt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * كتالوج واجهات AI — 143 نقطة من prexzyapis.com (منقولة من PrexzyStudio) تعمل أوفلاين:
 * بحث، تصنيف، تفاصيل كل نقطة (method · params · auth) ونسخ الرابط.
 */
public class MmApisActivity extends Activity {

    static final class Ep {
        String name, desc, url, method, auth, cat, catLabel, params;
        String search;
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Ep> all = new ArrayList<Ep>();
    private LinearLayout list;
    private EditText search;
    private TextView count;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_apis);

        list = (LinearLayout) findViewById(R.id.mm_api_list);
        search = (EditText) findViewById(R.id.mm_api_search);
        count = (TextView) findViewById(R.id.mm_api_count);

        findViewById(R.id.mm_api_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { render(); }
        });

        loadAsync();
    }

    private void loadAsync() {
        final long t0 = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override public void run() {
                load();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        render();
                        try {
                            long ms = System.currentTimeMillis() - t0;
                            if (count != null) count.setText(count.getText() + " · " + ms + "ms");
                        } catch (Throwable ignored) { }
                    }
                });
            }
        }, "mm-apis-load").start();
    }

    private void load() {
        try (InputStream in = getAssets().open("mm_endpoints.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            JSONObject root = new JSONObject(bo.toString("UTF-8"));
            JSONArray arr = root.optJSONArray("endpoints");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Ep e = new Ep();
                    e.name = o.optString("name");
                    e.desc = o.optString("description");
                    e.url = o.optString("endpoint");
                    e.method = o.optString("method", "GET");
                    e.auth = o.optString("auth", "none");
                    e.cat = o.optString("category");
                    e.catLabel = o.optString("categoryLabel", e.cat);
                    JSONArray p = o.optJSONArray("params");
                    StringBuilder ps = new StringBuilder();
                    if (p != null) {
                        for (int k = 0; k < p.length(); k++) {
                            JSONObject po = p.optJSONObject(k);
                            if (po == null) continue;
                            if (ps.length() > 0) ps.append(" · ");
                            ps.append(po.optString("key")).append(po.optBoolean("required") ? "*" : "");
                        }
                    }
                    e.params = ps.toString();
                    e.search = (e.name + " " + e.desc + " " + e.catLabel + " " + e.url).toLowerCase(Locale.ROOT);
                    all.add(e);
                }
            }
        } catch (Throwable ignored) { }
    }

    private void render() {
        if (list == null) return;
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        list.removeAllViews();
        int shown = 0;
        for (Ep e : all) {
            if (!q.isEmpty() && !e.search.contains(q)) continue;
            if (shown >= 80) break;
            list.addView(row(e));
            shown++;
        }
        if (count != null) count.setText(shown + " من " + all.size() + " واجهة");
    }

    private View row(final Ep e) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.mm_card);
        int p = dp(14);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);

        TextView title = new TextView(this);
        title.setText(e.name);
        title.setTextColor(0xFFF2F6FF);
        title.setTextSize(14f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText(e.method + " · " + e.catLabel + (e.auth.equals("none") ? " · بدون مفتاح" : " · يحتاج مفتاح"));
        sub.setTextColor(0xFF93A2C4);
        sub.setTextSize(11.5f);
        card.addView(sub);

        if (!e.params.isEmpty()) {
            TextView pr = new TextView(this);
            pr.setText("المعاملات: " + e.params);
            pr.setTextColor(0xFF6B7A99);
            pr.setTextSize(10.5f);
            card.addView(pr);
        }

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { details(e); }
        });
        return card;
    }

    private void details(final Ep e) {
        try {
            new AlertDialog.Builder(this)
                    .setTitle(e.name)
                    .setMessage(e.desc + "\n\n" + e.method + " " + e.url
                            + "\n\nالمعاملات: " + (e.params.isEmpty() ? "—" : e.params)
                            + "\nالمصادقة: " + e.auth
                            + "\nالتصنيف: " + e.catLabel)
                    .setPositiveButton("نسخ الرابط", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            try {
                                android.content.ClipboardManager cm =
                                        (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                                if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("api", e.url));
                            } catch (Throwable ignored) { }
                        }
                    })
                    .setNeutralButton("جرّب الواجهة", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { tryIt(e); }
                    })
                    .setNegativeButton("إغلاق", null)
                    .show();
        } catch (Throwable ignored) { }
    }

    /** يجرّب الواجهة فعليًا: إدخال prompt ثم طلب HTTP وعرض الرد. */
    private void tryIt(final Ep e) {
        final EditText in = new EditText(this);
        in.setHint("اكتب prompt…");
        in.setTextSize(13f);
        in.setMinLines(2);
        new AlertDialog.Builder(this)
                .setTitle("تجربة: " + e.name)
                .setView(in)
                .setPositiveButton("إرسال", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String q = in.getText().toString().trim();
                        if (q.isEmpty()) q = "hello";
                        runRequest(e, q);
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void runRequest(final Ep e, final String prompt) {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        try {
            pd.setMessage("بينادي الواجهة…");
            pd.setCancelable(false);
            pd.show();
        } catch (Throwable ignored) { }

        new Thread(new Runnable() {
            @Override public void run() {
                String out;
                try {
                    out = call(e, prompt);
                } catch (Throwable t) {
                    out = "خطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage();
                }
                final String res = out;
                ui.post(new Runnable() {
                    @Override public void run() {
                        try { if (pd.isShowing()) pd.dismiss(); } catch (Throwable ignored) { }
                        showResult(e, prompt, res);
                    }
                });
            }
        }, "mm-api-try").start();
    }

    private String call(Ep e, String prompt) throws Exception {
        String url = e.url;
        java.net.HttpURLConnection c;
        if ("POST".equalsIgnoreCase(e.method)) {
            c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            String body = "prompt=" + java.net.URLEncoder.encode(prompt, "UTF-8")
                    + "&message=" + java.net.URLEncoder.encode(prompt, "UTF-8")
                    + "&q=" + java.net.URLEncoder.encode(prompt, "UTF-8");
            java.io.OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.close();
        } else {
            String sep = url.contains("?") ? "&" : "?";
            c = (java.net.HttpURLConnection) new java.net.URL(url + sep
                    + "prompt=" + java.net.URLEncoder.encode(prompt, "UTF-8")).openConnection();
        }
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.setRequestProperty("Accept", "application/json,text/plain,*/*");
        c.setRequestProperty("User-Agent", "HeroesGPT/1.0 (Android)");
        int code = c.getResponseCode();
        java.io.InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (is != null) {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(is, "UTF-8"));
            String line;
            int lines = 0;
            while ((line = r.readLine()) != null && lines++ < 400) sb.append(line).append('\n');
            r.close();
        }
        c.disconnect();
        String body = sb.toString();
        if (body.length() > 12000) body = body.substring(0, 12000) + "\n… (مقطوع)";
        return "HTTP " + code + "\n\n" + (body.isEmpty() ? "(رد فاضي)" : body);
    }

    private void showResult(Ep e, String prompt, String result) {
        try {
            TextView tv = new TextView(this);
            tv.setText(result);
            tv.setTextSize(11.5f);
            tv.setTypeface(android.graphics.Typeface.MONOSPACE);
            tv.setTextIsSelectable(true);
            int p = dp(14);
            tv.setPadding(p, p, p, p);
            android.widget.ScrollView sv = new android.widget.ScrollView(this);
            sv.addView(tv);
            new AlertDialog.Builder(this)
                    .setTitle("نتيجة: " + e.name)
                    .setView(sv)
                    .setPositiveButton("نسخ الرد", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { }
                    })
                    .setNegativeButton("إغلاق", null)
                    .show();
        } catch (Throwable ignored) { }
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
