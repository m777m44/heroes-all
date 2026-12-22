package com.heroes.gpt;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;

/** واجهة الصوت ḤalāGPT — صفحة أوفلاين تعمل داخل التطبيق بدون إنترنت. */
public class MmVoiceWebActivity extends Activity {

    private android.webkit.PermissionRequest pending;

    private boolean hasMic() {
        try {
            return checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private void askMic() {
        try {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 501);
        } catch (Throwable ignored) { }
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code != 501) return;
        boolean ok = r.length > 0 && r[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        try {
            if (pending != null) {
                if (ok) pending.grant(pending.getResources());
                else pending.deny();
                pending = null;
            }
        } catch (Throwable ignored) { }
        if (!ok) {
            try {
                android.widget.Toast.makeText(this, "لازم تسمح بالمايك عشان ḤalāGPT يشتغل",
                        android.widget.Toast.LENGTH_LONG).show();
            } catch (Throwable ignored) { }
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_voiceweb);
        findViewById(R.id.mm_vw_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        try { if (!hasMic()) askMic(); } catch (Throwable ignored) { }
        try {
            WebView wv = (WebView) findViewById(R.id.mm_vw_web);
            WebSettings s = wv.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setAllowFileAccess(true);
            s.setMediaPlaybackRequiresUserGesture(false);
            s.setAllowFileAccessFromFileURLs(true);
            s.setAllowUniversalAccessFromFileURLs(true);
            wv.setWebChromeClient(new android.webkit.WebChromeClient() {
                @Override public void onPermissionRequest(final android.webkit.PermissionRequest request) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            try {
                                boolean wantsAudio = false;
                                for (String r : request.getResources()) {
                                    if (android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) wantsAudio = true;
                                }
                                if (wantsAudio && !hasMic()) {
                                    pending = request;      // نحتفظ بالطلب لحد ما المستخدم يسمح
                                    askMic();
                                    return;
                                }
                                request.grant(request.getResources());
                            } catch (Throwable ignored) { }
                        }
                    });
                }
            });
            wv.setWebViewClient(new WebViewClient());
            wv.loadUrl("file:///android_asset/voice_halagpt.html");
        } catch (Throwable t) {
            TextView tv = (TextView) findViewById(R.id.mm_vw_back);
            if (tv != null) tv.setText("تعذّر تحميل الواجهة");
        }
    }
}
