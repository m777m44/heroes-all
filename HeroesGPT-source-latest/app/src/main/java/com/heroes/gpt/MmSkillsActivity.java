package com.heroes.gpt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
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

/** مكتبة 1002 مهارة من Ps-Agent — أوفلاين، بحث وتصنيف وتفاصيل كاملة. */
public class MmSkillsActivity extends Activity {

    static final class Sk { String f, t, c, s; String search; }

    private final List<Sk> all = new ArrayList<Sk>();
    private LinearLayout list;
    private EditText search;
    private TextView count;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_skills);
        list = (LinearLayout) findViewById(R.id.mm_sk_list);
        search = (EditText) findViewById(R.id.mm_sk_search);
        count = (TextView) findViewById(R.id.mm_sk_count);
        findViewById(R.id.mm_sk_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { render(); }
        });
        loadAsync();
    }

    /** تحميل وفهرسة 1002 مهارة في الخلفية — لا تجميد للواجهة. */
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
        }, "mm-skills-load").start();
    }

    private void load() {
        try (InputStream in = getAssets().open("skills_index.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            JSONArray arr = new JSONArray(bo.toString("UTF-8"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Sk k = new Sk();
                k.f = o.optString("f"); k.t = o.optString("t");
                k.c = o.optString("c"); k.s = o.optString("s");
                k.search = (k.t + " " + k.c + " " + k.f + " " + k.s).toLowerCase(Locale.ROOT);
                all.add(k);
            }
        } catch (Throwable ignored) { }
    }

    private void render() {
        if (list == null) return;
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        list.removeAllViews();
        int shown = 0;
        for (Sk k : all) {
            if (!q.isEmpty() && !k.search.contains(q)) continue;
            if (shown >= 60) break;
            list.addView(row(k));
            shown++;
        }
        if (count != null) count.setText(shown + " من " + all.size() + " مهارة");
    }

    private View row(final Sk k) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.mm_card);
        int p = Math.round(14 * getResources().getDisplayMetrics().density);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = p / 2;
        card.setLayoutParams(lp);
        TextView t = new TextView(this);
        t.setText(k.t); t.setTextColor(0xFFF2F6FF); t.setTextSize(13.5f);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(t);
        TextView c = new TextView(this);
        c.setText(k.c); c.setTextColor(0xFF93A2C4); c.setTextSize(11f);
        card.addView(c);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { open(k); }
        });
        return card;
    }

    private void open(Sk k) {
        String body;
        try (java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(
                getAssets().open("skills_ps.zip"))) {
            body = "تعذّر قراءة الملف";
            java.util.zip.ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (e.getName().equals(k.f)) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = z.read(buf)) > 0) bo.write(buf, 0, n);
                    body = bo.toString("UTF-8");
                    break;
                }
            }
        } catch (Throwable t) { body = "تعذّر قراءة الملف: " + t.getClass().getSimpleName(); }
        if (body.length() > 20000) body = body.substring(0, 20000) + "\n… (مقطوع)";
        TextView tv = new TextView(this);
        tv.setText(body); tv.setTextSize(11f); tv.setTextIsSelectable(true);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        int p = Math.round(14 * getResources().getDisplayMetrics().density);
        tv.setPadding(p, p, p, p);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this).setTitle(k.t).setView(sv)
                .setPositiveButton("إغلاق", null).show();
    }
}
