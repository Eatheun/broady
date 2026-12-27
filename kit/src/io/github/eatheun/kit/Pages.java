package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Which of several pages is in sight: a dot for each, and a long one for that page. One page has none. */
public final class Pages extends Part {
    private static final int DOT = 12, LONG = 32, GAP = 12;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int page, pages = 1;

    public Pages(Context c, Style style) {
        super(c, style);
        // It is only looked at: the pages say themselves what is on them.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** @param page the one in sight, counted from 0 */
    public void show(int page, int pages) {
        if (page == this.page && pages == this.pages) return;
        this.page = page;
        this.pages = pages;
        invalidate();
    }

    @Override Class<? extends View> role() {
        return View.class;
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(LONG);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(DOT);
    }

    @Override protected void onDraw(Canvas c) {
        if (pages <= 1) return;
        float dot = style.exact(DOT), step = dot + style.exact(GAP), more = style.exact(LONG) - dot;
        float x = (getWidth() - pages * step + style.exact(GAP) - more) / 2, y = (getHeight() - dot) / 2;
        for (int i = 0; i < pages; i++) {
            boolean here = i == (reversed() ? pages - 1 - page : page);
            float wide = here ? dot + more : dot;
            paint.setColor(here ? style.accent : Style.fade(style.off, .6f));
            c.drawRoundRect(x, y, x + wide, y + dot, dot / 2, dot / 2, paint);
            x += wide + step - dot;
        }
    }
}
