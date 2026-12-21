package com.heroes.gpt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * دموع سلسة تنزل من عيني الفقاعة.
 * تعتمد على postInvalidateOnAnimation (60fps) وحساب الزمن الفعلي — بلا تقطيع.
 */
final class TearView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path drop = new Path();
    private long t0 = 0;
    private boolean running;
    private static final long CYCLE = 2600;   // دورة كاملة لكل دمعة (متوسط)

    TearView(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        paint.setStyle(Paint.Style.FILL);
    }

    void start() {
        if (running) return;
        running = true;
        t0 = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    void stop() {
        running = false;
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0 || !running) return;

        float now = SystemClock.uptimeMillis() - t0;
        // دمعة لكل عين، متأخرة قليلًا عن الأخرى
        drawTear(c, w * 0.36f, h * 0.50f, now, w, h);
        drawTear(c, w * 0.64f, h * 0.50f, now + CYCLE * 0.35f, w, h);

        postInvalidateOnAnimation();
    }

    private void drawTear(Canvas c, float x, float yStart, float now, int w, int h) {
        float p = (now % CYCLE) / CYCLE;         // 0..1
        if (p > 0.72f) return;                    // فجوة صغيرة بين الدموع
        float travel = (p / 0.72f);               // 0..1 نزول
        float y = yStart + travel * (h * 0.46f);
        float size = w * 0.055f * (1f - 0.35f * travel);   // يصغر وهو نازل
        float alpha = 255 * (1f - travel * travel);        // يتلاشى بسلاسة

        paint.setShader(new RadialGradient(x - size * 0.3f, y - size * 0.4f, size * 1.6f,
                new int[]{Color.argb((int) alpha, 210, 240, 255),
                          Color.argb((int) (alpha * 0.85f), 120, 200, 245),
                          Color.argb(0, 120, 200, 245)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));

        drop.reset();
        drop.moveTo(x, y - size * 1.15f);                       // رأس مدبّب
        drop.quadTo(x + size * 0.95f, y + size * 0.15f, x, y + size);
        drop.quadTo(x - size * 0.95f, y + size * 0.15f, x, y - size * 1.15f);
        drop.close();
        c.drawPath(drop, paint);
        paint.setShader(null);
    }
}
