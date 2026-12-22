package com.heroes.gpt;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v83.3: بطاقات غنية داخل الدردشة — تكتشف الكود · الجداول · الصور · الملفات
 * في نص الرد وتُعيدها كعناصر منفصلة للعرض.
 */
final class ChatCards {

    static final String CODE = "code";
    static final String TABLE = "table";
    static final String IMAGE = "image";
    static final String FILE = "file";
    static final String TEXT = "text";

    static final class Card {
        public final String kind;
        public final String title;
        public final String body;
        public final String lang;

        Card(String kind, String title, String body, String lang) {
            this.kind = kind; this.title = title; this.body = body; this.lang = lang;
        }

        public boolean isRich() { return !TEXT.equals(kind); }
    }

    private static final Pattern FENCE = Pattern.compile(
            "```([a-zA-Z0-9_+\\-]*)\\n([\\s\\S]*?)```", Pattern.MULTILINE);
    private static final Pattern IMG = Pattern.compile(
            "!\\[[^\\]]*\\]\\((https?://[^\\s)]+)\\)");
    private static final Pattern LINK_FILE = Pattern.compile(
            "\\[([^\\]]+)\\]\\((https?://[^\\s)]+\\.(?:pdf|zip|apk|md|txt|csv))(?:\\)|\\?[^)]*\\))",
            Pattern.CASE_INSENSITIVE);

    private ChatCards() { }

