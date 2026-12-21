package com.heroes.gpt;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.TextView;

/**
 * متصفح داخلي بجلسة محفوظة: كل موقع يتفتح جوّه التطبيق وتُسجّل دخولك عليه بنفسه،
 * والكوكيز بتفضل محفوظة فما تحتاجش تسجّل تاني.
 */
public class MmWebLoginActivity extends Activity {

    static final String EXTRA_URL = "url";
    static final String EXTRA_TITLE = "title";

    private WebView web;
    private EditText bar;
    private TextView title;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        try { setContentView(R.layout.activity_mm_weblogin); } catch (Throwable t) { finish(); return; }

        web = (WebView) findViewById(R.id.mm_wl_web);
        bar = (EditText) findViewById(R.id.mm_wl_bar);
        title = (TextView) findViewById(R.id.mm_wl_title);

        try {
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setDatabaseEnabled(true);
            s.setJavaScriptCanOpenWindowsAutomatically(true);
            s.setSupportMultipleWindows(false);
            s.setLoadWithOverviewMode(true);
            s.setUseWideViewPort(true);
            s.setMediaPlaybackRequiresUserGesture(false);
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            cm.setAcceptThirdPartyCookies(web, true);
            web.setWebViewClient(new WebViewClient() {
                @Override public boolean shouldOverrideUrlLoading(WebView v, android.webkit.WebResourceRequest r) {
                    return false;   // كل حاجة جوّه التطبيق
                }
                @Override public void onPageFinished(WebView v, String url) {
                    try { if (bar != null && !bar.hasFocus()) bar.setText(url); } catch (Throwable ignored) { }
                }
            });
            web.setWebChromeClient(new WebChromeClient());
        } catch (Throwable ignored) { }

        String url = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_URL);
        String t = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_TITLE);
        if (t != null && title != null) title.setText(t);
        if (url != null && !url.isEmpty()) {
            try { web.loadUrl(url); bar.setText(url); } catch (Throwable ignored) { }
        }

        findViewById(R.id.mm_wl_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_wl_go).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(); }
        });
        findViewById(R.id.mm_wl_reload).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { web.reload(); } catch (Throwable ignored) { }
            }
        });
        findViewById(R.id.mm_wl_external).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(bar.getText().toString())));
                } catch (Throwable ignored) { }
            }
        });
    }

    private void go() {
        try {
            String u = bar.getText().toString().trim();
            if (u.isEmpty()) return;
            if (!u.startsWith("http")) u = "https://" + u;
            web.loadUrl(u);
        } catch (Throwable ignored) { }
    }

    @Override public void onBackPressed() {
        try {
            if (web != null && web.canGoBack()) { web.goBack(); return; }
        } catch (Throwable ignored) { }
        super.onBackPressed();
    }

    @Override protected void onDestroy() {
        try { CookieManager.getInstance().flush(); } catch (Throwable ignored) { }
        try { if (web != null) web.destroy(); } catch (Throwable ignored) { }
        super.onDestroy();
    }
}
