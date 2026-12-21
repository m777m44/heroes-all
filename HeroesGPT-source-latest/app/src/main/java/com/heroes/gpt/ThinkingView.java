package com.heroes.gpt;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

/**
 * ThinkingView retained for binary compatibility only.
 * The animated "M" monogram and colorful "Thinking" indicator were removed entirely
 * from HEROESGPT to eliminate response delay.
 */
public class ThinkingView extends View {

    public ThinkingView(Context c) {
        super(c);
    }

    public ThinkingView(Context c, AttributeSet a) {
        super(c, a);
    }

    public void setGlyph(String ignoredGlyph) {
    }

    public void setCompact(boolean compact) {
    }

    public void setBareMode(boolean bare) {
    }

    public void setLabel(String text) {
    }

    public void start() {
    }

    public void start(String statusLabel) {
    }

    public void start(String statusLabel, String ignoredGlyph) {
    }

    public void stop() {
    }

    public void stopImmediate() {
    }

    public boolean isRunning() {
        return false;
    }

    @Override
    protected void onDraw(android.graphics.Canvas canvas) {
        // Intentionally empty — no animation, no "M", no "Thinking" text.
    }
}
