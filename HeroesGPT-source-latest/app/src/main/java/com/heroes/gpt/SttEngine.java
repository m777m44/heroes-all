package com.heroes.gpt;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.Locale;

/**
 * تحويل الكلام إلى نص باستخدام خدمة التعرف على الكلام في الجهاز.
 * منقول من Titan (SttEngine) ومترجم للعربية.
 */
final class SttEngine {

    interface Listener {
        void onText(String text, boolean fin);
        void onEnd();
        void onError(String msg);
    }

    private final Context ctx;
    private final Listener L;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private boolean running;
    private final StringBuilder committed = new StringBuilder();

    SttEngine(Context ctx, Listener l) {
        this.ctx = ctx.getApplicationContext();
        this.L = l;
    }

    void start() {
        main.post(new Runnable() {
            @Override public void run() {
                if (running) return;
                if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
                    L.onError("مفيش خدمة تعرّف على الكلام على الجهاز");
                    L.onEnd();
                    return;
                }
                running = true;
                committed.setLength(0);
                recognizer = SpeechRecognizer.createSpeechRecognizer(ctx);
                recognizer.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle p) { }
                    @Override public void onBeginningOfSpeech() { }
                    @Override public void onRmsChanged(float rms) { }
                    @Override public void onBufferReceived(byte[] b) { }
                    @Override public void onEndOfSpeech() { }
                    @Override public void onPartialResults(Bundle b) {
                        String t = best(b);
                        if (!t.isEmpty()) L.onText(join(committed.toString(), t), false);
                    }
                    @Override public void onResults(Bundle b) {
                        String t = best(b);
                        if (!t.isEmpty()) {
                            if (committed.length() > 0) committed.append(' ');
                            committed.append(t);
                            L.onText(committed.toString(), true);
                        }
                        if (running) restart();
                    }
                    @Override public void onError(int code) {
                        if (!running) return;
                        if (code == SpeechRecognizer.ERROR_NO_MATCH
                                || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            restart();
                        } else {
                            L.onError(errorText(code));
                            stopInternal();
                            L.onEnd();
                        }
                    }
                    @Override public void onEvent(int type, Bundle p) { }
                });
                listen();
            }
        });
    }

    void stop() {
        main.post(new Runnable() {
            @Override public void run() {
                if (!running) return;
                running = false;
                if (recognizer != null) {
                    try { recognizer.stopListening(); } catch (Throwable ignored) { }
                    try { recognizer.cancel(); } catch (Throwable ignored) { }
                    try { recognizer.destroy(); } catch (Throwable ignored) { }
                    recognizer = null;
                }
                L.onText(committed.toString(), true);
                L.onEnd();
            }
        });
    }

    boolean isRunning() { return running; }

    private void listen() {
        if (!running || recognizer == null) return;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag());
        try {
            recognizer.startListening(i);
        } catch (Throwable t) {
            L.onError("تعذّر بدء التعرّف: " + t.getMessage());
            stopInternal();
            L.onEnd();
        }
    }

    private void restart() {
        main.postDelayed(new Runnable() {
            @Override public void run() { if (running) listen(); }
        }, 120);
    }

    private void stopInternal() {
        running = false;
        if (recognizer != null) {
            try { recognizer.cancel(); } catch (Throwable ignored) { }
            try { recognizer.destroy(); } catch (Throwable ignored) { }
            recognizer = null;
        }
    }

    private static String best(Bundle b) {
        ArrayList<String> r = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return r == null || r.isEmpty() || r.get(0) == null ? "" : r.get(0).trim();
    }

    private static String join(String a, String b) { return a.isEmpty() ? b : a + " " + b; }

    private static String errorText(int code) {
        switch (code) {
            case SpeechRecognizer.ERROR_AUDIO: return "خطأ في تسجيل الصوت";
            case SpeechRecognizer.ERROR_CLIENT: return "خطأ في عميل التعرّف";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "صلاحية المايك مرفوضة";
            case SpeechRecognizer.ERROR_NETWORK: return "خطأ شبكة في التعرّف";
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "انتهت مهلة الشبكة";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "خدمة التعرّف مشغولة";
            case SpeechRecognizer.ERROR_SERVER: return "خطأ من سيرفر التعرّف";
            default: return "خطأ في التعرّف على الكلام";
        }
    }
}
