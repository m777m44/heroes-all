package com.heroes.gpt;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

/** سطح مكتب Debian بعميل RFB أصلي (بدون WebView). */
public class MmDesktopNativeActivity extends Activity implements RfbClient.Frame {

    private ImageView view;
    private TextView status;
    private RfbClient rfb;
    private int fbW = 1, fbH = 1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_desktop_native);
        view = (ImageView) findViewById(R.id.mm_dn_view);
        status = (TextView) findViewById(R.id.mm_dn_status);

        findViewById(R.id.mm_dn_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_dn_reconnect).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { connect(); }
        });

        final android.view.View rootView = findViewById(android.R.id.content);
        final android.view.View.OnTouchListener tl = new android.view.View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                try {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    int vw = view.getWidth(), vh = view.getHeight();
                    if (vw <= 0 || vh <= 0) { vw = v.getWidth(); vh = v.getHeight(); }
                    if (vw <= 0 || vh <= 0 || fbW <= 0 || fbH <= 0) return true;

                    float scale = Math.min((float) vw / fbW, (float) vh / fbH);
                    float offX = (vw - fbW * scale) / 2f;
                    float offY = (vh - fbH * scale) / 2f;
                    float lx = e.getX(), ly = e.getY();
                    if (v != view) {
                        int[] locV = new int[2], locR = new int[2];
                        view.getLocationOnScreen(locV);
                        v.getLocationOnScreen(locR);
                        lx -= (locV[0] - locR[0]);
                        ly -= (locV[1] - locR[1]);
                    }
                    int x = (int) ((lx - offX) / scale);
                    int y = (int) ((ly - offY) / scale);
                    x = Math.max(0, Math.min(fbW - 1, x));
                    y = Math.max(0, Math.min(fbH - 1, y));

                    if (rfb == null) { status.setText("RFB غير متصل"); return true; }

                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            rfb.pointer(x, y, true);
                            status.setText("لمس " + x + "," + y);
                            break;
                        case MotionEvent.ACTION_MOVE:
                            rfb.pointer(x, y, true);
                            break;
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            rfb.pointer(x, y, false);
                            status.setText("إفلات " + x + "," + y);
                            break;
                        default:
                            break;
                    }
                } catch (Throwable t) {
                    status.setText("خطأ لمس: " + t.getClass().getSimpleName());
                }
                return true;
            }
        };
        view.setOnTouchListener(tl);
        rootView.setOnTouchListener(tl);

        connect();
    }

    private void connect() {
        try {
            if (rfb != null) rfb.stop();
            status.setText("بنوصل على 127.0.0.1:5900…");
            rfb = new RfbClient("127.0.0.1", 5900, this);
            rfb.start();
        } catch (Throwable t) {
            status.setText("تعذّر الاتصال: " + t.getClass().getSimpleName());
        }
    }



    @Override public void onReady(final int w, final int h) {
        fbW = Math.max(1, w); fbH = Math.max(1, h);
        runOnUiThread(new Runnable() {
            @Override public void run() { status.setText("متصل · " + w + "×" + h); }
        });
    }

    @Override public void onFrame(final Bitmap bmp) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                try { view.setImageBitmap(bmp); } catch (Throwable ignored) { }
            }
        });
    }

    private boolean retried = false;

    @Override public void onError(final String msg) {
        if (!retried && msg != null && msg.contains("ECONNREFUSED")) {
            retried = true;
            status.setText("الخدمات مقفولة — بشغّل سطح المكتب…");
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        DesktopLauncher.start(MmDesktopNativeActivity.this);
                        Thread.sleep(4000);
                    } catch (Throwable ignored) { }
                    runOnUiThread(new Runnable() {
                        @Override public void run() { connect(); }
                    });
                }
            }).start();
            return;
        }
        runOnUiThread(new Runnable() {
            @Override public void run() { status.setText(msg); }
        });
    }

    @Override protected void onDestroy() {
        try { if (rfb != null) rfb.stop(); } catch (Throwable ignored) { }
        super.onDestroy();
    }
}
