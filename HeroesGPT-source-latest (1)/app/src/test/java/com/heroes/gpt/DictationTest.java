package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.speech.SpeechRecognizer;

import org.junit.Test;

public class DictationTest {

    @Test public void languagesAreListed() {
        assertTrue(Dictation.languages().size() >= 5);
    }

    @Test public void defaultLangIsArabic() {
        assertEquals("ar-SA", Dictation.lang(null));
    }

    @Test public void errorMessagesAreArabic() {
        assertEquals("لم أفهم — أعد المحاولة", Dictation.message(SpeechRecognizer.ERROR_NO_MATCH));
        assertFalse(Dictation.message(SpeechRecognizer.ERROR_NETWORK).isEmpty());
    }

    @Test public void langNameResolves() {
        assertEquals("العربية", Dictation.langName("ar-SA"));
        assertNotNull(Dictation.langName("xx-YY"));
    }

    @Test public void startWithoutContextIsSafe() {
        // لا يجب أن يرمي
        Dictation.start(null, "ar-SA", null);
        Dictation.stop(null);
    }
}
