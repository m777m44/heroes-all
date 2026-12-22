package com.heroes.gpt;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.widget.Toast;

import java.util.ArrayList;

/** v79.8: كلمة تنبيه صوتية («يا هيروس») تفتح الفقاعة العائمة. اختيارية — تستهلك البطارية. */
public class WakeWordService extends Service {

    private static final String CHAN = "heroes_wake";
    private static final int NOTIF = 9911;
    private static final String[] PHRASES = {"يا هيروس", "هيروس", "heroes", "hey heroes"};

    private SpeechRecognizer recognizer;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean running = false;

    public static void start(Context c) {
        try {
            Intent i = new Intent(c, WakeWordService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Throwable ignored) { }
    }

    public static void stop(Context c) {
        try { c.stopService(new Intent(c, WakeWordService.class)); } catch (Throwable ignored) { }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIF, notification());
        if (!running) { running = true; listen(); }
        return START_STICKY;
    }

    private Notification notification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = new NotificationChannel(CHAN,
                    AppLocale.t(this, "Wake word", "كلمة التنبيه"), NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHAN) : new Notification.Builder(this);
        return b.setContentTitle(AppLocale.t(this, "HEROES is listening", "HEROES يسمع"))
                .setContentText(AppLocale.t(this, "Say «يا هيروس» to open the bubble",
                        "قل «يا هيروس» لفتح الفقاعة"))
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .build();
    }

    private void listen() {
        try {
            if (recognizer == null) recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle p) { }
                @Override public void onBeginningOfSpeech() { }
                @Override public void onRmsChanged(float v) { }
                @Override public void onBufferReceived(byte[] b) { }
                @Override public void onEndOfSpeech() { }
                @Override public void onError(int e) { restart(); }
                @Override public void onResults(Bundle b) {
                    ArrayList<String> r = b == null ? null
                            : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (r != null) {
                        for (String s : r) {
                            String low = s == null ? "" : s.toLowerCase();
                            for (String p : PHRASES) {
                                if (low.contains(p.toLowerCase())) { fire(); return; }
                            }
                        }
                    }
                    restart();
                }
                @Override public void onPartialResults(Bundle b) { }
                @Override public void onEvent(int t, Bundle b) { }
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            recognizer.startListening(i);
        } catch (Throwable t) {
            main.postDelayed(this::restart, 4000);
        }
    }

    private void restart() {
        main.postDelayed(() -> { if (running) listen(); }, 700);
    }

    private void fire() {
        try {
            startService(new Intent(this, FloatingBubbleService.class));
            Toast.makeText(this, AppLocale.t(this, "Wake word detected", "تم التعرف على كلمة التنبيه"),
                    Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
        restart();
    }

    @Override public void onDestroy() {
        running = false;
        try { if (recognizer != null) recognizer.destroy(); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
