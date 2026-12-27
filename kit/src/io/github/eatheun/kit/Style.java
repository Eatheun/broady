package io.github.eatheun.kit;

import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.function.ToIntFunction;

/**
 * How the parts look, and all they need from the app that uses them. A style never changes once it is built: for another
 * palette, day or night, or a larger text size the app makes a new one and builds its screen again with it.
 *
 * <p>Every size is in units, and {@link #px} makes pixels of them.
 */
public final class Style {
    /** The three corners. What slides is round instead. */
    public static final int CARD_CORNER = 28, BUTTON_CORNER = 20, SMALL_CORNER = 12;
    /** The three sizes of text. */
    public static final int TEXT = 24, LARGE = 32, TITLE = 40;
    /** The height a part takes touches on, and the lower ones it can be drawn at: in a title row, and in a list row. */
    public static final int TOUCH = 76, MID = 60, LOW = 52;

    static final int WHITE = 0xFFFFFFFF;
    private static final int WHITE_FOOT = 0xFFEDEDED, BLACK = 0xFF000000;
    /** How strong the shade in a groove is by day and by night. */
    private static final float GROOVE_DAY = .20f, GROOVE_NIGHT = .45f;

    /**
     * For what the app draws itself: the colour behind everything, of text, of quiet text, of what is chosen, and of what
     * lies on that.
     */
    public final int ground, ink, quiet, accent, onAccent;
    final int off, well, onInk;
    /** What lies over the screen behind a popup. */
    final int behind;
    /**
     * Raised: a sheet, what opens over a screen, a small sheet, a button, a strong button, a thumb, and that of a switch
     * that is off.
     */
    final Skin card, popup, plate, raised, main, thumb, offThumb;
    /** The colours of a {@link Swatch}. */
    final Skin[] swatch;
    /**
     * Flat: the chosen one of several, a quiet button, a message, where a picture is missing, what only a press shows, and
     * what only the keys show.
     */
    final Skin chosen, faint, message, empty, bare, pane;
    /** A groove, one to type in, what fills one, and the track of a switch. */
    final Skin groove, field, fill, on, offTrack;
    final boolean contrast, motion;
    final Typeface regular, medium;
    private final int line;
    private final float unit, textScale;

    private Style(Builder b) {
        ToIntFunction<String> colour = b.colours;
        boolean night = b.night;
        contrast = b.contrast;
        motion = b.motion;
        regular = b.regular;
        medium = b.medium;
        unit = b.unit;
        textScale = b.textScale;
        ground = colour.applyAsInt(Colours.GROUND);
        ink = colour.applyAsInt(Colours.INK);
        quiet = colour.applyAsInt(Colours.INK_2);
        accent = colour.applyAsInt(Colours.ACCENT);
        onAccent = colour.applyAsInt(Colours.ON_ACCENT);
        off = colour.applyAsInt(Colours.OFF);
        well = colour.applyAsInt(Colours.WELL);
        line = contrast ? colour.applyAsInt(Colours.LINE) : 0;
        int press = colour.applyAsInt(Colours.PRESS);
        int card1 = colour.applyAsInt(Colours.CARD), card2 = colour.applyAsInt(Colours.CARD_2);
        int well2 = colour.applyAsInt(Colours.WELL_2);
        int accent1 = colour.applyAsInt(Colours.ACCENT_1), accent2 = colour.applyAsInt(Colours.ACCENT_2);
        int shadow = colour.applyAsInt(Colours.SHADOW);
        onInk = card1;
        behind = contrast ? fade(BLACK, .72f) : night ? fade(BLACK, .58f) : fade(shadow, .46f);

        int edge = fade(WHITE, night ? .075f : .95f);
        card = skin(card1, card2, press);
        popup = skin(card1, card2, 0);
        plate = skin(card1, card2, press);
        raised = skin(colour.applyAsInt(Colours.RAISED), colour.applyAsInt(Colours.RAISED_2), press);
        main = skin(accent1, accent2, accent2);
        main.focusLine = onAccent;
        offThumb = skin(WHITE, WHITE_FOOT, 0);
        thumb = night ? skin(onAccent, onAccent, 0) : offThumb;
        for (Skin s : new Skin[] {thumb, offThumb}) {
            s.unavailable = well2;
            s.unavailableLine = off;
            s.raise(0, BLACK, 1, 2, .25f, 4, 10, .25f);
            s.line = 0;
        }
        swatch = new Skin[] {skin(ground, ground, 0), skin(card1, card1, 0), skin(accent, accent, 0)};
        Skin[] small = {plate, raised, swatch[0], swatch[1], swatch[2]};
        // High contrast has a line in place of light and shadow.
        if (night && !contrast) {
            card.raise(edge, shadow, 2, 5, .35f, 12, 28, .42f);
            popup.raise(edge, shadow, 2, 5, .35f, 12, 28, .42f, 24, 70, .35f);
            for (Skin s : small) s.raise(fade(WHITE, .10f), shadow, 1, 2, .40f, 5, 12, .34f);
            main.raise(fade(WHITE, .35f), shadow, 1, 2, .40f, 6, 14, .36f);
        } else if (!contrast) {
            card.raise(edge, shadow, 1, 3, .14f, 10, 26, .17f);
            popup.raise(edge, shadow, 1, 3, .14f, 10, 26, .17f, 24, 70, .35f);
            for (Skin s : small) s.raise(edge, shadow, 1, 2, .22f, 5, 12, .16f);
            main.raise(fade(WHITE, .28f), accent2, 1, 2, .28f, 6, 14, .32f);
        }

        int soft = colour.applyAsInt(Colours.SOFT);
        chosen = skin(soft, soft, press);
        faint = skin(well2, well2, press);
        message = skin(ink, ink, 0);
        message.line = 0;
        empty = skin(soft, well2, 0);
        bare = skin(0, 0, press);
        pane = skin(0, 0, 0);
        for (Skin s : new Skin[] {bare, pane}) s.line = s.unavailable = 0;

        groove = skin(well, well2, 0);
        groove.shade = Surface.shade(shadow, contrast ? 0 : night ? GROOVE_NIGHT : GROOVE_DAY);
        field = skin(well, well2, 0);
        field.shade = groove.shade;
        field.steady = true;
        fill = skin(accent1, accent2, accent2);
        fill.unavailable = off;
        on = skin(accent2, accent1, 0);
        offTrack = skin(off, off, 0);
        for (Skin s : new Skin[] {card, plate, raised, main, chosen, faint, bare}) s.pressedShade = groove.shade;
    }

