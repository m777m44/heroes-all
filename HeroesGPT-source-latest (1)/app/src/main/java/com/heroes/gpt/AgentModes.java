package com.heroes.gpt;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * v80.1: منطق الأنماط والتصنيف مُستخرج من HeroesAllAgent (تفكيك الـGod Class).
 * نقي بلا أندرويد — قابل للاختبار مباشرة.
 */
final class AgentModes {

    private AgentModes() { }

    static final String SOLO = "solo";
    static final String LEADER = "leader";
    static final String PIPELINE = "pipeline";
    static final String CHECKER = "checker";
    static final String HEROES = "heroes";
    static final String CHAT = "chat";
    static final String DESIGN = "design";
    static final String TEST = "test";
    static final String DEPLOY = "deploy";
    static final String FULL = "full";

    /** تسمية عربية/إنجليزية لكل نمط فريق. */
    static String label(String mode) {
        if (HEROES.equals(mode)) return "فريق هيروس";
        if (CHAT.equals(mode)) return "دردشة فورية";
        if (LEADER.equals(mode)) return "Leader + Workers";
        if (PIPELINE.equals(mode)) return "Pipeline";
        if (CHECKER.equals(mode)) return "Doer + Checker";
        if (DESIGN.equals(mode)) return "مصمم 3D";
        if (TEST.equals(mode)) return "مدقّق واختبار";
        if (DEPLOY.equals(mode)) return "نشر وإطلاق";
        if (FULL.equals(mode)) return "فريق كامل";
        return "Solo";
    }

    /** أنماط تحتاج فريقًا كاملًا (لا دردشة سريعة). */
    static boolean isTeamMode(String mode) {
        return LEADER.equals(mode) || PIPELINE.equals(mode) || CHECKER.equals(mode)
                || HEROES.equals(mode) || DESIGN.equals(mode) || TEST.equals(mode)
                || DEPLOY.equals(mode) || FULL.equals(mode);
    }

    private static final Pattern BUILD_HINT = Pattern.compile(
            "(?iu)(ابن[ِىي]?|انش[ئي]|أنش[ئي]|اصنع|سو[ّ]?ي|اعمل|برمج|طور|أضف|اضف"
            + "|build|create|make|generate|develop|implement|add|refactor|fix)\\s+"
            + "(لي|me)?\\s*(تطبيق|موقع|لعبة|مشروع|صفحة|api|app|website|site|game|project|page|component)");

    /** هل الرسالة دردشة عادية (لا بناء)؟ */
    static boolean isChatMessage(String prompt) {
        if (prompt == null) return false;
        String t = prompt.trim();
        if (t.isEmpty()) return false;
        if (BUILD_HINT.matcher(t).find()) return false;
        String low = t.toLowerCase(Locale.ROOT);
        if (low.startsWith("/") || low.contains("shell:")) return false;
        // رسائل قصيرة جدًا = دردشة
        if (t.length() <= 24) return true;
        return low.matches("(?iu).*(مرحبا|السلام|اهلا|أهلا|هاي|hello|hi|hey|كيف حالك|شكرا|thanks|من انت|who are you).*");
    }
}
