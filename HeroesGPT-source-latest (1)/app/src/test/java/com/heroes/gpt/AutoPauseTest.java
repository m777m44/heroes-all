package com.heroes.gpt;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class AutoPauseTest {

    @Test public void startsUnpaused() {
        assertFalse(AutoPause.paused());
    }

    @Test public void statusIsNeverNull() {
        assertNotNull(AutoPause.status());
    }

    @Test public void nullContextIsSafe() {
        AutoPause.evaluate(null);   // لا يجب أن يرمي
        assertNotNull(AutoPause.reason());
    }
}