    private Skin skin(int head, int foot, int pressed) {
        Skin s = new Skin(head, foot);
        s.pressed = pressed;
        s.unavailable = well;
        s.line = line;
        s.focusLine = accent;
        return s;
    }

    public int px(float units) {
        return Math.round(units * unit);
    }

    /** Pixels that are not rounded, for text and for what is thinner than a few of them. */
    float exact(float units) {
        return units * unit;
    }

    /** How high a line of text of this size is at the chosen text size, in units. */
    public float line(float units) {
        return units * textScale * 1.2f;
    }

    /** The size of a text in pixels at the chosen text size, before {@link TextFit} holds it back. */
    float text(float units) {
        return units * unit * textScale;
    }

    /**
     * The size in pixels for words in one line: a larger text size is held back as far as they need to fit in {@code room}
     * pixels, never under normal. They are measured at each size, as they are not narrower by the same share as a smaller
     * size is. The paint keeps the last size that was measured.
     */
    float fit(Paint paint, CharSequence words, float units, float room) {
        return TextFit.size(exact(units), text(units), size -> {
            paint.setTextSize((float) size);
            return paint.measureText(words, 0, words.length()) <= room;
        });
    }

    /** A colour at a strength from 0 to 1. */
    static int fade(int colour, float strength) {
        return colour & 0xFFFFFF | Math.round(strength * 255) << 24;
    }

    /** Collects what a style is made of. Only the colours have no default. */
    public static final class Builder {
        private final ToIntFunction<String> colours;
        private float unit = 1f, textScale = 1f;
        private boolean night, contrast, motion = true;
        private Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL);
        private Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        /** @param colours gives the colour of each name in {@link Colours} */
        public Builder(ToIntFunction<String> colours) {
            this.colours = colours;
        }

        /** How many pixels one unit is. */
        public Builder unit(float pixels) {
            unit = pixels;
            return this;
        }

        /** How much larger than normal text is. Where its room is too narrow it is held back, never under normal. */
        public Builder textScale(float scale) {
            textScale = scale;
            return this;
        }

        public Builder night(boolean on) {
            night = on;
            return this;
        }

        /** High contrast: a line around every part in place of light and shadow. */
        public Builder contrast(boolean on) {
            contrast = on;
            return this;
        }

        /** Whether parts move when they are pressed or open. */
        public Builder motion(boolean on) {
            motion = on;
            return this;
        }

        public Builder fonts(Typeface regular, Typeface medium) {
            this.regular = regular;
            this.medium = medium;
            return this;
        }

        public Style build() {
            return new Style(this);
        }
    }
}
