package com.heroes.gpt;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v81.4: مراجعة كود قبل التسليم — مكتوبة لبنية HEROES
 * (بدل نسخة buddy المرتبطة بـSetupState/AgentUpdates/Untrusted).
 * تفحص: أسرار مكشوفة · HTTP غير مشفر · دقة الأرقام · معالجة الأخطاء · تصاريح.
 */
final class Reviewer {

    static final class Finding {
        final String level;   // BLOCKER · WARN · INFO
        final String rule;
        final String detail;
        Finding(String level, String rule, String detail) {
            this.level = level; this.rule = rule; this.detail = detail;
        }
    }

    private static final Pattern SECRET = Pattern.compile(
            "(?i)(api[_-]?key|secret|token|password|passwd|bearer)\\s*[:=]\\s*[\"']([A-Za-z0-9_\\-]{16,})[\"']");
    private static final Pattern HTTP_URL = Pattern.compile("(?i)http://(?!127\\.0\\.0\\.1|localhost)[a-z0-9.-]+");
    private static final Pattern FLOAT_MONEY = Pattern.compile(
            "(?i)(price|amount|total|balance|cost|salary|\\u0633\\u0639\\u0631|\\u0645\\u0628\\u0644\\u063a)\\s*=\\s*[0-9]+\\.[0-9]+");
    private static final Pattern CATCH_EMPTY = Pattern.compile(
            "catch\\s*\\([^)]*\\)\\s*\\{\\s*\\}");
    private static final Pattern EVAL = Pattern.compile("(?i)\\beval\\s*\\(");
    // v83.9: قواعد إضافية
    private static final Pattern TODO_LEFT = Pattern.compile("(?i)(TODO|FIXME|XXX|HACK)\\b");
    private static final Pattern HARDCODED_PATH = Pattern.compile("(/sdcard/|/storage/emulated/0/|C:\\\\Users\\\\)");
    private static final Pattern SLEEP_MAIN = Pattern.compile("(?i)Thread\\.sleep\\s*\\(\\s*(\\d{3,})");
    private static final Pattern NO_TIMEOUT = Pattern.compile("(?i)\\.(openConnection|newCall|execute)\\s*\\(\\s*\\)");

    private Reviewer() { }

    /** يراجع نص الكود ويعيد قائمة الملاحظات. */
    static List<Finding> review(String code) {
        List<Finding> out = new ArrayList<>();
        if (code == null || code.trim().isEmpty()) {
            out.add(new Finding("WARN", "empty", "لا كود للمراجعة."));
            return out;
        }
        Matcher m = SECRET.matcher(code);
        while (m.find()) {
            out.add(new Finding("BLOCKER", "secret",
                    "سر مكشوف: " + m.group(1) + " — انقله لمتغير بيئة أو إعدادات."));
        }
        m = HTTP_URL.matcher(code);
        while (m.find()) {
            out.add(new Finding("BLOCKER", "cleartext",
                    "رابط غير مشفر: " + m.group() + " — استخدم https."));
        }
        m = FLOAT_MONEY.matcher(code);
        while (m.find()) {
            out.add(new Finding("WARN", "float-money",
                    "حساب مالي بـfloat/double: " + m.group().trim() + " — استخدم BigDecimal."));
        }
        m = CATCH_EMPTY.matcher(code);
        int empties = 0;
        while (m.find()) empties++;
        if (empties > 0) {
            out.add(new Finding("WARN", "swallowed-error",
                    empties + " catch فارغ يخفي الأخطاء."));
        }
        m = EVAL.matcher(code);
        if (m.find()) {
            out.add(new Finding("BLOCKER", "eval", "استخدام eval() — خطر حقن."));
        }
        m = TODO_LEFT.matcher(code);
        int todos = 0;
        while (m.find()) todos++;
        if (todos > 0) {
            out.add(new Finding("INFO", "todo", todos + " علامة TODO/FIXME متروكة."));
        }
        m = HARDCODED_PATH.matcher(code);
        while (m.find()) {
            out.add(new Finding("WARN", "hardcoded-path",
                    "مسار ثابت: " + m.group() + " — استخدم مسار التطبيق."));
        }
        m = SLEEP_MAIN.matcher(code);
        while (m.find()) {
            out.add(new Finding("WARN", "blocking-sleep",
                    "Thread.sleep(" + m.group(1) + ") — قد يجمّد الواجهة."));
        }
        m = NO_TIMEOUT.matcher(code);
        while (m.find()) {
            out.add(new Finding("WARN", "no-timeout",
                    m.group(1) + "() بلا مهلة — أضف timeout."));
        }
        if (out.isEmpty()) {
            out.add(new Finding("INFO", "clean", "لا ملاحظات — الكود نظيف."));
        }
        return out;
    }

    /** تقرير نصي جاهز للعرض. */
    static String report(String code) {
        List<Finding> f = review(code);
        StringBuilder sb = new StringBuilder();
        int blockers = 0;
        for (Finding x : f) {
            if ("BLOCKER".equals(x.level)) blockers++;
            sb.append(x.level).append(" · ").append(x.rule).append(" — ").append(x.detail).append('\n');
        }
        sb.append('\n').append(blockers == 0
                ? "النتيجة: يمر التسليم."
                : "النتيجة: " + blockers + " مانع — أصلحه قبل التسليم.");
        return sb.toString();
    }

    /** v86.0: بوابة التسليم — يمنع التسليم لو فيه مانع. */
    static boolean gate(String code) {
        for (Finding f : review(code)) if ("BLOCKER".equals(f.level)) return false;
        return true;
    }

    /** سبب المنع أو "" لو مسموح. */
    static String blockReason(String code) {
        StringBuilder sb = new StringBuilder();
        for (Finding f : review(code)) {
            if ("BLOCKER".equals(f.level)) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(f.rule).append(": ").append(f.detail);
            }
        }
        return sb.toString();
    }

}
