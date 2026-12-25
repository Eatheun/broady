package io.github.eatheun.broady.cards;

import android.content.Context;
import android.widget.FrameLayout;


/**
 * The map is the screen. Everything else in design A floats over it, so this sits at the bottom of
 * the pile and fills whatever area the layout gives it, rather than living inside a card.
 *
 * <p>Before a position is saved the live map has nothing to draw but the theme's map colour, which
 * fills the area until there is a position.</p>
 */
public class MapBackdrop extends FrameLayout {

    public MapBackdrop(Context c) {
        super(c);
        // The live map fills the area the layout gave this card; a plain View would otherwise measure to nothing.
        addView(new LiveMap(c, false), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }
}
