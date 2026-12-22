package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MathRenderTest {

    @Test public void greekAndOps() {
        String u = MathRender.toUnicode("\\alpha + \\beta \\times 2");
        assertTrue(u.contains("α"));
        assertTrue(u.contains("β"));
        assertTrue(u.contains("×"));
    }

    @Test public void fractions() {
        String u = MathRender.toUnicode("\\frac{1}{2}");
        assertEquals("(1)/(2)", u);
    }

    @Test public void sqrt() {
        assertTrue(MathRender.toUnicode("\\sqrt{16}").contains("√(16)"));
    }

    @Test public void superscript() {
        assertTrue(MathRender.toUnicode("x^{2}").contains("x²"));
    }

    @Test public void emptyIsSafe() {
        assertEquals("", MathRender.toUnicode(null));
        assertEquals("", MathRender.toUnicode("  "));
    }

    @Test public void explainComputes() {
        assertTrue(MathRender.explain("\\sqrt{16}").contains("= 4"));
    }
}
