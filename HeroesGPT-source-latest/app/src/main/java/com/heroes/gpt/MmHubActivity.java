package com.heroes.gpt;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * مركز MM — شاشة واحدة منظّمة تجمع: حالة التحديث الداخلي (Hugging Face ثم GitHub)
 * وأدوات MM الثلاثة. كل العمليات الحسّاسة داخل try/catch.
 */
public class MmHubActivity extends Activity {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status;
    private TextView action;
    private ProgressBar progress;
    private Updater.Info pending = null;
    private boolean checking = false;
    private static final long CACHE_MS = 10 * 60 * 1000L;   // فحص ناجح يتخزّن 10 دقايق
    private static final String K_CACHE = "mm_update_cache";
    private static final String K_CACHE_AT = "mm_update_cache_at";
    private static final String K_LINK = "mm_last_apk_url";
    private String lastApkUrl = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { FloatingBubbleService.hideFor(); } catch (Throwable ignored) { }
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.mm_hub);

        bindRow(R.id.mm_hub_debian, MmDebianActivity.class);
        bindRow(R.id.mm_hub_desktop, MmDesktopActivity.class);
        bindRow(R.id.mm_hub_account, MmAccountActivity.class);
        bindRow(R.id.mm_hub_terminal, TerminalActivity.class);
        bindRow(R.id.mm_hub_toolbox, ToolboxActivity.class);


        status = (TextView) findViewById(R.id.mm_hub_status);
        progress = (ProgressBar) findViewById(R.id.mm_hub_progress);
        TextView version = (TextView) findViewById(R.id.mm_hub_version);

        try {
            version.setText("v" + Updater.currentVersionName(this));
        } catch (Throwable ignored) {
            version.setText("");
        }

        if (action != null) action.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pending != null) {
                    try { downloadAndInstall(); } catch (Throwable ignored) { }
                } else {
                    TextView copy = (TextView) findViewById(R.id.mm_hub_copylink);
        if (copy != null) {
            copy.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        String url = lastApkUrl != null && !lastApkUrl.isEmpty()
                                ? lastApkUrl
                                : "https://huggingface.co/HEROES2002/heroesgpt-mm/resolve/main/latest.json";
                        android.content.ClipboardManager cm =
                                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("heroes", url));
                        android.widget.Toast.makeText(MmHubActivity.this, "تم نسخ الرابط", android.widget.Toast.LENGTH_SHORT).show();
                    } catch (Throwable ignored) { }
                }
            });
        }

        check();
                }
            }
        });

        try {
            android.widget.Switch bg = (android.widget.Switch) findViewById(R.id.mm_hub_bg);
            if (bg != null) {
                bg.setChecked(HeroesBackendService.isEnabled(this));
                bg.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                        try {
                            Stores.setSetting(MmHubActivity.this, HeroesBackendService.SETTING_ENABLED, on ? "1" : "0");
                            if (on) HeroesBackendService.start(MmHubActivity.this);
                            else HeroesBackendService.stop(MmHubActivity.this);
                        } catch (Throwable ignored) { }
                    }
                });
            }
        } catch (Throwable ignored) { }

        check();
    }




    /** يربط زرًا بأمان ويُظهر سبب أي فشل بدل ما يبقى الضغط بلا أثر. */


    private void safeClick(final int id, final android.view.View.OnClickListener l) {
        try {
            android.view.View v = findViewById(id);
            if (v == null) return;
            v.setClickable(true);
            v.setOnClickListener(new android.view.View.OnClickListener() {
                @Override public void onClick(android.view.View view) {
                    // تغذية بصرية فورية: يوضّح إن اللمسة وصلت
                    try {
                        view.animate().alpha(0.55f).setDuration(70)
                            .withEndAction(new Runnable() {
                                @Override public void run() {
                                    try { view.animate().alpha(1f).setDuration(110).start(); } catch (Throwable ignored) { }
                                }
                            }).start();
                    } catch (Throwable ignored) { }
                    try {
                        l.onClick(view);
                    } catch (Throwable t) {
                        try {
                            android.widget.Toast.makeText(MmHubActivity.this,
                                    "تعذّر الفتح: " + t.getClass().getSimpleName(),
                                    android.widget.Toast.LENGTH_LONG).show();
                        } catch (Throwable ignored) { }
                    }
                }
            });
        } catch (Throwable ignored) { }
    }

    /** يفتح شاشة ويوضّح السبب لو فشلت. */
    private void open(Class<?> target) {
        try {
            startActivity(new Intent(this, target));
        } catch (Throwable t) {
            try {
                android.widget.Toast.makeText(this,
                        "تعذّر فتح " + target.getSimpleName() + ": " + t.getClass().getSimpleName(),
                        android.widget.Toast.LENGTH_LONG).show();
            } catch (Throwable ignored) { }
        }
    }


    /** ينزّل آخر إصدار من الرابط الدائم ويثبّته جوّه التطبيق. */
    private void downloadAndInstall() {
        try {
            android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
            pd.setMessage("بنزّل التحديث…");
            pd.setCancelable(false);
            pd.show();
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        java.io.File f = Updater.download(MmHubActivity.this, new Updater.Progress() {
                            @Override public void onProgress(final int pct) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() { try { pd.setMessage("بنزّل التحديث… " + pct + "%"); } catch (Throwable ignored) { } }
                                });
                            }
                        });
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                try { pd.dismiss(); } catch (Throwable ignored) { }
                                try { Updater.install(MmHubActivity.this); }
                                catch (Throwable t) {
                                    android.widget.Toast.makeText(MmHubActivity.this,
                                            "تعذّر فتح المثبّت: " + t.getClass().getSimpleName(),
                                            android.widget.Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    } catch (Throwable t) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                try { pd.dismiss(); } catch (Throwable ignored) { }
                                android.widget.Toast.makeText(MmHubActivity.this,
                                        "فشل التنزيل: " + t.getClass().getSimpleName(),
                                        android.widget.Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            }, "mm-update-dl").start();
        } catch (Throwable ignored) { }
    }

    @Override protected void onResume() {
        super.onResume();
        try { FloatingBubbleService.hideFor(); } catch (Throwable ignored) { }
    }

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has) {
            try { FloatingBubbleService.hideFor(); } catch (Throwable ignored) { }
        }
    }

    @Override protected void onPause() {
        try { FloatingBubbleService.showFor(); } catch (Throwable ignored) { }
        super.onPause();
    }

    private void check() {
        if (checking) return;
        checking = true;
        try {
            long at = Long.parseLong(Stores.setting(this, K_CACHE_AT));
            String cached = Stores.setting(this, K_CACHE);
            if (cached != null && cached.length() > 0 && System.currentTimeMillis() - at < CACHE_MS) {
                applyCached(cached);
                return;
            }
        } catch (Throwable ignored) { }
        if (progress != null) progress.setVisibility(View.VISIBLE);
        if (action != null) if (action != null) action.setText("جارٍ الفحص…");
        if (status != null) status.setText("بنجيب آخر إصدار من Hugging Face…");

        new Thread(new Runnable() {
            @Override public void run() {
                final Updater.Info info;
                final boolean newer;
                Exception error = null;
                Updater.Info got = null;
                boolean isNew = false;
                try {
                    got = Updater.check();
                    isNew = got != null && Updater.isNewer(MmHubActivity.this, got);
                } catch (Exception e) {
                    error = e;
                }
                info = got;
                newer = isNew;
                final Exception err = error;
                ui.post(new Runnable() {
                    @Override public void run() {
                        checking = false;
                        if (progress != null) progress.setVisibility(View.GONE);
                        if (info != null && newer) {
                            pending = info;
                            remember(info.versionName, info.apkUrl, trim(info.notes));
                            if (status != null) {
                                status.setText("إصدار جديد متاح: v" + info.versionName
                                        + (info.notes == null || info.notes.trim().isEmpty() ? "" : "\n" + trim(info.notes)));
                            }
                            if (action != null) if (action != null) action.setText("تحديث الآن");
                        } else if (info != null) {
                            pending = null;
                            remember("", info.apkUrl == null ? "" : info.apkUrl, "");
                            if (status != null) status.setText("أنت على أحدث إصدار ✓");
                            if (action != null) if (action != null) action.setText("فحص التحديثات");
                        } else {
                            pending = null;
                            if (status != null) status.setText("تعذّر الوصول للمصدر — اتأكد من الإنترنت وحاول تاني."
                                    + (err == null ? "" : "\n(" + err.getClass().getSimpleName() + ")"));
                            if (action != null) if (action != null) action.setText("إعادة المحاولة");
                        }
                    }
                });
            }
        }, "mm-update-check").start();
    }

    /** يعرض نتيجة فحص محفوظة بدون شبكة (أسرع فتح). */
    private void applyCached(String packed) {
        checking = false;
        if (progress != null) progress.setVisibility(View.GONE);
        String[] parts = packed.split("\u0001");
        String ver = parts.length > 0 ? parts[0] : "";
        String url = parts.length > 1 ? parts[1] : "";
        String notes = parts.length > 2 ? parts[2] : "";
        lastApkUrl = url;
        if (ver.isEmpty()) {
            if (status != null) status.setText("أنت على أحدث إصدار ✓ (فحص محفوظ)");
            if (action != null) if (action != null) action.setText("فحص التحديثات");
            return;
        }
        if (status != null) status.setText("إصدار جديد متاح: v" + ver + (notes.isEmpty() ? "" : "\n" + notes));
        if (action != null) if (action != null) action.setText("تحديث الآن");
    }

    private void remember(String version, String url, String notes) {
        try {
            Stores.setSetting(this, K_CACHE, version + "\u0001" + url + "\u0001" + (notes == null ? "" : notes));
            Stores.setSetting(this, K_CACHE_AT, String.valueOf(System.currentTimeMillis()));
            if (url != null && !url.isEmpty()) {
                lastApkUrl = url;
                Stores.setSetting(this, K_LINK, url);
            }
        } catch (Throwable ignored) { }
    }

    private String trim(String notes) {
        String s = notes.trim();
        return s.length() > 220 ? s.substring(0, 220) + "…" : s;
    }

    /** ربط صف بشاشة مع تغذية بصرية. */
    private void bindRow(final int id, final Class<?> target) {
        try {
            android.view.View v = findViewById(id);
            if (v == null) return;
            v.setClickable(true);
            v.setOnClickListener(new android.view.View.OnClickListener() {
                @Override public void onClick(android.view.View view) {
                    try {
                        view.animate().alpha(0.6f).setDuration(70).start();
                        view.animate().alpha(1f).setStartDelay(80).setDuration(120).start();
                    } catch (Throwable ignored) { }
                    try { open(target); } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) { }
    }

}
