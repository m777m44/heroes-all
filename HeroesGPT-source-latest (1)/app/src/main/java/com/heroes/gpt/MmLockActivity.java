package com.heroes.gpt;

import android.app.Activity;
import android.content.Intent;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import java.util.List;

/**
 * شاشة دخول HEROES: حساب + باسورد خاص بكل حساب، أو بصمة الإصبع.
 * أول تشغيل: إنشاء حساب. بعدها: تحقّق ثم دخول.
 */
public class MmLockActivity extends Activity {

    private EditText name, pass, pass2;
    private TextView title, sub, error, go, bio, newAcc;
    private boolean creating = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_lock);

        name = (EditText) findViewById(R.id.mm_lock_name);
        pass = (EditText) findViewById(R.id.mm_lock_pass);
        pass2 = (EditText) findViewById(R.id.mm_lock_pass2);
        title = (TextView) findViewById(R.id.mm_lock_title);
        sub = (TextView) findViewById(R.id.mm_lock_sub);
        error = (TextView) findViewById(R.id.mm_lock_error);
        go = (TextView) findViewById(R.id.mm_lock_go);
        bio = (TextView) findViewById(R.id.mm_lock_bio);
        newAcc = (TextView) findViewById(R.id.mm_lock_new);

        creating = !Accounts.hasAny(this);
        applyMode();

        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { submit(); }
        });
        newAcc.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                creating = true;
                applyMode();
            }
        });
        bio.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { fingerprint(); }
        });

        if (creating) {
            try { name.requestFocus(); } catch (Throwable ignored) { }
        } else {
            // لو فيه بصمة متاحة، جرّبها تلقائيًا أول ما تفتح
            bio.postDelayed(new Runnable() {
                @Override public void run() { if (canBio()) fingerprint(); }
            }, 350);
        }
    }

    private void applyMode() {
        try {
            name.setVisibility(creating ? View.VISIBLE : View.GONE);
            pass2.setVisibility(creating ? View.VISIBLE : View.GONE);
            title.setText(creating ? "إنشاء حساب" : "دخول HEROES");
            sub.setText(creating
                    ? "اختار اسم وباسورد — الباسورد بيتخزّن مشفّر على الجهاز بس"
                    : "كل حساب له باسورد مختلف على هذا الجهاز");
            go.setText(creating ? "إنشاء ودخول" : "دخول");
            newAcc.setVisibility(creating ? View.GONE : View.VISIBLE);
            error.setText("");
            pass.setText("");
            pass2.setText("");
        } catch (Throwable ignored) { }
    }

    private void submit() {
        String p = pass.getText().toString();
        if (p.length() < 4) {
            error.setText("الباسورد لازم 4 حروف على الأقل");
            return;
        }
        if (creating) {
            String p2 = pass2.getText().toString();
            if (!p.equals(p2)) {
                error.setText("الباسوردين مش متطابقين");
                return;
            }
            Accounts.add(this, name.getText().toString(), p);
            done();
            return;
        }
        // تحقّق على كل الحسابات — الباسورد بيحدد الحساب
        List<Accounts.Acc> all = Accounts.list(this);
        for (Accounts.Acc a : all) {
            if (Accounts.verify(a, p)) {
                Accounts.setActive(this, a.id);
                done();
                return;
            }
        }
        error.setText("الباسورد غلط");
    }

    private boolean canBio() {
        try {
            if (Build.VERSION.SDK_INT < 28) return false;
            android.hardware.biometrics.BiometricManager bm =
                    (android.hardware.biometrics.BiometricManager) getSystemService(BIOMETRIC_SERVICE);
            if (bm == null) return false;
            return bm.canAuthenticate() == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS;
        } catch (Throwable t) {
            return false;
        }
    }

    private void fingerprint() {
        if (!canBio()) {
            error.setText("البصمة غير متاحة على هذا الجهاز — استخدم الباسورد");
            return;
        }
        try {
            final CancellationSignal cancel = new CancellationSignal();
            BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                    .setTitle("دخول HEROES")
                    .setSubtitle("استخدم بصمة الإصبع")
                    .setNegativeButton("إلغاء", getMainExecutor(), new android.content.DialogInterface.OnClickListener() {
                        @Override public void onClick(android.content.DialogInterface d, int w) { cancel.cancel(); }
                    })
                    .build();
            prompt.authenticate(cancel, getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    done();
                }
                @Override public void onAuthenticationError(int code, CharSequence msg) {
                    error.setText("البصمة: " + msg);
                }
            });
        } catch (Throwable t) {
            error.setText("تعذّر تشغيل البصمة (" + t.getClass().getSimpleName() + ")");
        }
    }

    private void done() {
        try { Stores.setSetting(this, "mm_unlocked", "1"); } catch (Throwable ignored) { }
        try {
            startActivity(new Intent(this, ConsoleActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch (Throwable ignored) { }
        finish();
    }

    @Override
    public void onBackPressed() {
        // ما ينفعش ترجع لشاشة مقفولة
        moveTaskToBack(true);
    }
}
