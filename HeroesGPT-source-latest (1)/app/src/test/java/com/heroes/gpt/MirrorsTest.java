package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MirrorsTest {

    @Test public void emptyByDefault() {
        assertEquals(0, Mirrors.count(null));
        assertTrue(Mirrors.all(null).isEmpty());
    }

    @Test public void kindsHaveLabels() {
        assertEquals("HuggingFace", Mirrors.kindLabel(Mirrors.HF));
        assertEquals("GitHub", Mirrors.kindLabel(Mirrors.GITHUB));
        assertEquals("محلي", Mirrors.kindLabel(Mirrors.LOCAL));
        assertEquals("محلي", Mirrors.kindLabel("?"));
    }

    @Test public void mutationsAreSafe() {
        Mirrors.add(null, Mirrors.HF, "repo/x");
        Mirrors.remove(null, "id");
        Mirrors.setEnabled(null, "id", false);
        Mirrors.markSynced(null, "id");
        assertNotNull(Mirrors.report(null));
    }

    @Test public void enabledListIsSafe() {
        assertNotNull(Mirrors.enabled(null));
    }
}
