package com.heroes.gpt;

import android.content.Context;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * v84.6: تحليل استهلاك المحادثة — أحرف · توكنز تقديرية · تكلفة تقريبية.
 * الحساب كله بـBigDecimal (بلا فقدان دقة).
 */
final class ChatUsage {

    /** سعر تقريبي لكل مليون توكن إدخال/إخراج (دولار). */
    static BigDecimal inputPrice(String family) {
        if ("GPT-4".equals(family)) return Precise.of("2.50");
        if ("Claude".equals(family)) return Precise.of("3.00");
        if ("Gemini".equals(family)) return Precise.of("1.25");
        if ("Llama".equals(family)) return Precise.of("0.20");
        if ("DeepSeek".equals(family)) return Precise.of("0.14");
        return Precise.of("0.50");
    }

    static BigDecimal outputPrice(String family) {
        if ("GPT-4".equals(family)) return Precise.of("10.00");
        if ("Claude".equals(family)) return Precise.of("15.00");
        if ("Gemini".equals(family)) return Precise.of("5.00");
        if ("Llama".equals(family)) return Precise.of("0.60");
        if ("DeepSeek".equals(family)) return Precise.of("0.28");
        return Precise.of("1.50");
    }

    private ChatUsage() { }

    /** تقدير التوكنز من عدد الأحرف (÷4). */
    static long tokens(long chars) {
        return Math.max(0, Math.round(chars / 4.0));
    }

    /** تكلفة تقريبية بالدولار. */
    static BigDecimal cost(String family, long inChars, long outChars) {
        BigDecimal inTok = Precise.of(tokens(inChars));
        BigDecimal outTok = Precise.of(tokens(outChars));
        BigDecimal inCost = Precise.div(
                Precise.mul(inTok, inputPrice(family)), Precise.of(1_000_000L));
        BigDecimal outCost = Precise.div(
                Precise.mul(outTok, outputPrice(family)), Precise.of(1_000_000L));
        return Precise.add(inCost, outCost).setScale(4, java.math.RoundingMode.HALF_UP);
    }

    static final class Row {
        public final String label;
        public final long chars;
        public final long tokens;
        public final BigDecimal cost;

        Row(String label, long chars, long tokens, BigDecimal cost) {
            this.label = label; this.chars = chars; this.tokens = tokens; this.cost = cost;
        }
    }

    /** تحليل محادثة واحدة. */
    static Row analyze(String title, String body, String family) {
        long chars = body == null ? 0 : body.length();
        // نفترض أن 30% من النص إدخال و70% إخراج (تقدير معقول للدردشة)
        long in = Math.round(chars * 0.30);
        long out = chars - in;
        return new Row(title == null ? "محادثة" : title, chars, tokens(chars),
                cost(family, in, out));
    }

    /** تحليل كل المحادثات. */
    static List<Row> all(Context c, String family) {
        List<Row> out = new ArrayList<>();
        try {
            List<Stores.SavedChat> chats = Stores.activeChats(c);
            if (chats == null) return out;
            for (Stores.SavedChat sc : chats) {
                if (sc == null) continue;
                out.add(analyze(sc.title, sc.text, family));
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** الإجمالي. */
    static Row total(Context c, String family) {
        long chars = 0;
        long in = 0, outChars = 0;
        for (Row r : all(c, family)) {
            chars += r.chars;
            in += Math.round(r.chars * 0.30);
            outChars += r.chars - Math.round(r.chars * 0.30);
        }
        return new Row("الإجمالي", chars, tokens(chars), cost(family, in, outChars));
    }

    /** تقرير نصي. */
    static String report(Context c, String family) {
        List<Row> rows = all(c, family);
        if (rows.isEmpty()) return "لا محادثات لتحليلها.";
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (Row r : rows) {
            if (shown++ >= 10) break;
            sb.append("• ").append(Helpers.cut(r.label, 28))
              .append(" — ").append(r.tokens).append(" توكن · $")
              .append(Precise.str(r.cost)).append('\n');
        }
        Row t = total(c, family);
        sb.append("\n").append(rows.size()).append(" محادثة · ")
          .append(t.tokens).append(" توكن · $").append(Precise.str(t.cost));
        return sb.toString();
    }
}
