package com.heroes.gpt;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * بوابة المهارات: تفحص كل ملفات المشروع قبل البناء بقواعد مستخرَجة من مهارات HEROES
 * (XML صالح · JSON صالح · manifest · imports · TODO · حجم الأصول).
 * أي فشل يُرجع قائمة مشاكل تُغذّى لحلقة الإصلاح بدل بناء تطبيق معطوب.
 */
final class SkillGate {

    static final class Issue {
        final String skill;
        final String file;
        final String detail;
        Issue(String skill, String file, String detail) {
            this.skill = skill; this.file = file; this.detail = detail;
        }
        @Override public String toString() {
            return "[" + skill + "] " + file + ": " + detail;
        }
    }

    private static final Pattern TODO = Pattern.compile("(?i)\\b(TODO|FIXME|XXX|HACK)\\b");
    private static final Pattern ELLIPSIS = Pattern.compile("(?m)^\\s*\\.\\.\\.\\s*$");

    private SkillGate() { }

    /** يفحص الملفات ويرجع المشاكل (فارغة = جاهز للبناء). */
    static List<Issue> preBuild(List<CodeArtifacts.Artifact> files) {
        List<Issue> out = new ArrayList<>();
        if (files == null) return out;

        boolean hasManifest = false;
        int assetBytes = 0;

        for (CodeArtifacts.Artifact a : files) {
            if (a == null || a.content == null) continue;
            String name = a.fileName == null ? "" : a.fileName;
            String ext = a.ext == null ? "" : a.ext.toLowerCase(java.util.Locale.ROOT);
            String body = a.content;

            // 1) XML صالح
            if ("xml".equals(ext)) {
                if (name.contains("AndroidManifest")) hasManifest = true;
                String err = xmlError(body);
                if (err != null) out.add(new Issue("!xml-wellformed", name, err));
                if (name.contains("AndroidManifest")) {
                    if (!body.contains("package=")) out.add(new Issue("!manifest-check", name, "بدون package="));
                    if (body.contains("<activity") && !body.contains("android:exported"))
                        out.add(new Issue("!manifest-check", name, "activity بدون android:exported (مطلوب targetSdk 31+)"));
                }
            }

            // 2) JSON صالح
            if ("json".equals(ext)) {
                try { new JSONObject(body); }
                catch (Throwable t) {
                    try { new JSONArray(body); }
                    catch (Throwable t2) { out.add(new Issue("!json-valid", name, "JSON غير صالح")); }
                }
            }

            // 3) كود ناقص
            if (TODO.matcher(body).find())
                out.add(new Issue("!no-todo", name, "يحتوي TODO/FIXME — استبدله بكود فعلي"));
            if (ELLIPSIS.matcher(body).find())
                out.add(new Issue("!no-todo", name, "يحتوي «...» كبديل لكود"));

            // 4) imports أساسية في Java/Kotlin
            if (("java".equals(ext) || "kt".equals(ext)) && body.contains("class ")
                    && !body.contains("import ")) {
                out.add(new Issue("!imports", name, "كلاس بدون أي import — تحقق من الاستيرادات"));
            }


            // ===== قواعد إضافية مستخرجة من مهارات البناء =====

            // 6) Flutter/Dart
            if ("dart".equals(ext)) {
                if (body.contains("Widget build") && !body.contains("@override"))
                    out.add(new Issue("!flutter-override", name, "Widget build بدون @override"));
                if (body.contains("setState(") && !body.contains("State<"))
                    out.add(new Issue("!flutter-state", name, "setState خارج StatefulWidget"));
                if (name.contains("pubspec") && !body.contains("flutter:") && !body.contains("dependencies:"))
                    out.add(new Issue("!pubspec", name, "pubspec بدون dependencies/flutter"));
            }

            // 7) Kotlin
            if ("kt".equals(ext)) {
                if (body.contains("import androidx.compose") && !body.contains("@Composable"))
                    out.add(new Issue("!compose", name, "Compose بدون @Composable"));
                if (body.contains("GlobalScope.launch"))
                    out.add(new Issue("!coroutine-scope", name, "GlobalScope — استخدم viewModelScope/lifecycleScope"));
            }

            // 8) Gradle
            if ("gradle".equals(ext) || name.endsWith(".gradle.kts")) {
                if (body.contains("FAIL_ON_PROJECT_REPOS"))
                    out.add(new Issue("!gradle-repos", name, "FAIL_ON_PROJECT_REPOS — استخدم PREFER_PROJECT"));
                if (body.contains("minifyEnabled true") && !body.contains("proguard"))
                    out.add(new Issue("!gradle-r8", name, "minify بدون ملف proguard — قد يكسر التطبيق"));
                if (body.contains("compileSdk") && body.contains("targetSdk")
                        && !body.contains("signingConfig"))
                    out.add(new Issue("!gradle-signing", name, "بدون signingConfig — APK غير موقّع"));
            }

            // 9) HTML/JS
            if ("html".equals(ext)) {
                if (!body.contains("viewport"))
                    out.add(new Issue("!viewport", name, "بدون meta viewport — يظهر مصغّرًا على الجوال"));
                if (body.contains("<script") && !body.contains("</script>"))
                    out.add(new Issue("!html-script", name, "<script> غير مغلق"));
            }
            if ("js".equals(ext) || "ts".equals(ext)) {
                if (body.contains("console.log(") && body.length() > 20000)
                    out.add(new Issue("!js-logs", name, "console.log كثير في ملف كبير — أزلها قبل التسليم"));
            }

            // 10) أمان
            if (body.contains("api_key") || body.contains("API_KEY=")
                    || body.contains("Bearer eyJ") || body.contains("sk-"))
                out.add(new Issue("!no-secrets", name, "مفتاح/توكن مكتوب داخل الكود — انقله لمتغير بيئة"));
            if (body.contains("http://") && !body.contains("localhost") && !body.contains("127.0.0.1"))
                out.add(new Issue("!https", name, "روابط http غير مشفّرة"));

            // 11) Python
            if ("py".equals(ext)) {
                if (body.contains("eval(") || body.contains("exec("))
                    out.add(new Issue("!py-eval", name, "eval/exec — خطر تنفيذ كود"));
                if (body.contains("requests.get(") && !body.contains("timeout="))
                    out.add(new Issue("!py-timeout", name, "requests بدون timeout"));
            }

            // 5) حجم الأصول
            if ("html".equals(ext) || "css".equals(ext) || "js".equals(ext) || "dart".equals(ext))
                assetBytes += body.length();
        }

        if (!hasManifest && !files.isEmpty())
            out.add(new Issue("!manifest-check", "-", "مفيش AndroidManifest.xml في المشروع"));

        if (assetBytes > 6 * 1024 * 1024)
            out.add(new Issue("!size-guard", "-", "أصول نصية >6 ميجا — اضغطها أو اجعلها تحميل عند الطلب"));

        return out;
    }

    /** تحقق بسيط لصحة XML: توازن الوسوم + تهريب المحارف. */
    private static String xmlError(String s) {
        try {
            org.xmlpull.v1.XmlPullParser p = android.util.Xml.newPullParser();
            p.setInput(new java.io.StringReader(s));
            int ev = p.getEventType();
            while (ev != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) ev = p.next();
            return null;
        } catch (Throwable t) {
            String m = t.getMessage();
            return "XML غير صالح" + (m == null ? "" : (": " + (m.length() > 90 ? m.substring(0, 90) : m)));
        }
    }

    /** ملخص قصير يُضاف إلى تقرير الوكيل. */
    static String summary(List<Issue> issues) {
        if (issues == null || issues.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("بوابة المهارات: " + issues.size() + " مشكلة (من 21 قاعدة)\n");
        int n = 0;
        for (Issue i : issues) {
            if (n++ >= 12) { sb.append("…\n"); break; }
            sb.append("• ").append(i).append('\n');
        }
        return sb.toString();
    }
}
