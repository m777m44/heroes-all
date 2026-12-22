package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UsageTest {

    @Test public void emptyByDefault() {
        Usage.reset(null);
        assertEquals(0, Usage.today(null, "openai").calls);
        assertTrue(Usage.todayAll(null).isEmpty());
    }

    @Test public void reportIsSafe() {
        assertNotNull(Usage.report(null));
    }

    @Test public void defaultLimitIsPositive() {
        assertEquals(200, Usage.DEFAULT_DAILY_LIMIT);
    }

    @Test public void zeroLimitMeansUnlimited() {
        assertFalse(Usage.overLimit(null, "x"));
        assertEquals(0, Usage.percent(null, "x"));
    }

    @Test public void statSuccessesNeverNegative() {
        Usage.Stat s = new Usage.Stat();
        s.calls = 2; s.failures = 5;
        assertEquals(0, s.successes());
    }
}
