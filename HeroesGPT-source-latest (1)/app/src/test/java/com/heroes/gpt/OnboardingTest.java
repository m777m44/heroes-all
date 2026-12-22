package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OnboardingTest {

    @Test public void notDoneByDefault() {
        assertFalse(Onboarding.done(null));
    }

    @Test public void stepsHaveText() {
        for (String s : new String[]{Onboarding.S_WELCOME, Onboarding.S_PROVIDER,
                Onboarding.S_OVERLAY, Onboarding.S_ACCESS, Onboarding.S_DONE}) {
            assertFalse(Onboarding.text(s).isEmpty());
        }
    }

    @Test public void progressIsBounded() {
        int p = Onboarding.progress(null);
        assertTrue(p >= 0 && p <= 100);
    }

    @Test public void pendingIsSafe() {
        assertNotNull(Onboarding.pending(null));
        assertNotNull(Onboarding.summary(null));
    }

    @Test public void resetAndFinishDoNotThrow() {
        Onboarding.finish(null);
        Onboarding.reset(null);
        assertEquals(false, Onboarding.done(null));
    }
}
