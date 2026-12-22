package com.heroes.gpt;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TriggersTest {

    @Test public void dayRangeWorks() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        assertTrue(Triggers.inHourRange(h, h + 1 > 23 ? 0 : h + 1));
        assertTrue(Triggers.inHourRange(0, 0));
    }

    @Test public void overnightRangeDoesNotThrow() {
        Triggers.inHourRange(22, 6);
        Triggers.inHourRange(6, 22);
        assertTrue(true);
    }

    @Test public void nullListIsSafe() {
        assertTrue(Triggers.fired(null, null).isEmpty());
    }
}
