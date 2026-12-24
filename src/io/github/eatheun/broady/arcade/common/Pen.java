package io.github.eatheun.broady.arcade.common;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import io.github.eatheun.broady.ui.Ui;

/** The few flat shapes the games are drawn with, in units. What it draws with is made once, so a drawing makes nothing. */
public final class Pen {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    public Pen() {
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    private Paint fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        return paint;
    }

    private Paint line(int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        return paint;
    }

    /** A box with round corners. */
    public void box(Canvas c, float x, float y, float w, float h, float r, int color) {
        rect.set(x, y, x + w, y + h);
        c.drawRoundRect(rect, r, r, fill(color));
    }

    /** A box with an edge {@code width} wide inside it. */
    public void framed(Canvas c, float x, float y, float w, float h, float r, int color, int edge, float width) {
        box(c, x, y, w, h, r, color);
        rect.inset(width / 2, width / 2);
        c.drawRoundRect(rect, r - width / 2, r - width / 2, line(edge, width));
    }

    /** A shape with {@code corners} equal sides, the first corner at {@code turn} degrees, its corners rounded off. */
    public void shape(Canvas c, int corners, float cx, float cy, float r, float round, double turn, int color) {
        path.rewind();
        for (int i = 0; i < corners; i++) {
            double a = Math.toRadians(turn + 360.0 * i / corners);
            float x = cx + (float) (r * Math.cos(a)), y = cy + (float) (r * Math.sin(a));
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
        line(color, round).setStyle(Paint.Style.FILL_AND_STROKE);
        c.drawPath(path, paint);
    }

    /** A tube open at the top, with a round bottom: its glass when {@code width} is more than 0, else what fills it. */
    public void tube(Canvas c, float x, float y, float w, float h, int color, float width) {
        path.rewind();
        path.moveTo(x, y);
        path.lineTo(x, y + h - w / 2);
        rect.set(x, y + h - w, x + w, y + h);
        path.arcTo(rect, 180, -180);
        path.lineTo(x + w, y);
        c.drawPath(path, width > 0 ? line(color, width) : fill(color));
    }

    /** An arrow head {@code size} wide around a point; it points down, turned by {@code turn} degrees. */
    public void arrow(Canvas c, float cx, float cy, float size, float turn, int color) {
        c.save();
        c.rotate(turn, cx, cy);
        path.rewind();
        path.moveTo(cx - size / 2, cy - size / 4);
        path.lineTo(cx, cy + size / 4);
        path.lineTo(cx + size / 2, cy - size / 4);
        c.drawPath(path, line(color, size / 6));
        c.restore();
    }

    /** One line of text around a point, at the chosen text size as far as it fits in {@code room}. */
    public void text(Canvas c, String s, float cx, float cy, float size, Typeface font, int color, float room) {
        fill(color).setTypeface(font);
        paint.setTextSize(size * Ui.fontScale);
        float w = paint.measureText(s);
        if (w > room) paint.setTextSize(paint.getTextSize() * room / w);
        c.drawText(s, cx, cy - (paint.ascent() + paint.descent()) / 2, paint);
    }
}
