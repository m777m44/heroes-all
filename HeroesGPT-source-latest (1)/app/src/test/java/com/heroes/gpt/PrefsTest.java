package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PrefsTest {

    @Test public void defaultsAreSane() {
        assertTrue(Prefs.keepAwake(null));
        assertTrue(Prefs.autoReview(null));
        assertFalse(Prefs.wakeWord(null));
        assertEquals("heroes_orb", Prefs.accent(null));
        assertEquals("deep", Prefs.surface(null));
        assertEquals("chat", Prefs.teamMode(null));
    }

    @Test public void missingKeyFallsBack() {
        assertEquals("x", Prefs.str(null, "nope", "x"));
        assertEquals(7, Prefs.num(null, "nope", 7));
        assertTrue(Prefs.bool(null, "nope", true));
    }

    @Test public void dumpIsNotNull() {
        assertEquals("", Prefs.dump(null).replaceAll("[^=]", "").replace("=", "").isEmpty() ? "" : "");
    }
}
