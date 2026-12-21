package com.heroes.gpt;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** مكتبة موارد المطوّر: تصاميم 3D · أيقونات · مكوّنات · تدرجات · خطوط عربية · صور. */
public class MmResourcesActivity extends Activity {

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_resources);
        findViewById(R.id.mm_rs_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        LinearLayout host = (LinearLayout) findViewById(R.id.mm_rs_list);
        try (InputStream in = getAssets().open("mm_resources.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            JSONObject root = new JSONObject(bo.toString("UTF-8"));
            JSONArray cats = root.optJSONArray("categories");
            for (int i = 0; cats != null && i < cats.length(); i++) {
                JSONObject c = cats.optJSONObject(i);
                if (c == null) continue;
                TextView head = new TextView(this);
                head.setText(c.optString("name"));
                head.setTextColor(0xFFC77DFF);
                head.setTextSize(13f);
                head.setTypeface(null, android.graphics.Typeface.BOLD);
                int p = dp(8);
                head.setPadding(0, p * 2, 0, p);
                host.addView(head);
                JSONArray items = c.optJSONArray("items");
                for (int k = 0; items != null && k < items.length(); k++) {
                    JSONObject it = items.optJSONObject(k);
                    if (it == null) continue;
                    final String url = it.optString("u");
                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setBackgroundResource(R.drawable.mm_card);
                    int cp = dp(14);
                    card.setPadding(cp, cp, cp, cp);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.bottomMargin = dp(8);
                    card.setLayoutParams(lp);
                    TextView t = new TextView(this);
                    t.setText(it.optString("t"));
                    t.setTextColor(0xFFF2F6FF);
                    t.setTextSize(13.5f);
                    t.setTypeface(null, android.graphics.Typeface.BOLD);
                    card.addView(t);
                    TextView d = new TextView(this);
                    d.setText(it.optString("d"));
                    d.setTextColor(0xFF93A2C4);
                    d.setTextSize(11.5f);
                    card.addView(d);
                    card.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            try { AuthBrowser.open(MmResourcesActivity.this, url); }
                            catch (Throwable t2) {
                                try { startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(url))); } catch (Throwable ignored) { }
                            }
                        }
                    });
                    host.addView(card);
                }
            }
        } catch (Throwable ignored) { }
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
