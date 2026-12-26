package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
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
        GradientDrawable line = new GradientDrawable();
        line.setColor(Style.fade(style.well, .55f));
        line.setSize(0, style.px(2));
        rows.setOrientation(VERTICAL);
        rows.setDividerDrawable(new InsetDrawable(line, style.px(24), 0, style.px(24), 0));
        rows.setShowDividers(SHOW_DIVIDER_MIDDLE);
    }
}
