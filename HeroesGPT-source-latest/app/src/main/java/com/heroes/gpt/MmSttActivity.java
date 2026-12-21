package com.heroes.gpt;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

/** «اسمع وحوّل لنص» — تسجيل صوتي مباشر مع نص حيّ، منقول من Titan. */
public class MmSttActivity extends Activity implements SttEngine.Listener {

    private TextView out, mic;
    private SttEngine stt;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_stt);
        out = (TextView) findViewById(R.id.mm_stt_out);
        mic = (TextView) findViewById(R.id.mm_stt_mic);
        findViewById(R.id.mm_stt_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_stt_copy).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("stt", out.getText()));
                    Toast.makeText(MmSttActivity.this, "تم النسخ", Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { }
            }
        });
        mic.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (stt != null && stt.isRunning()) { stt.stop(); mic.setText("🎤 ابدأ"); }
                else { ensurePerm(); }
            }
        });
        stt = new SttEngine(this, this);
    }

    private void ensurePerm() {
        try {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 91);
                return;
            }
        } catch (Throwable ignored) { }
        out.setText("");
        mic.setText("⏹ إيقاف");
        stt.start();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == 91) {
            if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) ensurePerm();
            else out.setText("لازم تسمح بالمايك عشان التسجيل يشتغل.");
        }
    }

    @Override protected void onDestroy() {
        try { if (stt != null) stt.stop(); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    @Override public void onText(String text, boolean fin) {
        out.setText(text == null ? "" : text);
    }

    @Override public void onEnd() {
        try { mic.setText("🎤 ابدأ"); } catch (Throwable ignored) { }
    }

    @Override public void onError(String msg) {
        try { out.append("\n⚠️ " + msg); } catch (Throwable ignored) { }
    }
}
