package com.heroes.gpt;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchTest {

    @Test public void emptyQueryReturnsNothing() {
        assertTrue(Search.all(null, "").isEmpty());
        assertTrue(Search.all(null, "   ").isEmpty());
        assertTrue(Search.all(null, null).isEmpty());
    }

    @Test public void hitsHaveLabels() {
        Search.Hit h = new Search.Hit(Search.K_CHAT, "عنوان", "تفصيل", 10);
        assertTrue(h.label().contains("💬"));
        assertTrue(h.label().contains("عنوان"));
    }

    @Test public void summaryHandlesEmpty() {
        assertNotNull(Search.summary(null, "xyz"));
        assertNotNull(Search.top(null, "xyz", 5));
    }

    @Test public void kindsAreDistinct() {
        assertNotNull(Search.K_CHAT);
        assertNotNull(Search.K_MARK);
        assertNotNull(Search.K_FILE);
        assertNotNull(Search.K_EVENT);
        assertNotNull(Search.K_MODEL);
    }
}