    /** يقسّم نص الرد إلى بطاقات. */
    static List<Card> parse(String text) {
        List<Card> out = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return out;

        String rest = text;
        Matcher m = FENCE.matcher(text);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) addText(out, text.substring(last, m.start()));
            String lang = m.group(1) == null || m.group(1).isEmpty() ? "code" : m.group(1);
            String code = m.group(2) == null ? "" : m.group(2);
            out.add(new Card(CODE, lang.toUpperCase(java.util.Locale.ROOT), code, lang));
            last = m.end();
        }
        if (last < text.length()) addText(out, text.substring(last));
        if (out.isEmpty()) addText(out, rest);
        return out;
    }

    private static void addText(List<Card> out, String chunk) {
        if (chunk == null) return;
        String t = chunk.trim();
        if (t.isEmpty()) return;

        // صور
        Matcher img = IMG.matcher(t);
        boolean foundImg = false;
        while (img.find()) {
            out.add(new Card(IMAGE, "صورة", img.group(1), ""));
            foundImg = true;
        }
        if (foundImg) return;

        // ملفات
        Matcher file = LINK_FILE.matcher(t);
        boolean foundFile = false;
        while (file.find()) {
            out.add(new Card(FILE, file.group(1), file.group(2), ""));
            foundFile = true;
        }
        if (foundFile) return;

        // جدول Markdown
        if (looksLikeTable(t)) {
            out.add(new Card(TABLE, "جدول", t, ""));
            return;
        }
        out.add(new Card(TEXT, "", t, ""));
    }

    /** هل النص جدول Markdown؟ */
    static boolean looksLikeTable(String s) {
        if (s == null) return false;
        String[] lines = s.split("\n");
        if (lines.length < 2) return false;
        int rows = 0;
        for (String l : lines) {
            String t = l.trim();
            if (t.startsWith("|") && t.endsWith("|")) rows++;
            else if (!t.isEmpty() && rows > 0) break;
        }
        if (rows < 2) return false;
        // سطر الفاصل |---|---|
        for (String l : lines) {
            String t = l.trim();
            if (t.matches("\\|?[\\s:-]*-[\\s:|-]*\\|?")) return true;
        }
        return rows >= 3;
    }

    /** عدد البطاقات الغنية. */
    static int richCount(String text) {
        int n = 0;
        for (Card c : parse(text)) if (c.isRich()) n++;
        return n;
    }

    /** ملخص مختصر للبطاقات. */
    static String summary(String text) {
        List<Card> cards = parse(text);
        int code = 0, tables = 0, images = 0, files = 0;
        for (Card c : cards) {
            if (CODE.equals(c.kind)) code++;
            else if (TABLE.equals(c.kind)) tables++;
            else if (IMAGE.equals(c.kind)) images++;
            else if (FILE.equals(c.kind)) files++;
        }
        StringBuilder sb = new StringBuilder();
        if (code > 0) sb.append("💻 ").append(code).append(" كود  ");
        if (tables > 0) sb.append("📊 ").append(tables).append(" جدول  ");
        if (images > 0) sb.append("🖼 ").append(images).append(" صورة  ");
        if (files > 0) sb.append("📎 ").append(files).append(" ملف");
        return sb.length() == 0 ? "نص فقط" : sb.toString().trim();
    }

    /** v85.0: يرسم البطاقات HTML داكن RTL جاهز للعرض. */
    static String renderHtml(String text) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\">")
          .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
          .append("<style>")
          .append("body{margin:0;padding:14px;background:#0E1120;color:#F4F7FF;")
          .append("font-family:system-ui,'Segoe UI',Tahoma,sans-serif;line-height:1.7;font-size:14px}")
          .append(".card{background:#161B2E;border:1px solid #2E3A5C;border-radius:14px;")
          .append("padding:12px;margin:0 0 10px}")
          .append(".hdr{display:flex;justify-content:space-between;align-items:center;")
          .append("color:#2FB3A8;font-size:12px;margin-bottom:6px;font-weight:600}")
          .append("pre{margin:0;overflow:auto;font-size:12.5px;color:#D8E0F5}")
          .append("table{border-collapse:collapse;width:100%;font-size:12.5px}")
          .append("td,th{border:1px solid #2E3A5C;padding:6px 8px;text-align:right}")
          .append("th{background:#1F2740;color:#E8C87A}")
          .append("img{max-width:100%;border-radius:10px;display:block}")
          .append("a{color:#7CE0D4}")
          .append(".txt{white-space:pre-wrap}")
          .append("</style></head><body>");
        for (Card c : parse(text)) {
            sb.append("<div class=\"card\">");
            if (CODE.equals(c.kind)) {
                sb.append("<div class=\"hdr\"><span>").append(esc(c.title)).append("</span>")
                  .append("<span>").append(c.body.split("\n").length).append(" سطر</span></div>")
                  .append("<pre>").append(esc(c.body)).append("</pre>");
            } else if (TABLE.equals(c.kind)) {
                sb.append("<div class=\"hdr\"><span>جدول</span></div>")
                  .append(tableHtml(c.body));
            } else if (IMAGE.equals(c.kind)) {
                sb.append("<img src=\"").append(esc(c.body)).append("\" alt=\"\">");
            } else if (FILE.equals(c.kind)) {
                sb.append("<div class=\"hdr\"><span>").append(esc(c.title)).append("</span></div>")
                  .append("<a href=\"").append(esc(c.body)).append("\">").append(esc(c.body)).append("</a>");
            } else {
                sb.append("<div class=\"txt\">").append(esc(c.body)).append("</div>");
            }
            sb.append("</div>");
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    private static String tableHtml(String md) {
        StringBuilder sb = new StringBuilder("<table>");
        String[] lines = md.split("\n");
        boolean head = true;
        for (String line : lines) {
            String t = line.trim();
            if (!t.startsWith("|")) continue;
            if (t.matches("\\|?[\\s:-]*-[\\s:|-]*\\|?")) continue;   // سطر الفاصل
            String[] cells = t.split("\\|");
            sb.append("<tr>");
            for (int i = 0; i < cells.length; i++) {
                String cell = cells[i].trim();
                if (cell.isEmpty()) continue;
                sb.append(head ? "<th>" : "<td>").append(esc(cell))
                  .append(head ? "</th>" : "</td>");
            }
            sb.append("</tr>");
            head = false;
        }
        return sb.append("</table>").toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

}
