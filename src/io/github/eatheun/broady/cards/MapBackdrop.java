package io.github.eatheun.broady.cards;

import android.content.Context;
import android.widget.FrameLayout;


/**
 * The map is the screen. Everything else in design A floats over it, so this sits at the bottom of
 * the pile and fills whatever area layout.json gives it, rather than living inside a card.
 *
 * <p>Before a position is saved the map has nothing to draw, so the decorative street plan takes
 * that place; the live map is drawn on top of it and simply covers it once a position exists.</p>
 */
public class MapBackdrop extends FrameLayout {

    public MapBackdrop(Context c) {
        super(c);
        addView(new MapDecor(c));
        addView(new LiveMap(c));
    }
}