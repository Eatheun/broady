package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.widget.ScrollView;

import java.util.function.IntSupplier;

/** What scrolls when it is higher than its room, with a mark at its end that says that there is more, and how much. */
public class Scroll extends ScrollView {
    final ScrollMark mark;
    private IntSupplier start;

    /** @param start how far down it starts, in pixels, asked for once all of it has its place */
    public Scroll(Context c, Style style, View all, IntSupplier start) {
        super(c);
        this.start = start;
        mark = new ScrollMark(style);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        // It ends what scrolls itself, below, and what scrolls may have shadows past its own edges.
        setClipChildren(false);
        addView(all);
    }

    /** How far down it is, in pixels. */
    public final int position() {
        return start != null ? start.getAsInt() : getScrollY();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (start == null) return;
        int y = start.getAsInt();
        start = null;
        scrollTo(0, y);
    }

    /** What it stands in does not clip it, as the shadow of a button may go past its place, so what scrolls ends here. */
    @Override protected void dispatchDraw(Canvas c) {
        c.clipRect(0, getScrollY(), getWidth(), getScrollY() + getHeight());
        super.dispatchDraw(c);
        mark.draw(c, this, computeVerticalScrollRange(), getHeight(), getScrollY(), getScrollY());
    }
}
