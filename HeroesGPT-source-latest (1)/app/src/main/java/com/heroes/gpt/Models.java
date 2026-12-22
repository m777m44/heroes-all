package com.heroes.gpt;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v83.6: إدارة النماذج — تصنيف حسب القدرة، اختيار الأفضل للمهمة، ووصف مختصر.
 */
final class Models {

    static final class Model {
        public final String id;
        public final String provider;
        public final String family;
        public final int ctxK;        // طول السياق بالآلاف
        public final boolean vision;
        public final boolean tools;
        public final boolean fast;

        Model(String id, String provider, String family, int ctxK,
              boolean vision, boolean tools, boolean fast) {
            this.id = id; this.provider = provider; this.family = family;
            this.ctxK = ctxK; this.vision = vision; this.tools = tools; this.fast = fast;
        }

        public String label() {
            StringBuilder sb = new StringBuilder(id);
            if (vision) sb.append(" 👁");
            if (tools) sb.append(" 🛠");
            if (fast) sb.append(" ⚡");
            return sb.append(" · ").append(ctxK).append("K").toString();
        }
    }

    private Models() { }

    /** يبني وصفًا لنموذج من معرّفه — بلا شبكة. */
    static Model describe(String provider, String id) {
        String p = provider == null ? "" : provider.toLowerCase(Locale.ROOT);
        String m = id == null ? "" : id.toLowerCase(Locale.ROOT);
        String family;
        int ctx = 32;
        boolean vision = false, tools = true, fast = false;

        if (m.contains("gpt-4o") || m.contains("gpt-4.1")) { family = "GPT-4"; ctx = 128; vision = true; }
        else if (m.contains("gpt-4")) { family = "GPT-4"; ctx = 128; }
        else if (m.contains("gpt-3.5") || m.contains("gpt-35")) { family = "GPT-3.5"; ctx = 16; fast = true; }
        else if (m.contains("claude")) { family = "Claude"; ctx = 200; vision = true; }
        else if (m.contains("gemini")) { family = "Gemini"; ctx = 1000; vision = true; }
        else if (m.contains("llama")) { family = "Llama"; ctx = 128; }
        else if (m.contains("qwen")) { family = "Qwen"; ctx = 32; }
        else if (m.contains("deepseek")) { family = "DeepSeek"; ctx = 64; }
        else if (m.contains("mistral") || m.contains("mixtral")) { family = "Mistral"; ctx = 32; }
        else if (m.contains("gemma")) { family = "Gemma"; ctx = 8; fast = true; }
        else if (m.contains("phi")) { family = "Phi"; ctx = 4; fast = true; }
        else { family = "Other"; ctx = 8; }

        if (m.contains("mini") || m.contains("flash") || m.contains("turbo")
                || m.contains("haiku") || m.contains("lite")) fast = true;
        if (m.contains("vision") || m.contains("vl")) vision = true;
        if (m.contains("instruct") || m.contains("chat")) tools = true;

        return new Model(id == null ? "" : id, p, family, ctx, vision, tools, fast);
    }

    /** كل النماذج المتاحة من المزوّدين المضافين. */
    static List<Model> available(Context c) {
        List<Model> out = new ArrayList<>();
        try {
            List<Provider> list = Stores.providers(c);
            if (list == null) return out;
            for (Provider p : list) {
                if (p == null) continue;
                String model = String.valueOf(p.model);
                if (model.isEmpty() || "null".equals(model)) continue;
                if (!Connections.ready(p)) continue;
                out.add(describe(String.valueOf(p.name), model));
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** أفضل نموذج لمهمة: كود · رؤية · سرعة · سياق طويل. */
    static Model bestFor(Context c, String need) {
        List<Model> all = available(c);
        if (all.isEmpty()) return null;
        String n = need == null ? "" : need.toLowerCase(Locale.ROOT);
        Model best = all.get(0);
        int bestScore = Integer.MIN_VALUE;
        for (Model m : all) {
            int score = 0;
            if (n.contains("صور") || n.contains("image") || n.contains("vision")) {
                score += m.vision ? 50 : -20;
            }
            if (n.contains("كود") || n.contains("code") || n.contains("برمج")) {
                score += m.ctxK >= 100 ? 30 : 10;
                score += m.tools ? 10 : 0;
            }
            if (n.contains("سريع") || n.contains("fast") || n.contains("سريعًا")) {
                score += m.fast ? 40 : 0;
            }
            if (n.contains("طويل") || n.contains("long") || n.contains("ملف")) {
                score += m.ctxK / 10;
            }
            if (score == 0) score = m.ctxK / 20 + (m.fast ? 5 : 0);
            if (score > bestScore) { bestScore = score; best = m; }
        }
        return best;
    }

    /** قائمة نصية للعرض. */
    static String report(Context c) {
        List<Model> all = available(c);
        if (all.isEmpty()) return "لا نماذج جاهزة (أضف مفتاح مزوّد أولًا).";
        StringBuilder sb = new StringBuilder();
        for (Model m : all) sb.append("• ").append(m.provider).append(" · ").append(m.label()).append('\n');
        return sb.toString();
    }

    static int count(Context c) { return available(c).size(); }
}
