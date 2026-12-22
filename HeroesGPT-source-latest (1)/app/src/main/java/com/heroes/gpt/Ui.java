package com.heroes.gpt;

import android.content.Context;
import android.graphics.Typeface;

/** v80.7: طبقة توافق صغيرة لـRadialMenu المنقول من buddy-android. */
final class Ui {
    static final int ACCENT = 0xFF7C5CFF;
    static final int ERR = 0xFFFF5A6E;
    static final int ON_ACCENT = 0xFFFFFFFF;

    static final int linkText = 0xFF8FB4FF;

    private Ui() { }

    static Typeface sans(Context c) {
        try { return BuddyTheme.sans(c); } catch (Throwable t) { return Typeface.DEFAULT; }
    }

    /** وزن اختياري (600/700) — يُتجاهل لو الخط لا يدعمه. */
    static Typeface sans(Context c, int weight) {
        Typeface base = sans(c);
        try {
            return Typeface.create(base, weight >= 600 ? Typeface.BOLD : Typeface.NORMAL);
        } catch (Throwable t) {
            return base;
        }
    }
}
