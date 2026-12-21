package com.heroes.gpt;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * شاشات Debian الأصلية الثلاثة في واحدة: Welcome · InstallProgress · SetupWizard.
 * تعرض الحالة الحقيقية ثم تنفّذ كل خطوة مع سجل حيّ.
 */
public class MmDebianSetupActivity extends Activity {

    private TextView status, log;
    private ScrollView scroll;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean running;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_debian_setup);
        status = (TextView) findViewById(R.id.mm_ds_status);
        log = (TextView) findViewById(R.id.mm_ds_log);
        scroll = (ScrollView) findViewById(R.id.mm_ds_scroll);

        findViewById(R.id.mm_ds_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_ds_install).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run(MmBuildToolsActivity.DEBIAN_SCRIPT, "تثبيت Debian"); }
        });
        findViewById(R.id.mm_ds_desktop).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run(MmBuildToolsActivity.DESKTOP_SCRIPT, "تشغيل سطح المكتب"); }
        });
        findViewById(R.id.mm_ds_flutter).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run(MmBuildToolsActivity.FLUTTER_SCRIPT, "تثبيت Flutter"); }
        });
        probe();
    }

    private void probe() {
        status.setText("بنفحص الحالة…");
        new Thread(new Runnable() {
            @Override public void run() {
                String s;
                try {
                    LinuxSandbox.Exec r = LinuxSandbox.runScript(MmDebianSetupActivity.this,
                            "if [ -x /workspace/debian/bin/sh ]; then echo INSTALLED; du -sh /workspace/debian 2>/dev/null | cut -f1; "
                                    + "else echo MISSING; fi; "
                                    + "ls /workspace/debian/root/.cache/ms-playwright >/dev/null 2>&1 && echo PW=yes || echo PW=no",
                            null, null, 30_000L, null, null);
                    s = r == null ? "تعذّر الفحص" : (r.output == null ? "" : r.output.trim());
                } catch (Throwable t) {
                    s = "خطأ: " + t.getClass().getSimpleName();
                }
                final String out = s;
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (out.startsWith("INSTALLED")) {
                            String size = out.contains("\n") ? out.split("\n")[1].trim() : "?";
                            status.setText("✅ Debian مثبّت · " + size);
                        } else if (out.startsWith("MISSING")) {
                            status.setText("○ Debian غير مثبّت — ابدأ من الخطوة 1");
                        } else {
                            status.setText(out);
                        }
                    }
                });
            }
        }, "mm-ds-probe").start();
    }

    private void run(final String script, final String title) {
        if (running) { append("\n— في عملية شغّالة بالفعل، انتظر.\n"); return; }
        running = true;
        append("\n══════ " + title + " ══════\n");
        status.setText("⏳ " + title + "…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinuxSandbox.Output sink = new LinuxSandbox.Output() {
                        @Override public void onLine(String line) {
                            if (line != null && !line.trim().isEmpty()) append(line + "\n");
                        }
                    };
                    LinuxSandbox.Exec r;
                    if (script == MmBuildToolsActivity.DESKTOP_SCRIPT) {
                        // تشغيل خدمات سطح المكتب كعمليات يملكها التطبيق (تبقى حيّة)
                        String res = DesktopLauncher.start(MmDebianSetupActivity.this);
                        append(res + "\n");
                        append("XVFB_RUNNING=" + (DesktopLauncher.isRunning() ? "YES" : "NO") + "\n");
                        append("PORT_5900=5900 · PORT_6080=6080\n");
                        append("== DESKTOP_READY ==\n");
                        running = false;
                        runOnUiThread(new Runnable() {
                            @Override public void run() { status.setText("✅ سطح المكتب شغّال — افتح RFB أو http://127.0.0.1:6080"); }
                        });
                        return;
                    }
                    if (script == MmBuildToolsActivity.DEBIAN_SCRIPT) {
                        // التنزيل والفك داخل Alpine (لا يحتاج proot)
                        r = LinuxSandbox.runScript(MmDebianSetupActivity.this, script,
                                null, null, 45 * 60 * 1000L, sink, null);
                    } else {
                        // تشغيل داخل Debian عبر proot على مستوى أندرويد
                        java.io.File root = new java.io.File(LinuxSandbox.workspaceDir(MmDebianSetupActivity.this), "debian");
                        r = LinuxSandbox.runInRootfs(MmDebianSetupActivity.this, root, script,
                                45 * 60 * 1000L, sink);
                    }
                    if (r == null) append("\nتعذّر التشغيل.\n");
                    else if (r.setupError != null) append("\nبيئة: " + r.setupError + "\n");
                    else if (r.exitCode == 0) append("\n✅ " + title + " تمّ\n");
                    else append("\nفشل (كود " + r.exitCode + ")\n");
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + "\n");
                } finally {
                    running = false;
                    ui.post(new Runnable() { @Override public void run() { probe(); } });
                }
            }
        }, "mm-ds-run").start();
    }

    private void append(final String s) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    log.append(s);
                    scroll.post(new Runnable() {
                        @Override public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
                    });
                } catch (Throwable ignored) { }
            }
        });
    }
}
