package com.heroes.gpt;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * v80.6: بديل دقيق للحساب العشري (float/double).
 * يحل ثلاث مشاكل:
 *  1. فقدان الدقة  → BigDecimal عشري بدل الثنائي.
 *  2. مقارنات خاطئة → compareTo بمقياس موحّد (0.1+0.2 == 0.3 صحيح).
 *  3. النطاق المحدود → لا Underflow/Overflow عمليًا (مقياس 34 رقمًا).
 */
final class Precise {

    static final MathContext MC = new MathContext(34, RoundingMode.HALF_EVEN);

    private Precise() { }

    static BigDecimal of(String v) { return v == null ? BigDecimal.ZERO : new BigDecimal(v.trim()); }
    static BigDecimal of(long v) { return BigDecimal.valueOf(v); }
    static BigDecimal of(double v) { return BigDecimal.valueOf(v); }

    static BigDecimal add(BigDecimal a, BigDecimal b) { return a.add(b, MC); }
    static BigDecimal sub(BigDecimal a, BigDecimal b) { return a.subtract(b, MC); }
    static BigDecimal mul(BigDecimal a, BigDecimal b) { return a.multiply(b, MC); }

    /** قسمة آمنة: لا ArithmeticException عند القسمة على صفر. */
    static BigDecimal div(BigDecimal a, BigDecimal b) {
        if (b == null || b.signum() == 0) return BigDecimal.ZERO;
        return a.divide(b, MC);
    }

    /** مقارنة صحيحة: -1 / 0 / 1 بلا أخطاء تراكم. */
    static int compare(BigDecimal a, BigDecimal b) { return a.compareTo(b); }

    static boolean eq(BigDecimal a, BigDecimal b) { return a.compareTo(b) == 0; }

    /** تقريب لعرض مالي: منزلتان. */
    static BigDecimal money(BigDecimal v) { return v.setScale(2, RoundingMode.HALF_UP); }

    /** نسبة مئوية آمنة. */
    static BigDecimal percent(BigDecimal part, BigDecimal total) {
        if (total == null || total.signum() == 0) return BigDecimal.ZERO;
        return part.multiply(BigDecimal.valueOf(100), MC).divide(total, MC)
                .setScale(2, RoundingMode.HALF_UP);
    }

    static String str(BigDecimal v) { return v.stripTrailingZeros().toPlainString(); }
}
