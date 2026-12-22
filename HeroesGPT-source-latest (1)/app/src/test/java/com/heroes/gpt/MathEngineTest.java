package com.heroes.gpt;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MathEngineTest {

    @Test public void exactDecimals() {
        assertEquals("0.3", MathEngine.evaluate("0.1 + 0.2"));
    }

    @Test public void precedenceAndParens() {
        assertEquals("14", MathEngine.evaluate("2 + 3 * 4"));
        assertEquals("20", MathEngine.evaluate("(2 + 3) * 4"));
    }

    @Test public void division() {
        assertEquals("2.5", MathEngine.evaluate("10 / 4"));
        assertEquals("0", MathEngine.evaluate("1 / 0"));
    }

    @Test public void functions() {
        assertEquals("4", MathEngine.evaluate("sqrt(16)"));
        assertEquals("5", MathEngine.evaluate("abs(-5)"));
    }

    @Test public void power() {
        assertEquals("8", MathEngine.evaluate("2 ^ 3"));
    }

    @Test public void percent() {
        assertEquals("1", MathEngine.evaluate("10 % 3"));
    }

    @Test public void rejectsBadInput() {
        assertEquals("تعبير غير صالح", MathEngine.evaluate("2 + "));
    }
}
