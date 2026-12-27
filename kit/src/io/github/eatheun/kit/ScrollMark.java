package io.github.eatheun.kit;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** The thin bar at the end of what is longer than its room: it says that there is more, and how much. */
public final class ScrollMark {
    private static final int WIDTH = 6, SIDE = 6, FOOT = 16;
    private final Style style;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ScrollMark(Style style) {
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

    /**
     * Draw it lying down, for what scrolls sideways.
     *
     * @param start where it may start on the canvas, {@code room} how far it may go from there, and {@code top} its top
     * @param range how wide all is that scrolls, {@code seen} how much of it is in sight, and {@code before} how much of it
     *              is over the left edge, all in the same measure
     */
    public void drawAcross(Canvas c, int start, int room, int top, int range, int seen, int before) {
        if (range <= seen) return;
        int high = style.px(WIDTH);
        float x = start + room * (float) before / range, wide = room * (float) seen / range;
        c.drawRoundRect(x, top, x + wide, top + high, high / 2f, high / 2f, paint);
    }

    /** Draw a line where the list goes on under what stands below it. A cut between two lines of text shows no cut. */
    void goesOn(Canvas c, View list, int foot) {
        c.drawRect(0, foot - style.px(2), list.getWidth(), foot, paint);
    }
}
