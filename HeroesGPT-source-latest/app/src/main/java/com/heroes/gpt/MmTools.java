package com.heroes.gpt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;

/**
 * أدوات MM — نقطة دخول موحّدة للشاشات المضافة (مكتبة البرومبتات · الطرفية · صندوق الأدوات).
 * كل حاجة داخل try/catch، فلو تغيّر أي شيء في نسخة قادمة ما بتوقعش التطبيق.
 */
final class MmTools {

    private MmTools() { }

    static void attach(final Activity act, View anchor) {
        if (act == null || anchor == null) return;
        anchor.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                try { open(act); } catch (Throwable ignored) { }
                return true;
            }
        });
    }

    static void open(final Activity act) {
        try {
            act.startActivity(new Intent(act, MmHubActivity.class));
        } catch (Throwable t) {
            // لو أي حاجة منعت الفتح، منرجعش المستخدم بإيد فاضية
            try {
                act.startActivity(new Intent(act, PromptsActivity.class));
            } catch (Throwable ignored) { }
        }
    }
}
