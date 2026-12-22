package com.heroes.gpt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v28 — the tools that left the menus (Linux / MCP / Sketchware centre, cloud CLI agents, Mahdi
 * editor, app emulator) are opened from the chat instead:
 * <ul>
 *   <li>the user asks for one in plain words ("open the editor", "شغّل المحاكي");</li>
 *   <li>or the assistant writes a {@code [[tool:name]]} line in its reply.</li>
 * </ul>
 * Pure Java (no Android) so it is covered by JVM tests.
 */
public final class AutoTools {

    public static final String EDITOR = "editor";
    public static final String EMULATOR = "emulator";
    public static final String LINUX = "linux";
    public static final String CONTROL = "control";
    public static final String FILES = "files";
    public static final String APK = "apk";
    public static final String GITHUB = "github";
    /** Prefix of a cloud CLI agent, e.g. {@code cli:aider}. */
    public static final String CLI_PREFIX = "cli:";

    private static final Pattern DIRECTIVE = Pattern.compile(
            "(?m)^[ \\t]*\\[\\[tool:([a-z0-9:_\\-]{2,40})\\]\\][ \\t]*\\r?\\n?");
    private static final Pattern DIRECTIVE_ANY = Pattern.compile("\\[\\[tool:([a-z0-9:_\\-]{2,40})\\]\\]");

    private static final String[] OPEN_WORDS = {
            "open", "launch", "show", "start", "run", "use",
            "افتح", "إفتح", "شغل", "شغّل", "اعرض", "أعرض", "استخدم", "إستخدم", "ابدأ", "اظهر", "أظهر"
    };

    private static final String[] CLI_ENGINES = {
            "opencode", "aider", "openhands", "qwen", "cline", "goose", "crush"
    };

    private AutoTools() { }

    /**
     * A short, explicit request to open a hidden tool.
     *
     * @return the tool name, or null when the message is an ordinary request for the assistant
     */
    public static String fromUserPrompt(String prompt) {
        if (prompt == null) return null;
        String p = prompt.trim().toLowerCase(Locale.ROOT);
        if (p.isEmpty() || p.length() > 90 || p.indexOf('\n') >= 0) return null;
        boolean asksToOpen = false;
        for (String w : OPEN_WORDS) {
            if (p.startsWith(w + " ") || p.contains(" " + w + " ")) { asksToOpen = true; break; }
        }
        if (!asksToOpen) return null;

        if (has(p, "mahdi", "مهدي", "code editor", "the editor", "محرر", "المحرر")) return EDITOR;
        if (has(p, "emulator", "محاكي", "المحاكي")) return EMULATOR;
        if (has(p, "sketchware", "سكتشوير", ".swb", "mcp")) return CONTROL;
        if (has(p, "linux", "لينكس", "terminal", "طرفية", "الطرفية")) return LINUX;
        if (has(p, "claude code", "كلود كود")) return CLI_PREFIX + "mh-claude-code";
        if (has(p, "antigravity")) return CLI_PREFIX + "mh-antigravity";
        for (String e : CLI_ENGINES) if (p.contains(e)) return CLI_PREFIX + e;
        if (has(p, "codex", "kilo", "cloud agent", "cli agent", "وكلاء cli", "الوكلاء السحابي", "وكيل سحابي")) {
            return CLI_PREFIX + "kilo";
        }
        if (has(p, "project files", "file tree", "ملفات المشروع", "شجرة الملفات")) return FILES;
        if (has(p, "plugins", "github", "الإضافات", "الاضافات", "غيت هاب", "جيت هاب")) return GITHUB;
        return null;
    }

    private static boolean has(String hay, String... needles) {
        for (String n : needles) if (hay.contains(n)) return true;
        return false;
    }

    /** Tool names the assistant asked for, in order, without repeats. */
    public static List<String> directives(String reply) {
        List<String> out = new ArrayList<>();
        if (reply == null || reply.indexOf("[[tool:") < 0) return out;
        Matcher m = DIRECTIVE_ANY.matcher(reply);
        while (m.find()) {
            String name = m.group(1);
            if (isKnown(name) && !out.contains(name)) out.add(name);
        }
        return out;
    }

