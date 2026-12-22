package com.heroes.gpt;

/**
 * v86.1: عرض المعادلات نصيًا — يحوّل TeX مبسّطًا إلى Unicode بلا أي مكتبة.
 * يكمل MathText (التحليل) وMathEngine (الحساب).
 */
final class MathRender {

    private MathRender() { }

    /** يحوّل تعبير TeX إلى نص Unicode مقروء. */
    static String toUnicode(String tex) {
        if (tex == null || tex.trim().isEmpty()) return "";
        String s = tex;

        // الكسور: \frac{a}{b} → (a)/(b)
        for (int i = 0; i < 8; i++) {
            String n = frac(s);
            if (n.equals(s)) break;
            s = n;
        }

        // الجذور
        s = s.replaceAll("\\\\sqrt\\{([^{}]*)\\}", "√($1)");
        s = s.replace("\\sqrt", "√");

        // الرموز اليونانية
        s = s.replace("\\alpha", "α").replace("\\beta", "β").replace("\\gamma", "γ")
             .replace("\\delta", "δ").replace("\\epsilon", "ε").replace("\\theta", "θ")
             .replace("\\lambda", "λ").replace("\\mu", "μ").replace("\\pi", "π")
             .replace("\\sigma", "σ").replace("\\phi", "φ").replace("\\omega", "ω")
             .replace("\\Delta", "Δ").replace("\\Sigma", "Σ").replace("\\Omega", "Ω");

        // العمليات
        s = s.replace("\\times", "×").replace("\\div", "÷").replace("\\cdot", "·")
             .replace("\\pm", "±").replace("\\mp", "∓");

        // العلاقات
        s = s.replace("\\leq", "≤").replace("\\le", "≤").replace("\\geq", "≥").replace("\\ge", "≥")
             .replace("\\neq", "≠").replace("\\ne", "≠").replace("\\approx", "≈")
             .replace("\\equiv", "≡").replace("\\sim", "∼");

        // المجموعات
        s = s.replace("\\in", "∈").replace("\\notin", "∉").replace("\\subset", "⊂")
             .replace("\\cup", "∪").replace("\\cap", "∩").replace("\\emptyset", "∅")
             .replace("\\forall", "∀").replace("\\exists", "∃");

        // السهام
        s = s.replace("\\to", "→").replace("\\rightarrow", "→").replace("\\leftarrow", "←")
             .replace("\\Rightarrow", "⇒").replace("\\leftrightarrow", "↔");

        // التكامل والمجاميع
        s = s.replace("\\int", "∫").replace("\\sum", "Σ").replace("\\prod", "∏")
             .replace("\\infty", "∞").replace("\\partial", "∂").replace("\\nabla", "∇");

        // الأسس: x^{2} → x²
        s = superscripts(s);
        // الرموز السفلية: a_{i} → aᵢ
        s = subscripts(s);

        // دوال
        s = s.replaceAll("\\\\(sin|cos|tan|log|ln|exp|max|min)\\b", "$1");

        // الأقواس والتنسيق
        s = s.replace("\\left", "").replace("\\right", "")
             .replace("\\,", " ").replace("\\;", " ").replace("\\!", "")
             .replace("\\\\", "\n");

        return s.trim();
    }

    private static String frac(String s) {
        int i = s.indexOf("\\frac");
        if (i < 0) return s;
        int a = s.indexOf('{', i);
        if (a < 0) return s;
        int b = match(s, a);
        if (b < 0) return s;
        int c = s.indexOf('{', b + 1);
        if (c < 0) return s;
        int d = match(s, c);
        if (d < 0) return s;
        String num = s.substring(a + 1, b);
        String den = s.substring(c + 1, d);
        String rep = "(" + num + ")/(" + den + ")";
        return s.substring(0, i) + rep + s.substring(d + 1);
    }

    private static int match(String s, int open) {
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '{') depth++;
            else if (ch == '}') { depth--; if (depth == 0) return i; }
        }
        return -1;
    }

    private static final String SUP = "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾ⁿⁱ";
    private static final String SUPSRC = "0123456789+-=()ni";

    private static String superscripts(String s) {
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '^' && i + 1 < s.length()) {
                int st = i + 1;
                int en = st;
                if (s.charAt(st) == '{') {
                    int m = match(s, st);
                    if (m > 0) { en = m; st++; } else en = st;
                } else en = st + 1;
                String body = s.substring(st, en);
                StringBuilder conv = new StringBuilder();
                for (char x : body.toCharArray()) {
                    int idx = SUPSRC.indexOf(x);
                    conv.append(idx >= 0 ? SUP.charAt(idx) : x);
                }
                out.append(conv);
                i = (s.charAt(i + 1) == '{') ? en + 1 : en;
            } else { out.append(c); i++; }
        }
        return out.toString();
    }

    private static String subscripts(String s) {
        String[] sub = {"₀","₁","₂","₃","₄","₅","₆","₇","₈","₉"};
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '_' && i + 1 < s.length()) {
                int st = i + 1, en = st;
                if (s.charAt(st) == '{') {
                    int m = match(s, st);
                    if (m > 0) { en = m; st++; } else en = st;
                } else en = st + 1;
                String body = s.substring(st, en);
                for (char x : body.toCharArray()) {
                    if (x >= '0' && x <= '9') out.append(sub[x - '0']);
                    else out.append(x);
                }
                i = (s.charAt(i + 1) == '{') ? en + 1 : en;
            } else { out.append(c); i++; }
        }
        return out.toString();
    }

    /** هل النص يحتوي معادلة؟ */
    static boolean hasMath(String s) {
        return MathText.mayContain(s);
    }

    /** يعرض المعادلة النصية كنص عادي مع الحل إن أمكن. */
    static String explain(String tex) {
        String u = toUnicode(tex);
        String plain = u.replaceAll("[{}]", "").replace("\\", "")
                .replace("√", "sqrt").replace("×", "*").replace("÷", "/")
                .replace("−", "-").replace("π", "pi").replace(" ", "");
        String result = MathEngine.evaluate(plain);
        if (result.startsWith("تعبير") || result.startsWith("رمز") || result.startsWith("دالة")) {
            return u;
        }
        return u + " = " + result;
    }
}
