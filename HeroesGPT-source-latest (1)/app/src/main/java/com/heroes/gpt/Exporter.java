package com.heroes.gpt;

import android.content.Context;

import java.io.File;
import java.util.List;

/**
 * v84.1: تصدير المحادثات بصيغ متعددة — Markdown · HTML · CSV · نص.
 * مكتوب لبنية HEROES، بلا مكتبات خارجية.
 */
final class Exporter {

    static final String MD = "md";
    static final String HTML = "html";
    static final String CSV = "csv";
    static final String TXT = "txt";

    private Exporter() { }

    static String extension(String format) {
        if (HTML.equals(format)) return ".html";
        if (CSV.equals(format)) return ".csv";
        if (TXT.equals(format)) return ".txt";
        return ".md";
    }

    static String mime(String format) {
        if (HTML.equals(format)) return "text/html";
        if (CSV.equals(format)) return "text/csv";
        return "text/plain";
    }

    /** يبني محتوى محادثة واحدة بالصيغة المطلوبة. */
    static String render(String format, String title, String body, long at) {
        String t = title == null || title.trim().isEmpty() ? "محادثة" : title.trim();
        String b = body == null ? "" : body;
        if (HTML.equals(format)) return html(t, b, at);
        if (CSV.equals(format)) return csv(t, b, at);
        if (TXT.equals(format)) return txt(t, b, at);
        return markdown(t, b, at);
    }

    private static String markdown(String t, String b, long at) {
        return "# " + t + "\n\n> HEROES GPT · " + Helpers.dateTime(at) + "\n\n---\n\n" + b + "\n";
    }

    private static String txt(String t, String b, long at) {
        return t + "\n" + "=".repeat(Math.min(60, Math.max(3, t.length()))) + "\n"
                + "HEROES GPT · " + Helpers.dateTime(at) + "\n\n" + b + "\n";
    }

    private static String csv(String t, String b, long at) {
        StringBuilder sb = new StringBuilder();
        sb.append("العنوان,التاريخ,النص\n");
        sb.append(q(t)).append(',').append(q(Helpers.dateTime(at))).append(',')
          .append(q(b)).append('\n');
        return sb.toString();
    }

    private static String q(String s) {
        String v = s == null ? "" : s.replace("\"", "\"\"");
        return "\"" + v + "\"";
    }

    private static String html(String t, String b, long at) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\">")
          .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
          .append("<title>").append(esc(t)).append("</title><style>")
          .append("body{margin:0;padding:28px;background:#0E1120;color:#F4F7FF;")
          .append("font-family:system-ui,'Segoe UI',Tahoma,sans-serif;line-height:1.75}")
          .append("h1{font-size:22px;margin:0 0 6px;background:linear-gradient(135deg,#2FB3A8,#E8C87A);")
          .append("-webkit-background-clip:text;background-clip:text;color:transparent}")
          .append(".meta{color:#8A94B8;font-size:12px;margin-bottom:18px}")
          .append("pre{background:#161B2E;border:1px solid #2E3A5C;border-radius:14px;padding:14px;")
          .append("overflow:auto;font-size:13px}")
          .append(".body{white-space:pre-wrap;background:#161B2E;border:1px solid #2E3A5C;")
          .append("border-radius:16px;padding:18px}</style></head><body>")
          .append("<h1>").append(esc(t)).append("</h1>")
          .append("<div class=\"meta\">HEROES GPT · ").append(esc(Helpers.dateTime(at))).append("</div>")
          .append("<div class=\"body\">").append(esc(b)).append("</div>")
          .append("</body></html>");
        return sb.toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    /** يصدّر محادثة إلى ملف في مساحة العمل ويعيده. */
    static File export(Context c, String format, String title, String body, long at) {
        try {
            String name = safeName(title) + extension(format);
            File f = FilesProvider.write(c, name, render(format, title, body, at));
            if (f != null) Events.state("export " + format + " " + f.getName());
            return f;
        } catch (Throwable t) { return null; }
    }

    static String safeName(String title) {
        String t = title == null || title.trim().isEmpty() ? "chat" : title.trim();
        t = t.replaceAll("[\\\\/:*?\"<>|\\n\\r]", "_");
        return t.length() > 60 ? t.substring(0, 60) : t;
    }

    /** كل الصيغ المتاحة. */
    static List<String> formats() {
        return java.util.Arrays.asList(MD, HTML, CSV, TXT);
    }
}
