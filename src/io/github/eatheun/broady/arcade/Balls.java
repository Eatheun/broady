package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Pen;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;

/** The balls a game still has, as full discs, and the ones that are gone, as rings. */
final class Balls extends View {
    /** The size of one, from one to the next, and the line of a ring, in units. */
    static final float SIZE = 26, STEP = 38;
    private static final float LINE = 3;
    private final Pen pen = new Pen();
    private final int all;
    private int left;

    Balls(Context c, int all) {
        super(c);
        this.all = all;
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
        float size = Env.pxf(SIZE), step = Env.pxf(STEP);
        for (int i = 0; i < all; i++) {
            float x = Stage.rtl ? getWidth() - size - i * step : i * step;
            if (i < left) pen.box(c, x, 0, size, size, size / 2, Theme.INK);
            else pen.framed(c, x, 0, size, size, size / 2, 0, Theme.INK_2, Env.pxf(LINE));
        }
    }
}