    /** The reply without {@code [[tool:...]]} lines. */
    public static String strip(String reply) {
        if (reply == null) return "";
        if (reply.indexOf("[[tool:") < 0) return reply;
        String out = DIRECTIVE.matcher(reply).replaceAll("");
        return DIRECTIVE_ANY.matcher(out).replaceAll("");
    }

    /** The instruction appended to the system prompt so the assistant can open a hidden tool. */
    public static String protocolPrompt() {
        return "TOOLS YOU CAN OPEN: when the user's task clearly needs one of the app's tools, add one "
                + "line on its own at the end of the reply: [[tool:NAME]] with NAME one of editor (code "
                + "editor), emulator (app emulator), linux (Linux, MCP and Sketchware centre), files "
                + "(project files), apk (APK builder), github (plugins and repositories), cli:opencode, "
                + "cli:aider, cli:openhands (cloud coding agents). Use at most one, and none for ordinary "
                + "answers.";
    }

    public static boolean isKnown(String tool) {
        if (tool == null) return false;
        if (tool.startsWith(CLI_PREFIX)) return tool.length() > CLI_PREFIX.length();
        switch (tool) {
            case EDITOR: case EMULATOR: case LINUX: case CONTROL: case FILES: case APK: case GITHUB:
                return true;
            default:
                return false;
        }
    }

    /** Short label shown in the chat when a hidden tool opens. */
    public static String label(String tool, boolean arabic) {
        if (tool == null) return "";
        if (tool.startsWith(CLI_PREFIX)) {
            return (arabic ? "وكيل CLI السحابي: " : "Cloud CLI agent: ") + tool.substring(CLI_PREFIX.length());
        }
        switch (tool) {
            case EDITOR: return arabic ? "محرر الأكواد" : "Code editor";
            case EMULATOR: return arabic ? "محاكي التطبيقات" : "App emulator";
            case LINUX: return arabic ? "بيئة لينكس" : "Linux environment";
            case CONTROL: return arabic ? "مركز لينكس و MCP و Sketchware" : "Linux, MCP and Sketchware centre";
            case FILES: return arabic ? "ملفات المشروع" : "Project files";
            case APK: return arabic ? "بناء APK" : "APK builder";
            case GITHUB: return arabic ? "الإضافات و GitHub" : "Plugins and GitHub";
            default: return tool;
        }
    }

    // ===== أدوات تلقائية حسب نوع المشروع (تعمل بلا أزرار) =====
    enum Kind { FLUTTER, ANDROID, WEB, PYTHON, NODE, NONE }

    static Kind detectKind(java.util.List<CodeArtifacts.Artifact> files) {
        if (files == null || files.isEmpty()) return Kind.NONE;
        boolean dart = false, gradle = false, html = false, py = false, pkg = false;
        for (CodeArtifacts.Artifact a : files) {
            if (a == null || a.fileName == null) continue;
            String n = a.fileName.toLowerCase(java.util.Locale.ROOT);
            if (n.endsWith(".dart")) dart = true;
            if (n.contains("build.gradle") || n.endsWith("androidmanifest.xml")) gradle = true;
            if (n.endsWith(".html") || n.endsWith(".css")) html = true;
            if (n.endsWith(".py")) py = true;
            if (n.endsWith("package.json")) pkg = true;
        }
        if (dart) return Kind.FLUTTER;
        if (gradle) return Kind.ANDROID;
        if (pkg) return Kind.NODE;
        if (py) return Kind.PYTHON;
        if (html) return Kind.WEB;
        return Kind.NONE;
    }

