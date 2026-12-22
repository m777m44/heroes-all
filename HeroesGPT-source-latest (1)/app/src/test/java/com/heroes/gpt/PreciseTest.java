package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;

import org.junit.Test;

public class PreciseTest {

    @Test public void decimalAdditionIsExact() {
        // 0.1 + 0.2 = 0.3 بالضبط (بخلاف double)
        BigDecimal r = Precise.add(Precise.of("0.1"), Precise.of("0.2"));
        assertTrue(Precise.eq(r, Precise.of("0.3")));
        assertEquals("0.3", Precise.str(r));
    }

    @Test public void comparisonIsCorrect() {
        assertTrue(Precise.eq(Precise.of(0.1 + 0.2), Precise.of("0.30000000000000004")));
        assertEquals(0, Precise.compare(Precise.of("1.10"), Precise.of("1.1")));
    }

    @Test public void divisionByZeroIsSafe() {
        assertEquals(BigDecimal.ZERO, Precise.div(Precise.of(5), BigDecimal.ZERO));
    }

    @Test public void moneyRoundsHalfUp() {
        assertEquals("2.35", Precise.str(Precise.money(Precise.of("2.345"))));
    }

    @Test public void percentIsExact() {
        assertEquals("25.00", Precise.percent(Precise.of(25), Precise.of(100)).toPlainString());
    }
}
