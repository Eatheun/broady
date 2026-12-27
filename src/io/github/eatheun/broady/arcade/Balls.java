package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;

/** The balls a game still has, as full discs, and the ones that are gone, as rings. */
final class Balls extends View {
    /** The size of one, from one to the next, and the line of a ring, in units. */
    static final float SIZE = 26, STEP = 38;
    private static final float LINE = 3;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int all;
    private int left;

    Balls(Context c, int all) {
        super(c);
        this.all = all;
        paint.setStrokeWidth(Env.pxf(LINE));
    }

    /** How wide this many are, in units. */
    static float width(int all) {
        return STEP * (all - 1) + SIZE;
    }

    void show(int n) {
        left = n;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float r = Env.pxf(SIZE) / 2, step = Env.pxf(STEP);
        for (int i = 0; i < all; i++) {
            boolean there = i < left;
            paint.setStyle(there ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setColor(there ? Theme.INK : Theme.INK_2);
            float x = r + i * step;
            c.drawCircle(Stage.rtl ? getWidth() - x : x, r, there ? r : r - Env.pxf(LINE) / 2, paint);
        }
    }
}
