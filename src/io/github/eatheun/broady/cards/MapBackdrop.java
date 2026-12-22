package io.github.eatheun.broady.cards;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import io.github.eatheun.broady.ui.Ui;


/**
 * The map is the screen. Everything else in design A floats over it, so this sits at the bottom of
 * the pile and fills whatever area layout.json gives it, rather than living inside a card.
 *
 * <p>Before a position is saved the map has nothing to draw, so the theme's map base colour takes
 * that place; the live map is drawn on top of it and simply covers it once a position exists.</p>
 */
public class MapBackdrop extends FrameLayout {

    public MapBackdrop(Context c) {
        super(c);
        // Both fill the area layout.json gave this card; a plain View would otherwise measure to nothing.
        View base = new View(c);
        base.setBackgroundColor(Ui.MAP);
        base.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(base, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(new LiveMap(c), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }
}
