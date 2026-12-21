package com.heroes.gpt;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;

import org.scilab.forge.jlatexmath.TeXConstants;
import org.scilab.forge.jlatexmath.TeXFormula;
import org.scilab.forge.jlatexmath.TeXIcon;

/**
 * عارض معادلات LaTeX — يستخدم مكتبة JLaTeXMath المضمّنة (Apache-2.0) ويرسم الصيغة على Bitmap.
 * الرسم على الخيط الخلفي دائمًا.
 */
final class MmLatex {

    private static boolean ready = false;

    private MmLatex() { }

    static synchronized void init(Context ctx) {
        if (ready) return;
        ru.noties.jlatexmath.JLatexMathAndroid.init(ctx);
        ready = true;
    }

    /** يرجّع صورة الصيغة، أو null لو الصيغة غلط. */
    static Bitmap render(Context ctx, String latex, int sizePx, int color) {
        try {
            init(ctx);
            TeXFormula formula = new TeXFormula(latex == null ? "" : latex.trim());
            TeXIcon icon = formula.createTeXIcon(TeXConstants.STYLE_DISPLAY, sizePx);
            int w = Math.max(1, icon.getIconWidth());
            int h = Math.max(1, icon.getIconHeight());
            Bitmap bmp = Bitmap.createBitmap(w + 8, h + 8, Bitmap.Config.ARGB_8888);
            bmp.eraseColor(Color.TRANSPARENT);
            Canvas canvas = new Canvas(bmp);
            icon.setForeground(new ru.noties.jlatexmath.awt.Color(color));
            ru.noties.jlatexmath.awt.AndroidGraphics2D g2 = new ru.noties.jlatexmath.awt.AndroidGraphics2D();
            g2.setCanvas(canvas);
            canvas.translate(4, 4);
            icon.paintIcon(null, g2, 0, 0);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }
}