    /** كتلة سياق تُحقن تلقائيًا في الطلب حسب نوع المشروع. */
    static String projectContext(java.util.List<CodeArtifacts.Artifact> files) {
        Kind k = detectKind(files);
        StringBuilder sb = new StringBuilder("أدوات HEROES التلقائية — نوع المشروع: ");
        switch (k) {
            case FLUTTER: sb.append("Flutter/Dart\n• Flutter 3.24.5 داخل Debian (proot) — لا Alpine/musl.\n• flutter analyze ثم flutter test قبل التسليم.\n• @override على كل Widget build · لا setState خارج StatefulWidget."); break;
            case ANDROID: sb.append("Android/Gradle\n• signingConfig إلزامي · minify مع proguard · PREFER_PROJECT.\n• كل activity بـ android:exported (targetSdk 34).\n• assembleRelease ثم apksigner verify."); break;
            case WEB: sb.append("HTML/Web\n• meta viewport · أغلق كل <script> · لا console.log زائد.\n• موبايل أولًا · اختبر بدون إنترنت."); break;
            case PYTHON: sb.append("Python\n• لا eval/exec · كل requests بـ timeout · لا مفاتيح في الكود."); break;
            case NODE: sb.append("Node\n• إصدارات محددة · لا أسرار في package.json."); break;
            default: sb.append("غير محدد\n• استنتج النوع من أول ملف.");
        }
        sb.append("\n• لا مفاتيح/توكنات في الملفات · لا http غير مشفّر · لا TODO أو «...» كبديل كود.");
        return sb.toString();
    }


    // ===== اختيار تلقائي من الكتالوجات حسب نوع المشروع والملفات =====
    // 1002 مهارة · 147 واجهة · 28 مورد — تُختار بمطابقة الكلمات، بلا أزرار.

    private static final java.util.Map<Kind, String[]> KIND_KEYS = new java.util.HashMap<>();
    static {
        KIND_KEYS.put(Kind.FLUTTER, new String[]{"flutter", "dart", "widget", "mobile", "android"});
        KIND_KEYS.put(Kind.ANDROID, new String[]{"android", "gradle", "kotlin", "apk", "java"});
        KIND_KEYS.put(Kind.WEB, new String[]{"web", "html", "css", "frontend", "ui", "design"});
        KIND_KEYS.put(Kind.PYTHON, new String[]{"python", "script", "automation", "data"});
        KIND_KEYS.put(Kind.NODE, new String[]{"node", "npm", "javascript", "api", "backend"});
        KIND_KEYS.put(Kind.NONE, new String[]{"general", "code", "build"});
    }

    /** أفضل 8 مهارات مطابقة لنوع المشروع من فهرس 1002 مهارة. */
    static String skillsFor(android.content.Context c, java.util.List<CodeArtifacts.Artifact> files) {
        Kind k = detectKind(files);
        String[] keys = KIND_KEYS.get(k);
        StringBuilder sb = new StringBuilder();
        try {
            String raw = readAsset(c, "skills_index.json");
            org.json.JSONArray arr = new org.json.JSONArray(raw);
            int picked = 0;
            for (int i = 0; i < arr.length() && picked < 8; i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String title = o.optString("t", "");
                String cat = o.optString("c", "");
                String desc = o.optString("s", "");
                String hay = (title + " " + cat + " " + desc).toLowerCase(java.util.Locale.ROOT);
                boolean hit = false;
                for (String key : keys) if (hay.contains(key)) { hit = true; break; }
                if (!hit) continue;
                sb.append("• ").append(title);
                if (!desc.isEmpty()) sb.append(" — ").append(desc.length() > 110 ? desc.substring(0, 110) : desc);
                sb.append('\n');
                picked++;
            }
        } catch (Throwable ignored) { }
        return sb.toString();
    }

