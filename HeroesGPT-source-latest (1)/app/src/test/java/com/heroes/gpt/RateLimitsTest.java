package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RateLimitsTest {

    @Test public void firstCallIsAllowed() {
        RateLimits.reset();
        assertEquals(0, RateLimits.waitSeconds(null));
    }

    @Test public void hitCounts() {
        RateLimits.reset();
        RateLimits.hit();
        assertEquals(1, RateLimits.countLastMinute());
        assertEquals(1, RateLimits.countLastHour());
    }

    @Test public void cooldownBlocksImmediately() {
        RateLimits.reset();
        RateLimits.hit();
        assertTrue(RateLimits.waitSeconds(null) >= 1);
    }

    @Test public void resetClears() {
        RateLimits.reset();
        assertEquals(0, RateLimits.countLastHour());
    }

    @Test public void statusIsNotNull() {
        assertNotNull(RateLimits.status(null));
    }
}
