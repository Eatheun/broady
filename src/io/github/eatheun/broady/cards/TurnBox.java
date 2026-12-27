package io.github.eatheun.broady.cards;

/**
 * Where the next turn's plate and texts go in a box of a size, in units: the plate with the arrow, the distance beside it,
 * and the instruction beside it too, under the distance, or {@code over}, across the whole width under both. Driving text is
 * {@link #DRIVING} units or more; only a box too low for two lines of that shows the instruction smaller, so its street
 * name still shows. Also where the car goes on a map that has such a box on it. A pure rule with no Android, so it is
 * unit-tested.
 */
final class TurnBox {
    /** The size of driving text, of the distance where there is room, and of all other text. */
    static final float DRIVING = 32, FAR = 40, OTHER = 24;
    /** What two lines of driving and of other text take, in whole pixels. */
    static final float TWO = 76;
    private static final float TWO_SMALL = 57;
    /** The least plate, and the gap over an instruction that is under it. */
    private static final float LEAST = 42, UNDER = 8;
    /** Where the box on a drive card's map starts, and the most it is wide. */
    static final float AT = 8;
    private static final float WIDEST = 300;
    /** A drive card's map lower than this has a small box and a low trip line. */
    private static final float LOW = 230;
    /** What is free under the trip line, where the provider's credit goes, and the room the car needs beside the box. */
    static final float FOOT = 16, CAR = 52;

    /** The free edge at the sides of the trip line, and the pin before its text and the gap after that. */
    static final float TRIP_EDGE = 12, PIN = 26, PIN_GAP = 8;

    /** The size of the box, and whether the instruction is across the whole width, under the plate and the distance. */
    final float w, h;
    final boolean over;
    /** The free edge at its sides, the size of the plate, and the start and the width of the texts. */
    final float side, plate, bigX, bigW, textX, textW;

    private TurnBox(float w, float h, boolean over, float side, float plate, float gap) {
        this.w = w;
        this.h = h;
        this.over = over;
        this.side = side;
        this.plate = plate;
        bigX = side + plate + gap;
        bigW = w - bigX - side;
        textX = over ? side : bigX;
        textW = w - side - textX;
    }

    /** The ways to fill a turn card, the best one first. */
    static TurnBox[] card(float w, float h) {
        boolean high = h > 160;
        float side = high ? 24 : 16;
        return new TurnBox[] {new TurnBox(w, h, false, side, high ? 88 : 76, high ? 20 : 16), over(w, h, side)};
    }

    /** The same for the box on a drive card's map, which is {@code mapW} by {@code mapH}. */
    static TurnBox[] onMap(float mapW, float mapH) {
        float w = Math.min(WIDEST, mapW - AT - CAR), h = tripY(mapH) - 2 - AT;
        TurnBox over = over(w, mapH > LOW ? h - 6 : h, 12);
        return mapH > LOW ? new TurnBox[] {over} : new TurnBox[] {new TurnBox(w, h, false, 12, 52, 10), over};
    }

    /** The instruction under the plate, which is as large as two lines of driving text leave it. */
    private static TurnBox over(float w, float h, float side) {
        float two = h >= LEAST + TWO ? TWO : TWO_SMALL;
        return new TurnBox(w, h, true, side, Math.max(32, Math.min(56, h - two)), 12);
    }

    /** The height left for the instruction when the line of the distance is {@code line} high. */
    float under(float line) {
        return h - (over ? Math.max(plate, line) : line);
    }

    /**
     * The tops of the plate, of the distance and of the instruction, and the least height of the box that holds them, for
     * lines of these heights: all of it is in the middle of a box {@code h} high.
     */
    float[] tops(float h, float line, float text) {
        float head = over ? Math.max(plate, line) : line;
        float free = Math.max(0, h - head - text), gap = over ? Math.min(UNDER, free / 3) : 0;
        float top = (free - gap) / 2, all = Math.max(over ? 0 : plate, head + gap + text);
        // A box with height to spare ends a little higher, clear of the trip line under it.
        float edge = Math.min(12, Math.max(top - 2, Math.min(top, 4)));
        return new float[] {over ? top + (head - plate) / 2 : (h - plate) / 2, top + (over ? (head - line) / 2 : 0),
            top + head + gap, Math.min(h, all + 2 * edge)};
    }

    /** The height of the trip line on a map {@code mapH} units high, and its top. */
    static float tripH(float mapH) {
        return mapH > LOW ? 52 : 48;
    }

    static float tripY(float mapH) {
        return mapH - FOOT - tripH(mapH);
    }

    /** The room for its text on a map {@code mapW} units wide. */
    static float tripW(float mapW) {
        return mapW - 2 * (AT + TRIP_EDGE) - PIN - PIN_GAP;
    }

    /**
     * On a speed card without a trip, whose texts have {@code w} by {@code h} units: the width and the height for the text
     * with the pin, and for the one under it. Each has two lines, as far as the card has the height.
     */
    static float[][] idle(float w, float h) {
        float half = Math.max(58, h / 2 - PIN_GAP);
        return new float[][] {{w - PIN - PIN_GAP, half}, {w, h - half - PIN_GAP}};
    }

    /**
     * The car's place on a drive card's map, from the start edge and the top, over the trip line: beside the box while a
     * turn is on it, else a little after the middle.
     */
    static float[] car(float mapW, float mapH, boolean turn) {
        return turn ? new float[] {mapW - CAR / 2, mapH / 2} : new float[] {mapW * .58f, mapH * .42f};
    }
}
