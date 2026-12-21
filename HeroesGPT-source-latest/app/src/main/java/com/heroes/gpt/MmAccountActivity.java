package com.heroes.gpt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** إدارة الحساب: تسجيل دخول · إنشاء حساب · مغادرة — كل حساب باسورد مختلف على هذا الجهاز. */
public class MmAccountActivity extends Activity {

    private TextView status;
    private LinearLayout list;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_account);
        status = (TextView) findViewById(R.id.mm_ac_status);
        list = (LinearLayout) findViewById(R.id.mm_ac_list);

        findViewById(R.id.mm_ac_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_ac_login).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { login(); }
        });
        findViewById(R.id.mm_ac_new).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { create(); }
        });
        findViewById(R.id.mm_ac_logout).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { logout(); }
        });
        findViewById(R.id.mm_ac_server).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { editServer(); }
        });
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        try {
            Accounts.Acc a = Accounts.active(this);
            String srv = DeviceServer.hasServer(this)
                    ? ("سيرفر خارجي: " + DeviceServer.serverUrl(this))
                    : "سيرفر خارجي: غير مُعرَّف";
            srv += "\nسيرفر هذا الجهاز: " + DeviceHttpServer.lanAddress()
                 + (DeviceHttpServer.isRunning() ? " (يعمل ✓)" : " (متوقف)");
            String head = (a == null ? "مفيش حساب نشط" : ("الحساب الحالي: " + a.name));
            status.setText(head + "\n" + srv + "\nمعرّف الجهاز: " + DeviceServer.deviceId(this));
            list.removeAllViews();
            List<Accounts.Acc> all = Accounts.list(this);
            for (Accounts.Acc x : all) {
                TextView tv = new TextView(this);
                boolean on = a != null && a.id.equals(x.id);
                tv.setText((on ? "✓ " : "○ ") + x.name);
                tv.setTextColor(on ? 0xFF57D9A3 : 0xFF93A2C4);
                tv.setTextSize(13f);
                int p = Math.round(10 * getResources().getDisplayMetrics().density);
                tv.setPadding(p, p, p, p);
                list.addView(tv);
            }
        } catch (Throwable ignored) { }
    }

    private void login() {
        final EditText pass = new EditText(this);
        pass.setHint("الباسورد");
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("تسجيل الدخول").setView(pass)
                .setPositiveButton("دخول", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String p = pass.getText().toString();
                        for (Accounts.Acc a : Accounts.list(MmAccountActivity.this)) {
                            if (Accounts.verify(a, p)) {
                                Accounts.setActive(MmAccountActivity.this, a.id);
                                Stores.setSetting(MmAccountActivity.this, "mm_unlocked", "1");
                                Toast.makeText(MmAccountActivity.this, "تم الدخول: " + a.name, Toast.LENGTH_SHORT).show();
                                render();
                                return;
                            }
                        }
                        Toast.makeText(MmAccountActivity.this, "باسورد غلط", Toast.LENGTH_SHORT).show();
                    }
                }).setNegativeButton("إلغاء", null).show();
    }

    private void create() {
        final EditText name = new EditText(this);
        name.setHint("اسم الحساب");
        final EditText pass = new EditText(this);
        pass.setHint("باسورد (4+ حروف)");
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(name);
        box.addView(pass);
        new AlertDialog.Builder(this).setTitle("إنشاء حساب جديد").setView(box)
                .setPositiveButton("إنشاء", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String p = pass.getText().toString();
                        if (p.length() < 4) {
                            Toast.makeText(MmAccountActivity.this, "الباسورد لازم 4 حروف", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Accounts.Acc a = Accounts.add(MmAccountActivity.this, name.getText().toString(), p);
                        Stores.setSetting(MmAccountActivity.this, "mm_unlocked", "1");
                        Toast.makeText(MmAccountActivity.this, "تم إنشاء: " + a.name, Toast.LENGTH_SHORT).show();
                        render();
                    }
                }).setNegativeButton("إلغاء", null).show();
    }

    /** سيرفر خاص بهذا الجهاز: العنوان + التوكن. */
    private void editServer() {
        final EditText url = new EditText(this);
        url.setHint("https://server.example.com");
        url.setText(DeviceServer.serverUrl(this));
        url.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI);
        final EditText tok = new EditText(this);
        tok.setHint("التوكن (اختياري)");
        tok.setText(DeviceServer.token(this));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(url);
        box.addView(tok);
        new AlertDialog.Builder(this).setTitle("سيرفر هذا الجهاز").setView(box)
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        DeviceServer.setServerUrl(MmAccountActivity.this, url.getText().toString());
                        DeviceServer.setToken(MmAccountActivity.this, tok.getText().toString());
                        render();
                        Toast.makeText(MmAccountActivity.this, "تم حفظ إعداد السيرفر", Toast.LENGTH_SHORT).show();
                    }
                }).setNegativeButton("إلغاء", null).show();
    }

    private void logout() {
        new AlertDialog.Builder(this).setTitle("مغادرة الحساب")
                .setMessage("هتخرج للشاشة المقفولة وتحتاج تسجّل دخول تاني.")
                .setPositiveButton("مغادرة", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try {
                            Stores.setSetting(MmAccountActivity.this, "mm_unlocked", "0");
                            Accounts.setActive(MmAccountActivity.this, "");
                            startActivity(new Intent(MmAccountActivity.this, MmLockActivity.class)
                                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
                            finish();
                        } catch (Throwable ignored) { }
                    }
                }).setNegativeButton("إلغاء", null).show();
    }
}
