package io.github.eatheun.sample;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** A line icon on a grid of 24. The kit takes any drawable that can be tinted, such as one in {@code res/drawable}. */
final class Icon extends Drawable {
    static final float[][] DROP = {{12, 3, 6, 11, 6, 15, 9, 19.5f, 12, 20.5f, 15, 19.5f, 18, 15, 18, 11, 12, 3}};
    static final float[][] SEARCH = {{5, 11, 7, 6.5f, 11, 5, 15, 6.5f, 17, 11, 15, 15.5f, 11, 17, 7, 15.5f, 5, 11},
        {15.5f, 15.5f, 20, 20}};
    static final float[][] LEAF = {{5, 19, 6, 11, 11, 6, 19, 5, 18, 13, 13, 18, 8.5f, 17.5f}, {5, 19, 13, 11}};
    static final float[][] SUN = {{12, 8, 15, 9, 16, 12, 15, 15, 12, 16, 9, 15, 8, 12, 9, 9, 12, 8}, {12, 2.5f, 12, 4.5f},
        {12, 19.5f, 12, 21.5f}, {2.5f, 12, 4.5f, 12}, {19.5f, 12, 21.5f, 12}};
    static final float[][] BELL = {{5, 17, 7, 14, 7, 10, 9, 6.5f, 12, 5.5f, 15, 6.5f, 17, 10, 17, 14, 19, 17, 5, 17},
        {10.5f, 20, 13.5f, 20}};

    static final float[][] LESS = {{6, 12, 18, 12}}, MORE = {{6, 12, 18, 12}, {12, 6, 12, 18}};

    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    Icon(float[][] lines) {
        for (float[] line : lines) {
            path.moveTo(line[0], line[1]);
            for (int i = 2; i < line.length; i += 2) path.lineTo(line[i], line[i + 1]);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas c) {
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        c.drawPath(path, paint);
        c.restore();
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
