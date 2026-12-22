package com.heroes.gpt;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v84.4: إملاء صوتي متعدد اللغات — غلاف آمن حول SpeechRecognizer.
 * يختار اللغة، يجمع النتائج الجزئية، ويعطي نصًا نهائيًا.
 */
final class Dictation {

    static final class Lang {
        final String tag;
        final String name;
        Lang(String tag, String name) { this.tag = tag; this.name = name; }
        @Override public String toString() { return name; }
    }

    /** اللغات المدعومة (الأكثر استخدامًا + الهندية). */
    static List<Lang> languages() {
        List<Lang> l = new ArrayList<>();
        l.add(new Lang("ar-SA", "العربية"));
        l.add(new Lang("en-IN", "English (India)"));
        l.add(new Lang("en-US", "English (US)"));
        l.add(new Lang("hi-IN", "हिन्दी"));
        l.add(new Lang("ur-PK", "اردو"));
        l.add(new Lang("fr-FR", "Français"));
        l.add(new Lang("es-ES", "Español"));
        return l;
    }

    static String lang(Context c) {
        return Prefs.str(c, "dictation_lang", "ar-SA");
    }

    static void setLang(Context c, String tag) {
        Prefs.set(c, "dictation_lang", tag == null ? "ar-SA" : tag);
    }

    static boolean available(Context c) {
        try { return SpeechRecognizer.isRecognitionAvailable(c); }
        catch (Throwable t) { return false; }
    }

    /** واجهة النتائج. */
    interface Callback {
        void onPartial(String text);
        void onFinal(String text);
        void onError(String message);
    }

    /** يبدأ جلسة إملاء. */
    static SpeechRecognizer start(Context c, String langTag, Callback cb) {
        try {
            if (!available(c)) {
                if (cb != null) cb.onError("الإملاء غير متاح على هذا الجهاز");
                return null;
            }
            final SpeechRecognizer r = SpeechRecognizer.createSpeechRecognizer(c);
            r.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle p) { }
                @Override public void onBeginningOfSpeech() { }
                @Override public void onRmsChanged(float v) { }
                @Override public void onBufferReceived(byte[] b) { }
                @Override public void onEndOfSpeech() { }
                @Override public void onEvent(int t, Bundle b) { }

                @Override public void onError(int code) {
                    if (cb != null) cb.onError(message(code));
                    try { r.destroy(); } catch (Throwable ignored) { }
                }

                @Override public void onPartialResults(Bundle b) {
                    String t = first(b);
                    if (t != null && cb != null) cb.onPartial(t);
                }

                @Override public void onResults(Bundle b) {
                    String t = first(b);
                    if (cb != null) {
                        if (t == null) cb.onError("لم يُسمع شيء");
                        else cb.onFinal(t);
                    }
                    try { r.destroy(); } catch (Throwable ignored) { }
                }

                private String first(Bundle b) {
                    try {
                        ArrayList<String> res = b == null ? null
                                : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                        return res == null || res.isEmpty() ? null : res.get(0);
                    } catch (Throwable t) { return null; }
                }
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag == null ? lang(c) : langTag);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            r.startListening(i);
            Events.state("dictation start " + langTag);
            return r;
        } catch (Throwable t) {
            if (cb != null) cb.onError(String.valueOf(t.getMessage()));
            return null;
        }
    }

    static void stop(SpeechRecognizer r) {
        try { if (r != null) { r.stopListening(); r.destroy(); } } catch (Throwable ignored) { }
    }

    /** رسالة خطأ مفهومة بالعربية. */
    static String message(int code) {
        switch (code) {
            case SpeechRecognizer.ERROR_AUDIO: return "خطأ في الصوت";
            case SpeechRecognizer.ERROR_CLIENT: return "خطأ عميل";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "لا يوجد إذن الميكروفون";
            case SpeechRecognizer.ERROR_NETWORK: return "خطأ شبكة";
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "انتهت مهلة الشبكة";
            case SpeechRecognizer.ERROR_NO_MATCH: return "لم أفهم — أعد المحاولة";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "المحرك مشغول";
            case SpeechRecognizer.ERROR_SERVER: return "خطأ خادم";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: return "لم يُسمع كلام";
            default: return "خطأ غير معروف (" + code + ")";
        }
    }

    /** اسم اللغة من وسم. */
    static String langName(String tag) {
        for (Lang l : languages()) if (l.tag.equals(tag)) return l.name;
        try { return Locale.forLanguageTag(tag == null ? "ar" : tag).getDisplayName(); }
        catch (Throwable t) { return "غير معروفة"; }
    }
}
