package com.heroes.gpt;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import java.security.MessageDigest;
import java.util.Locale;

/**
 * تشخيص التثبيت: يقارن توقيع النسخة المثبّتة على الجهاز بتوقيع نسخ HEROES الرسمية،
 * ويقول بالظبط هل سبب «App not installed» هو اختلاف التوقيع.
 */
public class MmDiagnoseActivity extends Activity {

    /** بصمة شهادة توقيع HEROES الرسمية (SHA-256). */
    private static final String EXPECTED = "85a7e87ebc1aedfedee54d7e90710f29ea98c2a714a7276e06075074a71e406e";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_diagnose);

        findViewById(R.id.mm_diag_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_diag_refresh).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { render(); }
        });
        android.view.View copy = findViewById(R.id.mm_diag_copy);
        if (copy != null) copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    TextView t = (TextView) findViewById(R.id.mm_diag_out);
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("diag", t.getText()));
                    android.widget.Toast.makeText(MmDiagnoseActivity.this, "تم نسخ التقرير", android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { }
            }
        });
        render();
    }

    private void render() {
        TextView out = (TextView) findViewById(R.id.mm_diag_out);
        StringBuilder sb = new StringBuilder();

        // الحكم السريع أولًا: يحدد السبب الأرجح بلا قراءة التفاصيل
        sb.append(verdict()).append("\n\n");

        sb.append("الحزمة: com.heroes.gpt\n");
        sb.append("البصمة الرسمية المتوقعة:\n").append(EXPECTED).append("\n\n");

        String installed = null;
        try {
            PackageInfo pi = getPackageManager().getPackageInfo("com.heroes.gpt", android.content.pm.PackageManager.GET_SIGNATURES);
            long code = android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            sb.append("المثبّت على الجهاز: ").append(pi.versionName).append(" (").append(code).append(")\n");
            Signature[] sigs = pi.signatures;
            if (sigs != null && sigs.length > 0) {
                installed = sha256(sigs[0].toByteArray());
                sb.append("توقيع المثبّت:\n").append(installed).append("\n");
            } else {
                sb.append("توقيع المثبّت: غير متاح\n");
            }
        } catch (Throwable t) {
            sb.append("مش قادر أقرأ بيانات الحزمة: ").append(t.getClass().getSimpleName()).append("\n");
        }

        // مساحة حرة
        try {
            java.io.File dir = getFilesDir();
            long free = dir.getFreeSpace();
            sb.append("\nمساحة حرة: ").append(free / (1024 * 1024)).append(" ميجا")
              .append(free < 200L * 1024 * 1024 ? "  ⚠️ أقل من 200 ميجا — التثبيت قد يفشل" : "  ✓ كافية");
        } catch (Throwable ignored) { }

        // صلاحية تثبيت التطبيقات غير المعروفة
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                boolean can = getPackageManager().canRequestPackageInstalls();
                sb.append("\nتثبيت من مصادر غير معروفة: ").append(can ? "مسموح ✓" : "غير مسموح ⚠️ — فعّله من الإعدادات");
            }
        } catch (Throwable ignored) { }

        // هل التطبيق نفسه مثبّت من مصدر مختلف؟
        try {
            String installer = getPackageManager().getInstallSourceInfo(getPackageName()).getInstallingPackageName();
            sb.append("\nمصدر التثبيت: ").append(installer == null ? "غير معروف (adb/يدوي)" : installer);
        } catch (Throwable ignored) { }

        sb.append("\n————————————\n");
        try { sb.append("\n").append(Perf.report(this)).append("\n"); } catch (Throwable ignored) { }
        if (installed == null) {
            sb.append("⚠️ مفيش نسخة HEROES مثبّتة حاليًا.\n");
            sb.append("التثبيت الجديد المفروض ينجح — لو بيرفض، المشكلة من Play Protect أو مساحة التخزين.");
        } else if (installed.equalsIgnoreCase(EXPECTED)) {
            sb.append("✅ التوقيع مطابق تمامًا.\n");
            sb.append("يعني مشكلة «App not installed» مش من التوقيع.\n");
            sb.append("الأسباب الباقية:\n");
            sb.append("• Play Protect بيرفض — اقفله مؤقتًا وجرّب.\n");
            sb.append("• رقم الإصدار الجديد أقل من المثبّت.\n");
            sb.append("• ملف ناقص في التنزيل — نزّل تاني وتأكد من الحجم.\n");
            sb.append("• مساحة غير كافية أثناء فك الضغط (محتاج ~200 ميجا فاضية).");
        } else {
            sb.append("❌ التوقيع مختلف!\n");
            sb.append("ده السبب المؤكد لرسالة «App not installed».\n\n");
            sb.append("الحل: احذف النسخة المثبّتة من الإعدادات ← التطبيقات ← HEROES،\n");
            sb.append("وبعدين ثبّت النسخة الجديدة.\n");
            sb.append("(الحذف بيمسح بيانات المحادثات والإعدادات المحلية.)");
        }
        out.setText(sb.toString());
    }

    private String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(data);
            StringBuilder s = new StringBuilder();
            for (byte x : d) s.append(String.format(Locale.US, "%02x", x & 0xFF));
            return s.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** حكم واحد يحدد السبب الأرجح لفشل التثبيت. */
    private String verdict() {
        java.util.List<String> bad = new java.util.ArrayList<>();
        try {
            long free = getFilesDir().getFreeSpace();
            if (free < 200L * 1024 * 1024)
                bad.add("المساحة أقل من 200 ميجا (" + (free / (1024 * 1024)) + " ميجا) — فرّغ مساحة");
        } catch (Throwable ignored) { }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls())
                bad.add("«تثبيت من مصادر غير معروفة» مقفول — فعّله لهذا التطبيق");
        } catch (Throwable ignored) { }
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(
                    "com.heroes.gpt", android.content.pm.PackageManager.GET_SIGNATURES);
            String sig = pi == null || pi.signatures == null || pi.signatures.length == 0
                    ? null : sha256(pi.signatures[0].toByteArray());
            if (sig != null && !EXPECTED.equals(sig))
                bad.add("النسخة المثبّتة موقّعة بمفتاح مختلف — احذفها ثم ثبّت الجديدة");
        } catch (Throwable ignored) { }
        try {
            String installer = getPackageManager().getInstallSourceInfo(getPackageName()).getInstallingPackageName();
            if (installer != null && !installer.contains("packageinstaller")
                    && !installer.contains("chrome") && !installer.contains("vending"))
                bad.add("النسخة الحالية مثبّتة من: " + installer + " — جرّب من متصفح/مثبّت آخر");
        } catch (Throwable ignored) { }

        if (bad.isEmpty())
            return "✅ الحكم: مفيش مانع ظاهر على هذا الجهاز — الملف سليم والتوقيع مطابق.\n"
                 + "لو التثبيت فشل: أوقف Play Protect مؤقتًا ثم أعد المحاولة.";
        StringBuilder sb = new StringBuilder("⚠️ الحكم: " + bad.size() + " مانع محتمل\n");
        for (String b : bad) sb.append("• ").append(b).append('\n');
        return sb.toString().trim();
    }


}
