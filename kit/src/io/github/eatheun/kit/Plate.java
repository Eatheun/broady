package io.github.eatheun.kit;

import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewOutlineProvider;

/**
 * The surfaces of the parts, as the background of a view an app makes of other views. It looks like the parts do in every
 * style, and like them it sinks in while its view is pressed.
 *
 * <p>A shadow falls outside the view, so its parent must not clip its children. When something changes in such a parent,
 * Android draws all of the screen again, as it does not know how far the change reaches. So what changes often, like the
 * time or a level, stays in a parent that clips.
 */
public final class Plate {
    private Plate() { }

    /** A card, on the ground or on a picture. */
    public static Drawable card(Style style) {
        return new Surface(style, style.card, Style.CARD_CORNER);
    }

    /** A small card, on a picture that is itself in a card. */
    public static Drawable small(Style style) {
        return new Surface(style, style.plate, Style.SMALL_CORNER);
    }

    /** Raised like a button, with a corner in units. */
    public static Drawable raised(Style style, int corner) {
        return new Surface(style, style.raised, corner);
    }

    /** A raised disc this many units inside its view, which then has the room for its shadow. */
    public static Drawable disc(Style style, float inside) {
        int in = style.px(inside);
        return new Surface(style, style.raised, Surface.ROUND, in, in);
    }

    /** Nothing until it is pressed, with a corner in units: for a key made of a picture and its name. */
    public static Drawable bare(Style style, int corner) {
        return new Surface(style, style.bare, corner);
    }

    /** As strong as the main button: what is on it is drawn in {@link Style#onAccent}. */
    public static Drawable main(Style style) {
        return new Surface(style, style.main, Style.BUTTON_CORNER);
    }

    /**
     * A round groove that joins the buttons in it, across or {@code upright}. It is {@link Style#MID} thick in a view as
     * thick as the finger needs.
     */
    public static Drawable groove(Style style, boolean upright) {
        int room = style.px((Style.TOUCH - Style.MID) / 2f);
        return new Surface(style, style.groove, Surface.ROUND, upright ? room : 0, upright ? 0 : room);
    }

    /** A groove in a card, for a picture or for what is only read. */
    public static Drawable well(Style style) {
        return new Surface(style, style.groove, Style.BUTTON_CORNER);
    }

    /**
     * Make a view a pane, which shows something of its own, such as a map: that is cut to round corners of this many units,
     * and the line of the keys goes over it.
     */
    public static void pane(View v, Style style, int corner) {
        v.setForeground(new Surface(style, style.pane, corner));
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), style.px(corner));
            }
        });
        v.setClipToOutline(true);
    }
}
