package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HelpersTest {

    @Test public void cutAddsEllipsis() {
        assertEquals("abc…", Helpers.cut("abcdef", 3));
        assertEquals("abc", Helpers.cut("abc", 5));
        assertEquals("", Helpers.cut(null, 5));
    }

    @Test public void oneLineCollapses() {
        assertEquals("a b c", Helpers.oneLine("a\nb\r\n  c "));
    }

    @Test public void sizesAreReadable() {
        assertEquals("87 B", Helpers.size(87));
        assertEquals("1 KB", Helpers.size(1024));
        assertEquals("1.0 MB", Helpers.size(1024 * 1024));
    }

    @Test public void durationsAreReadable() {
        assertEquals("3ث", Helpers.duration(3000));
        assertEquals("1د 5ث", Helpers.duration(65000));
        assertEquals("1س 0د", Helpers.duration(3600000));
    }

    @Test public void numbersFallBack() {
        assertEquals(9, Helpers.toInt("x", 9));
        assertEquals(9L, Helpers.toLong(null, 9L));
    }

    @Test public void clampWorks() {
        assertEquals(5, Helpers.clamp(9, 1, 5));
        assertEquals(1, Helpers.clamp(-2, 1, 5));
    }

    @Test public void percentSafe() {
        assertEquals("0%", Helpers.percent(5, 0));
        assertEquals("50%", Helpers.percent(5, 10));
    }

    @Test public void agoIsNeverNull() {
        assertTrue(Helpers.ago(System.currentTimeMillis()).equals("الآن"));
    }
}
