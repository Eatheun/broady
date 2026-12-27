package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A level that is only read: a line, such as how far a song is, or a ring open at its foot, such as a speed. */
public final class Level extends Part {
    private static final float FROM = 135, SWEEP = 270;
    /** How wide the line of a ring is, in units, or 0 for a line that is not one. */
    private final float ring;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float level;

    private Level(Context c, Style style, float ring) {
        super(c, style);
        this.ring = ring;
        // What it stands for is said by the words beside it.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        paint.setStrokeCap(Paint.Cap.ROUND);
        if (ring > 0) paint.setStyle(Paint.Style.STROKE);
    }

    public static Level line(Context c, Style style) {
        return new Level(c, style, 0);
    }

    /** @param line how wide its line is, in units */
    public static Level ring(Context c, Style style, float line) {
        return new Level(c, style, line);
    }

    /** @param v from 0 to 1 */
    public void show(float v) {
        float to = Steps.clamp(v);
        if (to == level) return;
        level = to;
        invalidate();
    }

    /** None: it is not read out. */
    @Override Class<? extends View> role() {
        return View.class;
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(ring > 0 ? 60 : 110);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(ring > 0 ? 60 : 8);
    }

    @Override protected void onDraw(Canvas c) {
        part(c, 1, style.well);
        if (level > 0) part(c, level, style.accent);
    }

    /** Draw it from its start as far as {@code to}. */
    private void part(Canvas c, float to, int colour) {
        float w = getWidth(), h = getHeight();
        paint.setColor(colour);
        if (ring > 0) {
            float line = style.exact(ring), in = line / 2;
            paint.setStrokeWidth(line);
            c.drawArc(in, in, w - in, h - in, FROM, SWEEP * to, false, paint);
        } else {
            float length = Math.max(h, w * to);
            c.drawRoundRect(reversed() ? w - length : 0, 0, reversed() ? w : length, h, h / 2, h / 2, paint);
        }
    }
}
