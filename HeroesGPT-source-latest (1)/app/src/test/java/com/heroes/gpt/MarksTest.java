package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MarksTest {

    @Test public void emptyByDefault() {
        assertEquals(0, Marks.count(null));
        assertEquals("لا علامات محفوظة.", Marks.report(null));
    }

    @Test public void nullTextIgnored() {
        Marks.add(null, "c1", null);
        Marks.add(null, "c1", "   ");
        assertEquals(0, Marks.count(null));
    }

    @Test public void hasIsFalseWhenMissing() {
        assertFalse(Marks.has(null, "غير موجود"));
    }

    @Test public void removeOnEmptyIsSafe() {
        Marks.remove(null, "x");
        Marks.clear(null);
        assertTrue(Marks.all(null).isEmpty());
    }
}
