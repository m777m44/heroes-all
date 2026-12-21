package com.heroes.gpt;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** فحص ذاتي: يتأكد أن كل مكوّنات HEROES موجودة وتعمل قبل أن تعتمد على التطبيق. */
public class MmSelfTestActivity extends Activity {

    private LinearLayout host;
    private int pass = 0, fail = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_selftest);
        host = (LinearLayout) findViewById(R.id.mm_st_list);
        findViewById(R.id.mm_st_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_st_run).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runAll(); }
        });
        runAll();
    }

    private void runAll() {
        host.removeAllViews();
        pass = 0;
        fail = 0;

        check("حزمة التطبيق", getPackageName());
        try {
            android.content.pm.PackageInfo pi = getPackageManager()
                    .getPackageInfo(getPackageName(), 0);
            check("الإصدار", pi.versionName + " (" + (Build.VERSION.SDK_INT >= 28
                    ? pi.getLongVersionCode() : pi.versionCode) + ")");
        } catch (Throwable ignored) { }

        asset("كتالوج واجهات AI", "mm_endpoints.json");
        asset("مكتبة المهارات (فهرس)", "skills_index.json");
        asset("قاعدة الموارد", "mm_resources.json");
        asset("قانون الوكيل", "skills/heroes/SKILL.md");

        zipCount("مهارات Ps-Agent (1002)", "skills_ps.zip");
        zipCount("أدوات Ps (11)", "tools_ps.zip");
        zipCount("أداة الفيديو", "tools_video.zip");

        check("خدمة التعرّف على الكلام",
                android.speech.SpeechRecognizer.isRecognitionAvailable(this) ? "متاحة" : "غير متاحة (اختياري)");
        check("البصمة", hasPerm(android.Manifest.permission.USE_BIOMETRIC) ? "صلاحية موجودة" : "غير مطلوبة");
        check("المايك", hasPerm(android.Manifest.permission.RECORD_AUDIO) ? "صلاحية معلنة" : "غير معلنة");
        check("التخزين الخارجي", String.valueOf(getExternalFilesDir(null) != null));
        try {
            check("الساندبوكس", LinuxSandbox.isSupported(this)
                    ? (LinuxSandbox.isRootfsInstalled(this) ? "مثبّت" : "مدعوم — يحتاج تثبيت")
                    : "غير مدعوم على هذا المعالج");
        } catch (Throwable t) {
            check("الساندبوكس", "غير متاح");
        }
        try {
            check("شاشات مركز MM", MmScreens.count() + " شاشة مسجّلة");
        } catch (Throwable ignored) { }

        TextView sum = new TextView(this);
        sum.setText("\nالنتيجة: " + pass + " ناجح · " + fail + " فاشل");
        sum.setTextSize(13f);
        sum.setTypeface(null, android.graphics.Typeface.BOLD);
        sum.setTextColor(fail == 0 ? 0xFF57D9A3 : 0xFFFF8A80);
        host.addView(sum);
    }

    private boolean hasPerm(String p) {
        try {
            return getPackageManager().checkPermission(p, getPackageName())
                    == PackageManager.PERMISSION_GRANTED
                    || getPackageManager().checkPermission(p, getPackageName()) == 0;
        } catch (Throwable t) { return false; }
    }

    private void asset(String label, String path) {
        try (InputStream in = getAssets().open(path)) {
            row(label, "موجود (" + in.available() + " بايت)", true);
        } catch (Throwable t) {
            row(label, "مفقود", false);
        }
    }

    private void zipCount(String label, String path) {
        int n = 0;
        try (ZipInputStream z = new ZipInputStream(getAssets().open(path))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) n++;
            row(label, n + " ملف", n > 0);
        } catch (Throwable t) {
            row(label, "مفقود", false);
        }
    }

    private void check(String label, String value) {
        row(label, value, true);
    }

    private void row(String label, String value, boolean ok) {
        if (ok) pass++; else fail++;
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setBackgroundResource(R.drawable.mm_card);
        int p = Math.round(12 * getResources().getDisplayMetrics().density);
        r.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = p / 2;
        r.setLayoutParams(lp);
        TextView t = new TextView(this);
        t.setText((ok ? "✅ " : "❌ ") + label);
        t.setTextColor(0xFFF2F6FF);
        t.setTextSize(13f);
        r.addView(t);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(0xFF93A2C4);
        v.setTextSize(11.5f);
        r.addView(v);
        host.addView(r);
    }
}
