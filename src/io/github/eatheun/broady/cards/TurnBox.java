package io.github.eatheun.broady.cards;

/**
 * Where the next turn's arrow and texts sit in a box {@code w} by {@code h} units: the arrow with the distance beside
 * it on top, and the instruction under them across the whole width. Driving text is {@link #DRIVING} units; only a box
 * too low for two lines of that shows the instruction smaller, so its street name still shows. Also where the car goes
 * on a map that has such a box on it. A pure rule with no Android, so it is unit-tested.
 */
final class TurnBox {
    /** The size of driving text, and of all other text; and the height two lines of each take. */
    static final float DRIVING = 32, OTHER = 24;
    private static final float TWO_DRIVING = 76, TWO_OTHER = 57;
    /** The start of the arrow, the gap after it, and the least and the most room it gets. */
    private static final float X = 14, GAP = 10, LEAST = 42, MOST = 56;
    /** Where the drive card's box starts on its map, and its largest size. */
    static final float AT = 12, W = 300, H = 170;
    /** The drive card's trip line: its height, and how far its top is from the foot of the map. */
    static final float TRIP_H = 48, TRIP_UP = TRIP_H + 12;
    /** The room the car and the circle around it need on the map. */
    static final float CAR = 48;

    /** The top of the arrow and the distance, and the size of the arrow, which the distance is as high as. */
    final float y, arrow;
    /** The start and the width of the distance, and of the instruction. */
    final float bigX, bigW, textX, textW;
    /** The top, the height and the text size of the instruction. */
    final float textY, textH, size;
    /** The height of a text that stands alone beside the arrow. */
    final float allH;

    TurnBox(float w, float h) {
        size = h >= LEAST + TWO_DRIVING ? DRIVING : OTHER;
        float two = size == DRIVING ? TWO_DRIVING : TWO_OTHER, spare = h - LEAST - two;
        y = Math.max(0, Math.min(8, spare / 2));
        arrow = Math.min(MOST, h - two - 2 * y);
        bigX = X + arrow + GAP;
        bigW = w - bigX - X;
        textX = X;
        textW = w - 2 * X;
        textY = y + arrow;
        textH = h - y - textY;
        allH = h - 2 * y;
    }

    /**
     * The top and the height of the distance when its line is {@code line} units high; the instruction starts at its
     * foot. Tall letters, which make a line higher than the arrow, take the margin over it too, and more if they need it.
     */
    float[] big(float line) {
        return line <= arrow ? new float[] {y, arrow} : new float[] {0, Math.max(line, textY)};
    }

    /** The height of the trip line's box for a line {@code line} units high: tall letters take the room under it. */
    static float tripH(float line) {
        return Math.max(TRIP_H, Math.min(TRIP_UP, line));
    }

    /** The width of the box on a drive card's map {@code mapW} units wide: it leaves room for the car beside it. */
    static float width(float mapW) {
        return Math.min(W, mapW - AT - CAR - 8);
    }

    /** The height of the box on a drive card's map {@code mapH} units high: it ends over the trip line. */
    static float height(float mapH) {
        return Math.min(H, mapH - TRIP_UP - AT - 4);
    }

    /**
     * The car's place on a drive card's map while the box and the trip line are on it, from the start edge and the top:
     * the middle of what they leave free, beside the box or between it and the trip line, whichever is roomier.
     */
    static float[] car(float mapW, float mapH) {
        float right = AT + width(mapW), bottom = AT + height(mapH), trip = mapH - TRIP_UP;
        return mapW - right >= trip - bottom ? new float[] {(right + mapW) / 2, trip / 2}
                : new float[] {mapW / 2, (bottom + trip) / 2};
    }
}