    /** موارد المطوّر المطابقة للنوع (أيقونات · خطوط · 3D …). */
    static String resourcesFor(android.content.Context c, Kind k) {
        StringBuilder sb = new StringBuilder();
        try {
            org.json.JSONObject root = new org.json.JSONObject(readAsset(c, "mm_resources.json"));
            org.json.JSONArray cats = root.optJSONArray("categories");
            if (cats == null) return "";
            for (int i = 0; i < cats.length(); i++) {
                org.json.JSONObject cat = cats.optJSONObject(i);
                if (cat == null) continue;
                String name = cat.optString("name", "");
                String nl = name.toLowerCase(java.util.Locale.ROOT);
                boolean relevant =
                        (k == Kind.WEB && (nl.contains("3d") || nl.contains("خطوط") || nl.contains("أيقون")))
                     || (k == Kind.FLUTTER && (nl.contains("أيقون") || nl.contains("خطوط")))
                     || (k == Kind.ANDROID && (nl.contains("أيقون") || nl.contains("أصول")))
                     || (k == Kind.NONE);
                if (!relevant) continue;
                org.json.JSONArray items = cat.optJSONArray("items");
                if (items == null) continue;
                sb.append("• ").append(name).append(": ");
                int n = Math.min(4, items.length());
                for (int j = 0; j < n; j++) {
                    org.json.JSONObject it = items.optJSONObject(j);
                    if (it == null) continue;
                    if (j > 0) sb.append(" · ");
                    sb.append(it.optString("t", "")).append(" (").append(it.optString("u", "")).append(")");
                }
                sb.append('\n');
            }
        } catch (Throwable ignored) { }
        return sb.toString();
    }

    private static String readAsset(android.content.Context c, String name) throws Exception {
        java.io.InputStream in = c.getAssets().open(name);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }

    /** الكتلة الكاملة: قواعد + مهارات + موارد — تُحقن تلقائيًا. */
    static String fullContext(android.content.Context c, java.util.List<CodeArtifacts.Artifact> files) {
        StringBuilder sb = new StringBuilder(projectContext(files));
        try {
            String sk = skillsFor(c, files);
            if (!sk.isEmpty()) sb.append("\nمهارات مطابقة تلقائيًا:\n").append(sk);
        } catch (Throwable ignored) { }
        try {
            String rs = resourcesFor(c, detectKind(files));
            if (!rs.isEmpty()) sb.append("\nموارد مطابقة:\n").append(rs);
        } catch (Throwable ignored) { }
        try {
            String ep = endpointsFor(c, detectKind(files));
            if (!ep.isEmpty()) sb.append("\nواجهات AI مناسبة:\n").append(ep);
        } catch (Throwable ignored) { }
        try {
            String pr = promptsFor(c, detectKind(files));
            if (!pr.isEmpty()) sb.append("\nبرومبتات جاهزة:\n").append(pr);
        } catch (Throwable ignored) { }
        try { sb.append("\n").append(integrationsFor()); } catch (Throwable ignored) { }
        return sb.toString();
    }


    // ===== 147 واجهة AI + 280 برومبت — اختيار تلقائي حسب نوع المشروع =====

    /** نوع الواجهات المناسب لكل مشروع. */
    private static String endpointTypeFor(Kind k) {
        switch (k) {
            case WEB: return "موقع خارجي";
            case FLUTTER:
            case ANDROID:
            case PYTHON:
            case NODE: return "text chat";
            default: return "";
        }
    }

    /** أفضل 6 واجهات مطابقة لنوع المشروع من mm_endpoints.json. */
    static String endpointsFor(android.content.Context c, Kind k) {
        StringBuilder sb = new StringBuilder();
        try {
            org.json.JSONObject root = new org.json.JSONObject(readAsset(c, "mm_endpoints.json"));
            org.json.JSONArray list = root.optJSONArray("endpoints");
            if (list == null) return "";
            String want = endpointTypeFor(k);
            int picked = 0;
            for (int i = 0; i < list.length() && picked < 6; i++) {
                org.json.JSONObject o = list.optJSONObject(i);
                if (o == null) continue;
                String type = o.optString("type", "");
                if (!want.isEmpty() && !type.equals(want)) continue;
                String name = o.optString("name", o.optString("slug", ""));
                String url = o.optString("endpoint", "");
                String auth = o.optString("auth", "none");
                String method = o.optString("method", "GET");
                if (url.isEmpty()) continue;
                sb.append("• ").append(name).append(" — ").append(method).append(' ').append(url);
                if (!"none".equals(auth)) sb.append(" (يتطلب توكن)");
                sb.append('\n');
                picked++;
            }
        } catch (Throwable ignored) { }
        return sb.toString();
    }

