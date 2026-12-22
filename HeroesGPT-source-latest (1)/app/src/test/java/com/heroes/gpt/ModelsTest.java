package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ModelsTest {

    @Test public void detectsFamilies() {
        assertEquals("GPT-4", Models.describe("openai", "gpt-4o-mini").family);
        assertEquals("Claude", Models.describe("anthropic", "claude-3-5-sonnet").family);
        assertEquals("Gemini", Models.describe("google", "gemini-1.5-pro").family);
        assertEquals("Llama", Models.describe("meta", "llama-3.1-70b").family);
    }

    @Test public void detectsVisionAndSpeed() {
        assertTrue(Models.describe("openai", "gpt-4o").vision);
        assertTrue(Models.describe("openai", "gpt-4o-mini").fast);
        assertFalse(Models.describe("x", "unknown-model").fast);
    }

    @Test public void labelHasIcons() {
        String l = Models.describe("openai", "gpt-4o").label();
        assertTrue(l.contains("👁"));
        assertTrue(l.contains("128K"));
    }

    @Test public void emptyContextIsSafe() {
        assertTrue(Models.count(null) >= 0);
        assertNotNull(Models.report(null));
        Models.bestFor(null, "كود");   // لا يجب أن يرمي
    }

    @Test public void unknownModelGetsDefaults() {
        Models.Model m = Models.describe(null, null);
        assertEquals("Other", m.family);
        assertEquals(8, m.ctxK);
    }
}
