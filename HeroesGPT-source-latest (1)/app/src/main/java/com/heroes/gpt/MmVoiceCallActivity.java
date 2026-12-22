package com.heroes.gpt;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** اتصال صوتي: تتكلم والتطبيق يفهم ويرد صوتيًا — كرة 3D متفاعلة. */
public class MmVoiceCallActivity extends Activity implements SttEngine.Listener {

    private MmVoiceOrb orb;
    private TextView transcript, hint, micBtn;
    private SttEngine stt;
    private TextToSpeech tts;
    private boolean speaking = false;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        try {
            setContentView(R.layout.activity_mm_voicecall);
        } catch (Throwable t) {
            // احتياطي: لو التخطيط فشل لأي سبب، ابنِ الشاشة برمجيًا بدل ما التطبيق ينهار
            android.widget.LinearLayout root = new android.widget.LinearLayout(this);
            root.setOrientation(android.widget.LinearLayout.VERTICAL);
            root.setBackgroundColor(0xFF0E1019);
            orb = new MmVoiceOrb(this);
            root.addView(orb, new android.widget.LinearLayout.LayoutParams(-1, 0, 1f));
            hint = new android.widget.TextView(this);
            hint.setText("جاهز"); hint.setTextColor(0xFF93A2C4);
            root.addView(hint);
            transcript = new android.widget.TextView(this);
            transcript.setTextColor(0xFFFFFFFF);
            root.addView(transcript);
            micBtn = new android.widget.TextView(this);
            micBtn.setText("🎙 ابدأ الكلام"); micBtn.setTextColor(0xFF3FA9F5);
            root.addView(micBtn);
            setContentView(root);
            micBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { toggle(); }
            });
            stt = new SttEngine(this, this);
            return;
        }

        orb = (MmVoiceOrb) findViewById(R.id.mm_vc_orb);
        transcript = (TextView) findViewById(R.id.mm_vc_text);
        hint = (TextView) findViewById(R.id.mm_vc_hint);
        micBtn = (TextView) findViewById(R.id.mm_vc_mic);

        findViewById(R.id.mm_vc_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_vc_send).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("voice", transcript.getText()));
                    Toast.makeText(MmVoiceCallActivity.this, "تم نسخ النص — الصقه في الدردشة", Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { }
            }
        });
        micBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle(); }
        });

        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override public void onInit(int status) {
                try {
                    if (status == TextToSpeech.SUCCESS) {
                        tts.setLanguage(Locale.getDefault());
                        tts.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
                            @Override public void onStart(String id) { ui(MmVoiceOrb.SPEAKING, "بيتكلم…"); }
                            @Override public void onDone(String id) { ui(MmVoiceOrb.IDLE, "جاهز"); }
                            @Override public void onError(String id) { ui(MmVoiceOrb.IDLE, "جاهز"); }
                        });
                    }
                } catch (Throwable ignored) { }
            }
        });
        stt = new SttEngine(this, this);
    }

    private void ui(final int state, final String h) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                try { orb.setState(state); hint.setText(h); } catch (Throwable ignored) { }
            }
        });
    }

    private void toggle() {
        if (stt.isRunning()) {
            stt.stop();
            micBtn.setText("🎙 ابدأ الكلام");
            ui(MmVoiceOrb.IDLE, "جاهز");
            return;
        }
        try {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 77);
                return;
            }
        } catch (Throwable ignored) { }
        transcript.setText("");
        micBtn.setText("⏹ إيقاف");
        ui(MmVoiceOrb.LISTENING, "بيسمعك…");
        stt.start();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == 77 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) toggle();
        else if (code == 77) Toast.makeText(this, "لازم صلاحية المايك", Toast.LENGTH_LONG).show();
    }

    @Override public void onText(String text, boolean fin) {
        final String t = text == null ? "" : text;
        runOnUiThread(new Runnable() {
            @Override public void run() {
                transcript.setText(t);
                orb.setLevel(Math.min(1f, t.length() % 10 / 10f));
            }
        });
        if (fin && !t.trim().isEmpty()) {
            // رد صوتي محلي: يعيد ما فهمه (بدون سيرفر) للتأكيد
            speak(t);
        }
    }

    private void speak(String text) {
        try {
            if (tts != null && !speaking) {
                speaking = true;
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "heroes-" + System.currentTimeMillis());
                ui(MmVoiceOrb.SPEAKING, "بيرد…");
            }
        } catch (Throwable ignored) { }
    }

    @Override public void onEnd() {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                try { micBtn.setText("🎙 ابدأ الكلام"); orb.setState(MmVoiceOrb.IDLE); hint.setText("جاهز"); } catch (Throwable ignored) { }
            }
        });
        speaking = false;
    }

    @Override public void onError(String msg) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                try { hint.setText(msg); orb.setState(MmVoiceOrb.IDLE); } catch (Throwable ignored) { }
            }
        });
    }

    @Override protected void onDestroy() {
        try { if (stt != null) stt.stop(); } catch (Throwable ignored) { }
        try { if (tts != null) { tts.stop(); tts.shutdown(); } } catch (Throwable ignored) { }
        super.onDestroy();
    }
}
