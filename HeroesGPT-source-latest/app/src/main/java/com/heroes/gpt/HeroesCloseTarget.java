package com.heroes.gpt;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * هدف الإغلاق ثلاثي الأبعاد: كرة بنفسجية متوهّجة + بروق بنفسجية متحركة.
 * كل ما تقرّب الفقاعة منه بيكبر ويلمع أكتر (proximity 0..1)، وبيتحرك بسلاسة على 60fps.
 */
final class HeroesCloseTarget extends View {

    private final Paint orb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bolt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private float proximity = 0f;
    private long lastBolt = 0L;
    private final Path[] bolts = new Path[7];

    HeroesCloseTarget(Context c) {
        super(c);
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(0xCC9D4EDD);
        bolt.setStyle(Paint.Style.STROKE);
        bolt.setStrokeCap(Paint.Cap.ROUND);
        bolt.setColor(0xFFC77DFF);
        bolt.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        core.setColor(0x66E0AAFF);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    void setProximity(float p) {
        if (p < 0f) p = 0f;
        if (p > 1f) p = 1f;
        if (Math.abs(p - proximity) > 0.02f) {
            proximity = p;
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float cx = w / 2f, cy = h / 2f;
        float base = Math.min(w, h) / 2f;
        float pulse = (float) (0.94 + 0.06 * Math.sin(SystemClock.uptimeMillis() / 320.0));
        float scale = (0.86f + 0.22f * proximity) * pulse;
        float r = base * scale;

        // هالة بنفسجية متدرّجة (إحساس 3D)
        orb.setShader(new RadialGradient(cx, cy * 0.92f, r * 1.15f,
                new int[]{0xEE7B2CBF, 0xBB9D4EDD, 0x339D4EDD, 0x00000000},
                new float[]{0f, 0.45f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, orb);

        // حلقتان مائلتان تدوران ببطء = إحساس 3D حقيقي
        float spin = (SystemClock.uptimeMillis() % 9000) / 9000f * 360f;
        ring.setStrokeWidth(2.5f + 3f * proximity);
        ring.setColor(0xCC9D4EDD);
        c.save();
        c.rotate(spin, cx, cy);
        c.drawOval(cx - r * 0.92f, cy - r * 0.42f, cx + r * 0.92f, cy + r * 0.42f, ring);
        c.restore();
        ring.setColor(0x99C77DFF);
        c.save();
        c.rotate(-spin * 0.7f, cx, cy);
        c.drawOval(cx - r * 0.62f, cy - r * 0.88f, cx + r * 0.62f, cy + r * 0.88f, ring);
        c.restore();
        ring.setColor(0xCCE0AAFF);
        c.drawCircle(cx, cy, r * 0.72f, ring);

        // نواة فاتحة (لمعة الزجاج)
        core.setAlpha((int) (90 + 90 * proximity));
        c.drawCircle(cx - r * 0.18f, cy - r * 0.22f, r * 0.26f, core);

        // بروق بنفسجية حيّة حوالين الكرة
        long now = SystemClock.uptimeMillis();
        if (now - lastBolt > 110) {
            lastBolt = now;
            for (int i = 0; i < bolts.length; i++) bolts[i] = makeBolt(cx, cy, r, i);
        }
        bolt.setStrokeWidth(1.6f + 1.6f * proximity);
        bolt.setAlpha((int) (120 + 135 * proximity));
        for (Path p : bolts) if (p != null) c.drawPath(p, bolt);

        postInvalidateOnAnimation();
    }

    /** برق متعرّج من حوالين الكرة للخارج. */
    private Path makeBolt(float cx, float cy, float r, int idx) {
        Path p = new Path();
        double a = Math.toRadians(rnd.nextInt(360));
        float x = cx + (float) Math.cos(a) * r * 0.55f;
        float y = cy + (float) Math.sin(a) * r * 0.55f;
        p.moveTo(x, y);
        int steps = 4 + rnd.nextInt(3);
        float len = r * (0.5f + 0.5f * rnd.nextFloat());
        for (int i = 1; i <= steps; i++) {
            float t = i / (float) steps;
            float jx = (rnd.nextFloat() - 0.5f) * r * 0.28f;
            float jy = (rnd.nextFloat() - 0.5f) * r * 0.28f;
            x = cx + (float) Math.cos(a) * r * (0.55f + len * t) + jx;
            y = cy + (float) Math.sin(a) * r * (0.55f + len * t) + jy;
            p.lineTo(x, y);
        }
        return p;
    }

    /** وميض برق بنفسجي يغطّي الشاشة كلها لحظة الإغلاق ثم يختفي. */
    static View makeFlash(Context c) {
        final FlashView f = new FlashView(c);
        return f;
    }

    static final class FlashView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint b = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Random rnd = new Random();
        private long start = SystemClock.uptimeMillis();

        FlashView(Context c) {
            super(c);
            b.setStyle(Paint.Style.STROKE);
            b.setColor(0xFFE0AAFF);
            b.setStrokeWidth(3f);
            b.setMaskFilter(new BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL));
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        @Override
        protected void onDraw(Canvas c) {
            long t = SystemClock.uptimeMillis() - start;
            float k = Math.min(1f, t / 420f);
            int alpha = (int) (170 * (1f - k));
            p.setShader(new RadialGradient(getWidth() / 2f, getHeight() / 2f, getWidth() * 0.8f,
                    new int[]{Color.argb(alpha, 157, 78, 221), Color.argb(alpha / 3, 123, 44, 191), Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, getWidth(), getHeight(), p);
            b.setAlpha(alpha);
            for (int i = 0; i < 9; i++) {
                Path path = new Path();
                float x = rnd.nextFloat() * getWidth();
                path.moveTo(x, 0);
                for (int s = 1; s <= 5; s++) {
                    path.lineTo(x + (rnd.nextFloat() - 0.5f) * 120f, getHeight() * s / 5f);
                }
                c.drawPath(path, b);
            }
            if (k < 1f) postInvalidateOnAnimation();
        }
    }
}
