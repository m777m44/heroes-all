package com.heroes.gpt;

/** v80.7: توافق ألوان لـRadialMenu. */
final class Theme {
    private Theme() { }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }
}
