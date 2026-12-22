package com.heroes.gpt;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * v82.1: محرك حسابي دقيق (بدل نسخة buddy التي تحتاج JLatexMath).
 * يدعم: + - * / ^ % · أقواس · دوال (sqrt sin cos tan log ln abs round floor ceil)
 * · ثوابت (pi e) · أرقام عشرية دقيقة عبر BigDecimal.
 */
final class MathEngine {

    private static final MathContext MC = new MathContext(34, RoundingMode.HALF_EVEN);

    private final String src;
    private int pos;

    private MathEngine(String src) { this.src = src; this.pos = 0; }

    /** يُرجع النتيجة نصًا، أو رسالة خطأ مفهومة. */
    static String evaluate(String expression) {
        try {
            if (expression == null || expression.trim().isEmpty()) return "تعبير فارغ";
            MathEngine m = new MathEngine(expression.replace("×", "*").replace("÷", "/")
                    .replace("−", "-").replace(" ", ""));
            BigDecimal v = m.expr();
            if (m.pos < m.src.length()) return "رمز غير متوقع: " + m.src.charAt(m.pos);
            return Precise.str(v.setScale(Math.min(12, Math.max(0, v.scale())), RoundingMode.HALF_UP));
        } catch (ArithmeticException e) {
            return "خطأ حسابي: " + e.getMessage();
        } catch (Exception e) {
            return "تعبير غير صالح";
        }
    }

    private BigDecimal expr() {
        BigDecimal v = term();
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '+') { pos++; v = Precise.add(v, term()); }
            else if (c == '-') { pos++; v = Precise.sub(v, term()); }
            else break;
        }
        return v;
    }

    private BigDecimal term() {
        BigDecimal v = power();
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '*') { pos++; v = Precise.mul(v, power()); }
            else if (c == '/') { pos++; v = Precise.div(v, power()); }
            else if (c == '%') {
                pos++;
                BigDecimal d = power();
                v = d.signum() == 0 ? BigDecimal.ZERO : v.remainder(d, MC);
            } else break;
        }
        return v;
    }

    private BigDecimal power() {
        BigDecimal base = unary();
        if (pos < src.length() && src.charAt(pos) == '^') {
            pos++;
            BigDecimal exp = power();
            return BigDecimal.valueOf(Math.pow(base.doubleValue(), exp.doubleValue()));
        }
        return base;
    }

    private BigDecimal unary() {
        if (pos < src.length() && src.charAt(pos) == '-') { pos++; return unary().negate(); }
        if (pos < src.length() && src.charAt(pos) == '+') { pos++; return unary(); }
        return atom();
    }

    private BigDecimal atom() {
        if (pos >= src.length()) throw new IllegalArgumentException("نهاية غير متوقعة");
        char c = src.charAt(pos);

        if (c == '(') {
            pos++;
            BigDecimal v = expr();
            if (pos < src.length() && src.charAt(pos) == ')') pos++;
            return v;
        }
        if (Character.isDigit(c) || c == '.') {
            int st = pos;
            while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) pos++;
            return new BigDecimal(src.substring(st, pos), MC);
        }
        if (Character.isLetter(c)) {
            int st = pos;
            while (pos < src.length() && Character.isLetter(src.charAt(pos))) pos++;
            String name = src.substring(st, pos).toLowerCase();

            if ("pi".equals(name)) return BigDecimal.valueOf(Math.PI);
            if ("e".equals(name)) return BigDecimal.valueOf(Math.E);

            BigDecimal arg;
            if (pos < src.length() && src.charAt(pos) == '(') {
                pos++;
                arg = expr();
                if (pos < src.length() && src.charAt(pos) == ')') pos++;
            } else {
                arg = unary();
            }
            double d = arg.doubleValue();
            switch (name) {
                case "sqrt": return BigDecimal.valueOf(Math.sqrt(d));
                case "abs": return arg.abs();
                case "sin": return BigDecimal.valueOf(Math.sin(d));
                case "cos": return BigDecimal.valueOf(Math.cos(d));
                case "tan": return BigDecimal.valueOf(Math.tan(d));
                case "log": return BigDecimal.valueOf(Math.log10(d));
                case "ln": return BigDecimal.valueOf(Math.log(d));
                case "round": return BigDecimal.valueOf(Math.round(d));
                case "floor": return BigDecimal.valueOf(Math.floor(d));
                case "ceil": return BigDecimal.valueOf(Math.ceil(d));
                default: throw new IllegalArgumentException("دالة غير معروفة: " + name);
            }
        }
        throw new IllegalArgumentException("رمز غير متوقع: " + c);
    }
}
