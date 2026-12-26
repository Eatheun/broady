package io.github.eatheun.kit;

import android.graphics.Canvas;
import android.graphics.Rect;

/** The round tick on the chosen one of several, such as a {@link Tile} or a {@link Row}. */
final class TickMark extends Drawn {
    static final int SIZE = 40;
    private final Surface disc;
    private final Mark tick;
    private final int side;

    TickMark(Style style) {
        disc = new Surface(style, style.main, Surface.ROUND);
        tick = new Mark(Mark.TICK, style.onAccent);
        side = style.px(SIZE);
    }

    @Override protected void onBoundsChange(Rect b) {
        disc.setBounds(b);
        int in = Math.round(b.width() * .175f);
        tick.setBounds(b.left + in, b.top + in, b.right - in, b.bottom - in);
    }

    @Override public void draw(Canvas c) {
        disc.draw(c);
        tick.draw(c);
    }

    @Override public int getIntrinsicWidth() {
        return side;
    }

    @Override public int getIntrinsicHeight() {
        return side;
    }
}
