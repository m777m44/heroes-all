package com.heroes.gpt;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/** نطق النص (TTS) — عربي أولًا ثم إنجليزي، بدون أي مكتبات خارجية. */
final class MmVoice {

    interface Done { void onDone(boolean ok, String error); }

    private MmVoice() { }

    static void speak(Context ctx, final String text, final Done done) {
        if (text == null || text.trim().isEmpty()) {
            if (done != null) done.onDone(false, "مفيش نص");
            return;
        }
        final TextToSpeech[] holder = new TextToSpeech[1];
        holder[0] = new TextToSpeech(ctx.getApplicationContext(), new TextToSpeech.OnInitListener() {
            @Override public void onInit(int status) {
                TextToSpeech tts = holder[0];
                if (tts == null) return;
                if (status != TextToSpeech.SUCCESS) {
                    if (done != null) done.onDone(false, "محرك النطق غير متاح على الجهاز");
                    return;
                }
                try {
                    int ar = tts.setLanguage(new Locale("ar"));
                    if (ar == TextToSpeech.LANG_MISSING_DATA || ar == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts.setLanguage(Locale.ENGLISH);
                    }
                    tts.setSpeechRate(0.95f);
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String id) { }
                        @Override public void onDone(String id) { try { tts.stop(); tts.shutdown(); } catch (Throwable ignored) { } }
                        @Override public void onError(String id) { try { tts.shutdown(); } catch (Throwable ignored) { } }
                    });
                    Bundle p = new Bundle();
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, p, "mm-voice");
                    if (done != null) done.onDone(true, null);
                } catch (Throwable t) {
                    if (done != null) done.onDone(false, t.getClass().getSimpleName());
                }
            }
        });
    }
}
