package io.github.eatheun.broady.cards;

import android.content.Context;
import android.widget.FrameLayout;

import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Style;

/**
 * The map is the screen: the cards float over it, so this is at the bottom of the pile and fills whatever area the layout
 * gives it. Where panels leave only a part of the screen to it, it is a card itself.
 *
 * <p>Before a position is saved the live map has nothing to draw but the theme's map colour, which
 * fills the area until there is a position.</p>
 */
public class MapBackdrop extends FrameLayout {

    /**
     * @param car where the car is drawn, in units from the start edge and the top, or null for its usual place
     * @param card whether it is a card on the ground
     */
    public MapBackdrop(Context c, float[] car, boolean card) {
        super(c);
        // The live map fills the area the layout gave this card; a plain View would otherwise measure to nothing.
        LiveMap map = new LiveMap(c);
        map.carAt(car);
        if (card) {
            setBackground(Plate.card(Theme.style));
            Shapes.clip(map, Style.CARD_CORNER);
        }
        addView(map, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }
}
