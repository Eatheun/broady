package io.github.eatheun.kit;

import android.graphics.Canvas;
import android.graphics.Rect;

/** What a {@link Style} looks like at a glance: three discs in its colours, each over the edge of the one before. */
public final class Swatch extends Drawn {
    private static final int SIZE = 32, OVER = 10;
    private final Style style;
    private final Surface[] discs;

    public Swatch(Style style) {
        this.style = style;
        discs = new Surface[style.swatch.length];
        for (int i = 0; i < discs.length; i++) discs[i] = new Surface(style, style.swatch[i], Surface.ROUND);
    }

    @Override public int getIntrinsicWidth() {
        return style.px(discs.length * (SIZE - OVER) + OVER);
    }

    @Override public int getIntrinsicHeight() {
        return style.px(SIZE);
    }

    @Override protected void onBoundsChange(Rect b) {
        for (int i = 0; i < discs.length; i++) {
            int left = b.left + style.px(i * (SIZE - OVER));
            discs[i].setBounds(left, b.top, left + b.height(), b.bottom);
        }
    }

    @Override public void draw(Canvas c) {
        for (Surface disc : discs) disc.draw(c);
    }
}