    /** برومبتات جاهزة مطابقة — للويب/التصميم فقط (268 صورة + 12 فيديو). */
    static String promptsFor(android.content.Context c, Kind k) {
        if (k != Kind.WEB && k != Kind.NONE) return "";
        StringBuilder sb = new StringBuilder();
        try {
            org.json.JSONObject root = new org.json.JSONObject(readAsset(c, "mm_prompts.json"));
            org.json.JSONArray imgs = root.optJSONArray("image");
            if (imgs != null) {
                for (int i = 0; i < imgs.length() && i < 3; i++) {
                    org.json.JSONObject o = imgs.optJSONObject(i);
                    if (o == null) continue;
                    String p = o.optString("prompt_en", "");
                    if (p.isEmpty()) continue;
                    if (p.length() > 100) p = p.substring(0, 100) + "…";
                    sb.append("• صورة: ").append(p).append('\n');
                }
            }
            org.json.JSONArray vids = root.optJSONArray("video");
            if (vids != null && vids.length() > 0) {
                org.json.JSONObject o = vids.optJSONObject(0);
                if (o != null) {
                    String p = o.optString("prompt_en", "");
                    if (!p.isEmpty()) {
                        if (p.length() > 100) p = p.substring(0, 100) + "…";
                        sb.append("• فيديو: ").append(p).append('\n');
                    }
                }
            }
        } catch (Throwable ignored) { }
        return sb.toString();
    }


    /** التكاملات المتاحة داخل التطبيق — تُحقن في سياق البناء تلقائيًا. */
    static String integrationsFor() {
        return "التكاملات المتاحة (استخدمها عند الحاجة دون سؤال المستخدم عن الطريقة):\n"
                + "- GitHub: قراءة/كتابة ملفات · فروع · Pull Requests · Releases · Actions\n"
                + "- Google Drive / Docs / Sheets / Slides / Calendar / Meet\n"
                + "- Railway · Render · Netlify · Vercel (نشر واستضافة)\n"
                + "- Supabase (قاعدة بيانات ومصادقة)\n"
                + "- GitLab (مستودعات وCI)\n"
                + "- ElevenLabs (تحويل نص لصوت · استنساخ صوت)\n"
                + "- Hugging Face (نماذج · مساحات · ملفات)\n";
    }


    /** v79.4: قائمة كل البرومبتات (للبحث في الكتالوج). */
    static java.util.List<String> promptList(android.content.Context c) {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            org.json.JSONObject root = new org.json.JSONObject(readAsset(c, "mm_prompts.json"));
            for (String key : new String[]{"image", "video"}) {
                org.json.JSONArray arr = root.optJSONArray(key);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String t = o.optString("prompt_ar", "");
                    if (t.isEmpty()) t = o.optString("prompt_en", "");
                    if (!t.isEmpty()) out.add(t);
                }
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** v79.4: قائمة الواجهات (endpoints) المتاحة. */
    static java.util.List<String> endpointList(android.content.Context c) {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            org.json.JSONObject root = new org.json.JSONObject(readAsset(c, "mm_endpoints.json"));
            java.util.Iterator<String> it = root.keys();
            while (it.hasNext()) out.add(it.next());
        } catch (Throwable ignored) {
            try {
                org.json.JSONArray arr = new org.json.JSONArray(readAsset(c, "mm_endpoints.json"));
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject o = arr.optJSONObject(i);
                    if (o != null) out.add(o.optString("name", o.optString("id", "endpoint")));
                }
            } catch (Throwable ignored2) { }
        }
        return out;
    }

}