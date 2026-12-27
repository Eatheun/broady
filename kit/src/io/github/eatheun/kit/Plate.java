package io.github.eatheun.kit;

import android.graphics.drawable.Drawable;

/**
 * The surfaces of the parts, as the background of a view an app makes of other views. It looks like the parts do in every
 * style, and like them it sinks in while its view is pressed. A shadow falls outside the view, so its parent must not
 * clip its children.
 */
public final class Plate {
    private Plate() { }

    /** A card, on the ground or on a picture. */
    public static Drawable card(Style style) {
        return new Surface(style, style.card, Style.CARD_CORNER);
    }

    /** A groove in a card, for a picture or for what is only read. */
    public static Drawable well(Style style) {
        return new Surface(style, style.groove, Style.BUTTON_CORNER);
    }
}
