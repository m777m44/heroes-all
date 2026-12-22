package com.heroes.gpt;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;

/** سطح مكتب Debian عبر noVNC (WebSocket على 127.0.0.1:6080). */
public class MmDesktopActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_desktop);
        findViewById(R.id.mm_dk_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_dk_native).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new android.content.Intent(MmDesktopActivity.this, MmDesktopNativeActivity.class)); }
                catch (Throwable ignored) { }
            }
        });
        findViewById(R.id.mm_dk_reload).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    ((WebView) findViewById(R.id.mm_dk_web)).loadUrl(url());
                } catch (Throwable ignored) { }
            }
        });
        try {
            WebView wv = (WebView) findViewById(R.id.mm_dk_web);
            WebSettings s = wv.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setMediaPlaybackRequiresUserGesture(false);
            wv.setWebViewClient(new WebViewClient());
            wv.loadUrl(url());
        } catch (Throwable t) {
            TextView tv = (TextView) findViewById(R.id.mm_dk_back);
            if (tv != null) tv.setText("تعذّر تحميل سطح المكتب");
        }
    }

    private String url() {
        try {
            if (!DesktopLauncher.portOpen(5900)) {
                // لا نُجمّد الخيط الرئيسي — نشغّل الخدمات في الخلفية
                new Thread(new Runnable() {
                    @Override public void run() { DesktopLauncher.start(MmDesktopActivity.this); }
                }).start();
            }
        } catch (Throwable ignored) { }
        return "http://127.0.0.1:6080/vnc_lite.html?autoconnect=1&resize=remote&reconnect=1&compression=1&quality=7";
    }
}
