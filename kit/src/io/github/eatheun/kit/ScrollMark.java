package io.github.eatheun.kit;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** The thin bar at the end of a list that is longer than its room: it says that there is more, and how much. */
final class ScrollMark {
    private static final int WIDTH = 6, SIDE = 6, FOOT = 16;
    private final Style style;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    ScrollMark(Style style) {
        this.style = style;
        paint.setColor(Style.fade(style.off, .7f));
    }

    /**
     * Draw it over {@code list}.
     *
     * @param range how high all of the list is, {@code seen} how much of it is in sight, and {@code above} how much of it
     *              is over the top, all in the same measure
     * @param top   where the top of the list is on the canvas
     */
    void draw(Canvas c, View list, int range, int seen, int above, int top) {
        if (range <= seen) return;
        int side = style.px(SIDE), wide = style.px(WIDTH), foot = style.px(FOOT), room = list.getHeight() - 2 * foot;
        float high = room * (float) seen / range, y = top + foot + room * (float) above / range;
        int x = list.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? side : list.getWidth() - side - wide;
        c.drawRoundRect(x, y, x + wide, y + high, wide / 2f, wide / 2f, paint);
    }

    /** Draw a line where the list goes on under what stands below it. A cut between two lines of text shows no cut. */
    void goesOn(Canvas c, View list, int foot) {
        c.drawRect(0, foot - style.px(2), list.getWidth(), foot, paint);
    }
}
