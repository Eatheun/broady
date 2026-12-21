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
        // Both fill the area layout.json gave this card; a plain View would otherwise measure to nothing.
        addView(new MapDecor(c), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(new LiveMap(c), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }
}