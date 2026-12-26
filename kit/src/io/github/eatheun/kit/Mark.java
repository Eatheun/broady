package io.github.eatheun.kit;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;

/** The few signs the parts draw themselves, as one line on a grid of 24. Every other icon comes from the app. */
final class Mark extends Drawable {
    /** Chosen, or on. */
    static final float[] TICK = {5, 12.5f, 9.5f, 17, 19, 7.5f};
    /** It opens something, and points the way the text reads. */
    static final float[] NEXT = {10, 7, 15, 12, 10, 17};
    /** It unfolds. */
    static final float[] DOWN = {7, 10, 12, 15, 17, 10};

    private final float[] points;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line = new Path();

    Mark(float[] points, int colour) {
        this.points = points;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(colour);
    }

    /** The mark {@code size} pixels wide and high, for a view that takes a drawable at the size it says. */
    Mark sized(int size) {
        setBounds(0, 0, size, size);
        return this;
    }

    @Override protected void onBoundsChange(Rect b) {
        shape();
    }

    @Override public boolean onLayoutDirectionChanged(int direction) {
        shape();
        return points == NEXT;
    }

    private void shape() {
        Rect b = getBounds();
        float unit = b.width() / 24f;
        boolean turned = points == NEXT && getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        line.rewind();
        for (int i = 0; i < points.length; i += 2) {
            float x = b.left + unit * (turned ? 24 - points[i] : points[i]), y = b.top + unit * points[i + 1];
            if (i == 0) line.moveTo(x, y);
            else line.lineTo(x, y);
        }
        paint.setStrokeWidth(2 * unit);
    }

    @Override public void draw(Canvas c) {
        c.drawPath(line, paint);
    }

    @Override public void setTintList(ColorStateList tint) {
        if (tint != null) paint.setColor(tint.getDefaultColor());
    }

    @Override public void setAlpha(int alpha) { }

    @Override public void setColorFilter(ColorFilter f) { }

    @Override public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
