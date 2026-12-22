package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;

import org.junit.Test;

public class ChatUsageTest {

    @Test public void tokensFromChars() {
        assertEquals(100, ChatUsage.tokens(400));
        assertEquals(0, ChatUsage.tokens(-5));
    }

    @Test public void pricesExist() {
        assertTrue(ChatUsage.inputPrice("GPT-4").compareTo(BigDecimal.ZERO) > 0);
        assertTrue(ChatUsage.outputPrice("Llama").compareTo(BigDecimal.ZERO) > 0);
        assertNotNull(ChatUsage.inputPrice("?"));
    }

    @Test public void costIsExactAndSmall() {
        BigDecimal c = ChatUsage.cost("Llama", 0, 0);
        assertEquals("0.0000", c.toPlainString());
    }

    @Test public void analyzeIsSafe() {
        ChatUsage.Row r = ChatUsage.analyze(null, null, "GPT-4");
        assertEquals(0, r.chars);
        assertNotNull(r.cost);
    }

    @Test public void totalIsSafe() {
        ChatUsage.Row t = ChatUsage.total(null, "Claude");
        assertEquals(0, t.chars);
        assertNotNull(ChatUsage.report(null, "Gemini"));
    }
}
