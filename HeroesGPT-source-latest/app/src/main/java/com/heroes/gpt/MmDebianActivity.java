package com.heroes.gpt;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شاشات Debian الأصلية (Dashboard · Storage · Display · Logs · System)
 * تُبنى برمجيًا وتقرأ بيانات حقيقية من الـrootfs.
 */
public class MmDebianActivity extends Activity {

    private LinearLayout body;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_debian);
        body = (LinearLayout) findViewById(R.id.mm_db_body);
        status = (TextView) findViewById(R.id.mm_db_status);

        findViewById(R.id.mm_db_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_db_setup).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new android.content.Intent(MmDebianActivity.this, MmDebianSetupActivity.class)); }
                catch (Throwable ignored) { }
            }
        });
        findViewById(R.id.mm_db_refresh).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load(); }
        });
        load();
    }

    private void load() {
        body.removeAllViews();
        status.setText("بنجمع البيانات…");
        new Thread(new Runnable() {
            @Override public void run() {
                final StringBuilder sb = new StringBuilder();
                sb.append("###root\n");
                append(sb, "ls -la /workspace/debian 2>/dev/null | head -12 || echo 'Debian غير مثبّت'");
                sb.append("###storage\n");
                append(sb, "df -h /workspace 2>/dev/null | tail -2; du -sh /workspace/debian 2>/dev/null");
                sb.append("###system\n");
                append(sb, "uname -a 2>/dev/null; cat /etc/debian_version 2>/dev/null");
                sb.append("###display\n");
                // خدمات سطح المكتب تعمل في proot منفصل — نستعلم عنها من داخل Debian نفسه
                try {
                    java.io.File root = new java.io.File(LinuxSandbox.workspaceDir(MmDebianActivity.this), "debian");
                    if (new java.io.File(root, "bin/sh").exists()) {
                        LinuxSandbox.Exec d = LinuxSandbox.runInRootfs(MmDebianActivity.this, root,
                                "echo \"XVFB=$(pgrep -f Xvfb >/dev/null && echo RUNNING || echo STOPPED)\"\n"
                                        + "echo \"VNC=$(pgrep -f x11vnc >/dev/null && echo RUNNING || echo STOPPED)\"\n"
                                        + "echo \"NOVNC=$(pgrep -f websockify >/dev/null && echo RUNNING || echo STOPPED)\"\n"
                                        + "echo \"XFCE=$(pgrep -f xfce >/dev/null && echo RUNNING || echo STOPPED)\"\n"
                                        + "/bin/bash -c '(echo > /dev/tcp/127.0.0.1/5900) 2>/dev/null && echo PORT_5900=OPEN || echo PORT_5900=CLOSED'\n"
                                        + "/bin/bash -c '(echo > /dev/tcp/127.0.0.1/6080) 2>/dev/null && echo PORT_6080=OPEN || echo PORT_6080=CLOSED'\n",
                                40_000L, null);
                        String o = d == null || d.output == null ? "" : d.output.trim();
                        sb.append(o.isEmpty() ? "لا خدمات شغالة — شغّل «2 · سطح المكتب»".concat("\n") : o.concat("\n"));
                    } else {
                        sb.append("Debian غير مثبّت\n");
                    }
                } catch (Throwable t) {
                    sb.append("تعذّر الفحص: ").append(t.getClass().getSimpleName()).append('\n');
                }
                sb.append("###logs\n");
                append(sb, "tail -20 /tmp/heroes-desktop.log 2>/dev/null || echo 'لا يوجد سجل بعد'");
                runOnUiThread(new Runnable() {
                    @Override public void run() { render(sb.toString()); }
                });
            }
        }, "mm-debian").start();
    }

    private void append(StringBuilder sb, String cmd) {
        try {
            LinuxSandbox.Exec r = LinuxSandbox.runScript(this, cmd, null, null, 45_000L, null, null);
            if (r == null) { sb.append("(تعذّر التشغيل)\n"); return; }
            if (r.setupError != null) { sb.append("(بيئة: ").append(r.setupError).append(")\n"); return; }
            sb.append(r.output == null || r.output.trim().isEmpty() ? "(فارغ)" : r.output.trim()).append("\n");
        } catch (Throwable t) {
            sb.append("(خطأ: ").append(t.getClass().getSimpleName()).append(")\n");
        }
    }

    private void render(String raw) {
        status.setText("جاهز");
        String[] parts = raw.split("###");
        String[][] titles = {
                {"root", "🗂 الجذر"},
                {"storage", "💾 التخزين"},
                {"system", "🖥 النظام"},
                {"display", "🖼 العرض"},
                {"logs", "📜 السجلات"},
        };
        for (String[] t : titles) {
            String content = "";
            for (String p : parts) {
                if (p.startsWith(t[0] + "\n")) { content = p.substring(t[0].length()).trim(); break; }
            }
            TextView head = new TextView(this);
            head.setText(t[1]);
            head.setTextColor(0xFF7FD8FF);
            head.setTextSize(13.5f);
            head.setTypeface(head.getTypeface(), android.graphics.Typeface.BOLD);
            int p8 = Math.round(12 * getResources().getDisplayMetrics().density);
            head.setPadding(0, p8, 0, Math.round(4 * getResources().getDisplayMetrics().density));
            body.addView(head);

            TextView tv = new TextView(this);
            tv.setText(content.isEmpty() ? "(لا بيانات)" : content);
            tv.setTextColor(0xFF93A2C4);
            tv.setTextSize(11f);
            tv.setTypeface(android.graphics.Typeface.MONOSPACE);
            tv.setTextIsSelectable(true);
            body.addView(tv);
        }
    }
}
