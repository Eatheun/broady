package io.github.eatheun.broady.cards;

import io.github.eatheun.broady.ui.LayoutFile;

/**
 * What the speedometer draws in a box {@code box} units wide and high: a ring that is open at its foot, a disc inside it,
 * and on the disc the number over its unit, none of them over another. The number is smaller when its digits need it.
 * Baselines are measured down from the middle of the box. A pure rule with no Android, so it is unit-tested.
 */
final class Dial {
    /** The smallest box, and the least that is free around one on a speed card. */
    static final float LEAST = 96, EDGE = 12;
    /** The height of a digit or a capital in a text of size 1. */
    static final float CAP = 0.711f;
    /** The speed in km/h that fills the ring. */
    private static final float FULL = 140;
    /** The width of the ring's line, the size of the number and the gap under it, as parts of the box. */
    private static final float LINE = .075f, NUMBER = .36f, GAP = .065f;
    /** The least size of the unit, and its size as a part of a large box. */
    private static final float UNIT = 24, LARGE_UNIT = .1f;
    /** How far the texts may move up to keep a wide unit on a small disc, as a part of the box. */
    private static final float UP = .06f;

    /** The width of the ring's line, and the disc's size. */
    final float line, disc;
    /** The sizes of the number and the unit, and their baselines. */
    final float size, unit, numY, unitY;

    /**
     * The dial for a number {@code numW} wide and a unit {@code unitW} wide, both at size 1, with the unit {@code scale}
     * times as large as normal where there is room.
     */
    Dial(float box, float numW, float unitW, float scale) {
        boolean small = box < 140;
        line = line(box);
        disc = box * (small ? .77f : .72f);
        float r = disc / 2 - 2, y = box * (small ? .053f : .098f) + box * GAP;
        float least = Math.max(UNIT, box * LARGE_UNIT), at = least * scale;
        while (at > least && over(y, at, unitW, r) > box * UP) at = Math.max(least, at - .5f);
        unit = at;
        unitY = y + unit * CAP - Math.min(box * UP, over(y, unit, unitW, r));
        numY = unitY - unit * CAP - box * GAP;
        // The number stays on the disc with all its corners.
        float s = box * NUMBER;
        while (s > UNIT && !clear(numW * s / 2, Math.max(numY, s * CAP - numY), r)) s -= .25f;
        size = s;
    }

    /** How far a unit with its top at {@code y} reaches over the foot of the disc with its corners. */
    private static float over(float y, float unit, float unitW, float r) {
        float half = unitW * unit / 2;
        return Math.max(0, y + unit * CAP - (float) Math.sqrt(Math.max(0, r * r - half * half)));
    }

    private static boolean clear(float x, float y, float r) {
        return x * x + y * y <= r * r;
    }

    /** The width of the ring's line in a box. */
    static float line(float box) {
        return box * LINE;
    }

    /** How far the ring is filled at this speed, from 0 to 1. */
    static float filled(int kmh) {
        return Math.min(1, kmh / FULL);
    }

    /** The box on a speed card {@code w} by {@code h} units: as high as the card, less what the trip's text needs. */
    static float onSpeedCard(float w, float h, float textScale) {
        return Math.max(LEAST, Math.min(h - 2 * EDGE, w - (textScale > 1 ? 208 : 197)));
    }

    /** Where the texts start beside it. */
    static float textX(float w, float h, float textScale) {
        return EDGE + onSpeedCard(w, h, textScale) + (w > 360 ? 24 : w < 300 ? 8 : textScale > 1 ? 10 : 16);
    }

    /** The box on a drive card, whose map keeps its room. */
    static float onDriveCard(float w, float h) {
        return Math.min(h - 32, w - 388);
    }

    /** The start, the width and the height of the texts on a speed card, beside the speedometer when it is {@code shown}. */
    static float[] texts(float w, float h, float textScale, boolean shown) {
        float x = shown ? textX(w, h, textScale) : 24;
        return new float[] {x, w - x - (w < 300 ? 4 : 8), h - 2 * EDGE};
    }

    /** The start, the width and the height of the map on a drive card; without the speedometer it has the whole card. */
    static float[] map(float w, float h, boolean shown) {
        float x = LayoutFile.GAP + (shown ? onDriveCard(w, h) + LayoutFile.GAP : 0);
        return new float[] {x, w - LayoutFile.GAP - x, h - 2 * LayoutFile.GAP};
    }
}
