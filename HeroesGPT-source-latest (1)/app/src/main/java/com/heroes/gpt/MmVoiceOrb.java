package com.heroes.gpt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** كرة صوتية 3D متفاعلة: لونها وحجمها يتغيّر حسب حالة الكلام. */
public class MmVoiceOrb extends View {

    public static final int IDLE = 0;      // هدوء — سماوي/فيروزي
    public static final int LISTENING = 1; // يستمع — تركوازي
    public static final int SPEAKING = 2;  // بيتكلم — برتقالي/أحمر
    public static final int THINKING = 3;  // يفكر — بنفسجي

    private int state = IDLE;
    private float level = 0f;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MmVoiceOrb(Context c) {
        super(c);
        ring.setStyle(Paint.Style.STROKE);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setState(int s) { state = s; invalidate(); }

    public void setLevel(float l) {
        if (l < 0f) l = 0f;
        if (l > 1f) l = 1f;
        level = l;
        invalidate();
    }

    private int[] colors() {
        switch (state) {
            case LISTENING: return new int[]{0xFF00E5C0, 0xFF00A3A3, 0xFF004D5A};
            case SPEAKING:  return new int[]{0xFFFF7A45, 0xFFE63946, 0xFF7A1120};
            case THINKING:  return new int[]{0xFFC77DFF, 0xFF9D4EDD, 0xFF3C096C};
            default:        return new int[]{0xFF7FD8FF, 0xFF3FA9F5, 0xFF0B2A4A};
        }
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float cx = w / 2f, cy = h / 2f;
        float base = Math.min(w, h) / 2f;
        float t = (SystemClock.uptimeMillis() % 4000) / 4000f;
        float pulse = 1f + 0.06f * (float) Math.sin(t * Math.PI * 2);
        float r = base * (0.62f + 0.22f * level) * pulse;
        int[] col = colors();

        // هالة خارجية
        p.setShader(new RadialGradient(cx, cy, r * 1.5f,
                new int[]{withAlpha(col[0], 140), withAlpha(col[1], 60), Color.TRANSPARENT},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 1.5f, p);

        // الكرة
        p.setShader(new RadialGradient(cx - r * 0.25f, cy - r * 0.3f, r * 1.2f,
                new int[]{col[0], col[1], col[2]}, new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);

        // حلقات متحركة
        ring.setStrokeWidth(base * 0.012f);
        for (int i = 0; i < 3; i++) {
            float phase = (t + i / 3f) % 1f;
            float rr = r * (1.05f + phase * 0.55f);
            ring.setColor(withAlpha(col[0], (int) (150 * (1f - phase))));
            c.drawCircle(cx, cy, rr, ring);
        }

        // لمعة زجاج
        p.setShader(null);
        p.setColor(0x33FFFFFF);
        c.drawCircle(cx - r * 0.28f, cy - r * 0.32f, r * 0.3f, p);

        postInvalidateOnAnimation();
    }

    private int withAlpha(int color, int a) {
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }
}
