package io.github.eatheun.broady.ui;

import android.content.Context;

import java.util.function.ToIntFunction;

import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.DayNight;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.kit.Colours;
import io.github.eatheun.kit.Style;

/**
 * The look the screens are built in now: the palette picked, with the user's own theme file over it, by day or by
 * night and in normal or in high contrast ({@link #take}). The kit's parts have it as one {@link Style}. The screens
 * that are not made of them yet read the colours here, which have the names of {@code res/raw/palettes.css}, and draw
 * with {@link Shapes}. All of it is read when a view is created, so another look means building the screens again.
 */
public final class Theme {
    /** By night, in high contrast, and with reduced motion, which leaves out ripples and page animation. */
    public static boolean dark, contrast, still;
    /** The look of the kit's parts; set by {@link #fit}. */
    public static Style style;

    public static int GROUND, CARD, CARD_2, WELL, WELL_2, INK, INK_2, OFF, ACCENT, ACCENT_1, ACCENT_2, ON_ACCENT, SOFT;
    /** The map, and what the dark parts of its tiles are drawn in; the alpha is how strongly (MapRules.muted). */
    public static int MAP, MAP_INK;
    /** A thin line between two things: the palette's line in high contrast, else the colour of a groove. */
    public static int EDGE;
    /** What the arcade's games draw their five kinds of piece in. */
    public static final int[] PIECE = new int[5];

    private static ToIntFunction<String> colours;

    private Theme() { }

    /** Take the look the choices in Settings and the user's theme file make now. */
    public static void take(Context c) {
        dark = DayNight.dark(c);
        contrast = Choices.highContrast(c);
        still = Choices.reducedMotion(c);
        Words.scale = Choices.textScale(c);
        Words.fonts(Look.theme(c));
        colours = Look.palette(c).look(dark, contrast);
        GROUND = colours.applyAsInt(Colours.GROUND);
        CARD = colours.applyAsInt(Colours.CARD);
        CARD_2 = colours.applyAsInt(Colours.CARD_2);
        WELL = colours.applyAsInt(Colours.WELL);
        WELL_2 = colours.applyAsInt(Colours.WELL_2);
        INK = colours.applyAsInt(Colours.INK);
        INK_2 = colours.applyAsInt(Colours.INK_2);
        OFF = colours.applyAsInt(Colours.OFF);
        ACCENT = colours.applyAsInt(Colours.ACCENT);
        ACCENT_1 = colours.applyAsInt(Colours.ACCENT_1);
        ACCENT_2 = colours.applyAsInt(Colours.ACCENT_2);
        ON_ACCENT = colours.applyAsInt(Colours.ON_ACCENT);
        SOFT = colours.applyAsInt(Colours.SOFT);
        MAP = colours.applyAsInt(Palette.MAP);
        MAP_INK = colours.applyAsInt(Palette.MAP_INK);
        EDGE = contrast ? colours.applyAsInt(Colours.LINE) : WELL;
        for (int i = 0; i < PIECE.length; i++) PIECE[i] = colours.applyAsInt(Palette.PIECE + (i + 1));
    }

    /** Make the style of the kit's parts, from the look taken last and the units as they are now. */
    public static void fit() {
        style = new Style.Builder(colours).unit(Env.s).textScale(Words.scale).night(dark).contrast(contrast).motion(!still)
                .fonts(Words.regular, Words.medium).build();
        Messages.style(style);
    }

    /** A colour with another alpha, 0 to 255. */
    public static int alpha(int colour, int alpha) {
        return colour & 0xFFFFFF | alpha << 24;
    }
}
