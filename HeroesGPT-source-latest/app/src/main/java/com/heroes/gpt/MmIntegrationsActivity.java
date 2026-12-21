package com.heroes.gpt;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

/**
 * التكاملات والحسابات — نقطة واحدة تجمع:
 *  • ربط Google الرسمي (نفس نظام HEROES الموجود: GoogleSignInActivity + Play Services)
 *  • باقي المزوّدين (GitHub وغيرهم) من شاشة الإضافات الأصلية
 *  • زرار رجوع للواجهة الرئيسية بعد الربط
 */
public class MmIntegrationsActivity extends Activity {

    /** OAuth Client ID الرسمي لتطبيق أندرويد (com.heroes.gpt · SHA-1 561f463f…). */
    static final String CLIENT_ID =
            "449933328908-b4ct577nut808gd1pd28fqc8khm6ck6k.apps.googleusercontent.com";

    /** يضمن أن مزوّدي Google عندهم الـ Client ID قبل أي ربط. */
    private void seedGoogleClientId() {
        try {
            for (String pid : new String[]{"google_drive", "gmail", "google_calendar"}) {
                if (OAuthClient.clientId(this, pid) == null || OAuthClient.clientId(this, pid).isEmpty()) {
                    Stores.setSetting(this, "plg_" + pid + "_client", CLIENT_ID);
                }
            }
        } catch (Throwable ignored) { }
    }

    private TextView status, googleState;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_integrations);

        status = (TextView) findViewById(R.id.mm_int_status);
        googleState = (TextView) findViewById(R.id.mm_int_google_state);

        findViewById(R.id.mm_int_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_int_home).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goHome(); }
        });
        findViewById(R.id.mm_int_google_clientid).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showGoogleHelp(); }
        });
        findViewById(R.id.mm_int_google_connect).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { connectGoogle(); }
        });
        findViewById(R.id.mm_int_plugins).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                goHome();
                Toast.makeText(MmIntegrationsActivity.this,
                        "من الواجهة: زر ⋯ ← الإضافات والتكاملات", Toast.LENGTH_LONG).show();
            }
        });
        seedGoogleClientId();
        wireSites();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private String googlePluginId() {
        try {
            for (PluginCatalog.Plugin p : PluginCatalog.all()) {
                if (p != null && PluginCatalog.isGoogle(p.id)) return p.id;
            }
        } catch (Throwable ignored) { }
        return null;
    }


    /** مواقع تُفتح داخل التطبيق بجلسة دخولها الخاصة. */
    private void wireSites() {
        String[][] sites = {
                {"mm_int_site_github", "https://github.com/login", "GitHub"},
                {"mm_int_site_hf", "https://huggingface.co/login", "Hugging Face"},
                {"mm_int_site_google", "https://accounts.google.com/ServiceLogin", "Google"},
                {"mm_int_site_tg", "https://web.telegram.org", "Telegram Web"},
                {"mm_int_site_figma", "https://www.figma.com/login", "Figma"},
                {"mm_int_site_notion", "https://www.notion.so/login", "Notion"},
                {"mm_int_site_drive", "https://drive.google.com", "Google Drive"},
                {"mm_int_site_slack", "https://slack.com/signin", "Slack"},
        };
        for (final String[] st : sites) {
            int id = getResources().getIdentifier(st[0], "id", getPackageName());
            if (id == 0) continue;
            android.view.View v = findViewById(id);
            if (v == null) continue;
            v.setOnClickListener(new android.view.View.OnClickListener() {
                @Override public void onClick(android.view.View view) {
                    try {
                        // داخل التطبيق بجلسة محفوظة (كوكيز) — وتسجيل الدخول يبقى بعد الإغلاق
                        startActivity(new android.content.Intent(MmIntegrationsActivity.this, MmWebLoginActivity.class)
                                .putExtra(MmWebLoginActivity.EXTRA_URL, st[1])
                                .putExtra(MmWebLoginActivity.EXTRA_TITLE, st[2]));
                    } catch (Throwable t) {
                        android.widget.Toast.makeText(MmIntegrationsActivity.this,
                                "تعذّر فتح " + st[2], android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
    }


    /** حالة الجلسة لكل موقع: ✓ لو فيه كوكيز محفوظة. */
    private void sessionState() {
        String[][] map = {
                {"mm_int_site_github", "github.com", "GitHub"},
                {"mm_int_site_hf", "huggingface.co", "Hugging Face"},
                {"mm_int_site_google", "google.com", "Google"},
                {"mm_int_site_tg", "telegram.org", "Telegram Web"},
                {"mm_int_site_figma", "figma.com", "Figma"},
                {"mm_int_site_notion", "notion.so", "Notion"},
                {"mm_int_site_drive", "drive.google.com", "Google Drive"},
                {"mm_int_site_slack", "slack.com", "Slack"},
        };
        for (String[] m : map) {
            int id = getResources().getIdentifier(m[0], "id", getPackageName());
            if (id == 0) continue;
            android.view.View v = findViewById(id);
            if (!(v instanceof TextView)) continue;
            boolean on = false;
            try {
                String ck = android.webkit.CookieManager.getInstance().getCookie("https://" + m[1]);
                on = ck != null && !ck.isEmpty();
            } catch (Throwable ignored) { }
            ((TextView) v).setText((on ? "✓ " : "○ ") + m[2] + (on ? " · مسجّل" : " · غير مسجّل"));
        }
    }

    private void refresh() {
        try { sessionState(); } catch (Throwable ignored) { }
        try {
            String gid = googlePluginId();
            if (gid == null) {
                googleState.setText("مزوّد Google غير موجود في قائمة الإضافات");
                return;
            }
            boolean on = OAuthClient.isConnected(this, gid);
            String user = OAuthClient.user(this, gid);
            googleState.setText(on
                    ? ("متصل" + (user == null || user.isEmpty() ? "" : " · " + user))
                    : "غير مربوط — الربط رسمي من Google عبر Play Services");
            ((TextView) findViewById(R.id.mm_int_google_connect)).setText(on ? "إعادة الربط" : "ربط بحساب Google");
            status.setText(on ? "✅ تم الربط — تقدر ترجع للواجهة الرئيسية" : "الربط بيتم رسميًا من داخل التطبيق");
        } catch (Throwable ignored) { }
    }

    private void connectGoogle() {
        String gid = googlePluginId();
        if (gid == null) {
            Toast.makeText(this, "مفيش مزوّد Google", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            GoogleSignInActivity.start(this, gid);
        } catch (Throwable t) {
            Toast.makeText(this, "تعذّر بدء الربط: " + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    private void showGoogleHelp() {
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("ربط Google")
                    .setMessage("الربط بيستخدم Google Identity الرسمي داخل التطبيق (Play Services).\n"
                            + "لو ظهر خطأ 10 أو DEVELOPER_ERROR: مفتاح التوقيع (SHA-1) أو الحزمة مش مسجّلين في Google Cloud لمشروعك.")
                    .setPositiveButton("تمام", null)
                    .show();
        } catch (Throwable ignored) { }
    }

    private void goHome() {
        try {
            startActivity(new Intent(this, ConsoleActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch (Throwable ignored) { }
        finish();
    }
}
