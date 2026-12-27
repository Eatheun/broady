package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import android.widget.LinearLayout;

/**
 * A raised sheet that holds rows, one under the other, with a faint line between them. Its shadow falls outside it, so
 * its parent must not clip its children.
 */
public class Card extends LinearLayout {
    final Style style;

    public Card(Context c, Style style) {
        this(c, style, style.card, Style.CARD_CORNER);
        setPadding(0, style.px(8), 0, style.px(8));
        list(this, style);
    }

    /** A card without room or lines of its own. */
    Card(Context c, Style style, Skin skin, int corner) {
        super(c);
        this.style = style;
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setBackground(new Surface(style, skin, corner));
    }

    /** Add rows, each as wide as the card. */
    public Card with(View... rows) {
        for (View r : rows) addView(r, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return this;
    }

    /** Give a layout the faint line between its rows. */
    static void list(LinearLayout rows, Style style) {
        rows.setOrientation(VERTICAL);
        rows.setDividerDrawable(new Line(style));
        rows.setShowDividers(SHOW_DIVIDER_MIDDLE);
    }

    /** A line over the edge between two rows. It takes no height, so rows are as high together as each is alone. */
    private static final class Line extends Drawn {
        private final Paint paint = new Paint();
        private final int side, half;

        Line(Style style) {
            paint.setColor(Style.fade(style.well, .55f));
            side = style.px(24);
            half = Math.max(1, style.px(1));
        }

        @Override public int getIntrinsicHeight() {
            return 0;
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            c.drawRect(b.left + side, b.top - half, b.right - side, b.top + half, paint);
        }
    }
}
