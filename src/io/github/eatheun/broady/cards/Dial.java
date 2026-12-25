package io.github.eatheun.broady.cards;

/**
 * What the speedometer draws in a box {@code box} units wide and high: the ring, the number inside it and the unit in
 * the ring's gap, none of them over another. In a small box the number stands in the middle, and is smaller when its
 * digits need it. Baselines are measured down from the middle of the box. A pure rule with no Android, so it is
 * unit-tested.
 */
final class Dial {
    /** The width of the ring's line, and the least box the large dial fits. */
    static final float LINE = 12, LARGE = 160;
    /** The height of a digit or a capital, and the depth under the baseline, of a text of size 1. */
    private static final float CAP = 0.711f, DESCENT = 0.244f;

    /** The radius of the ring; where it starts, in degrees clockwise from the right, and how far it goes round. */
    final float r, start, sweep;
    /** The size of the number, its baseline and that of the unit. */
    final float size, numY, unitY;

    /**
     * The dial for a number {@code numW} wide at size 1, at most {@code most} in size, and a unit {@code unitW} wide
     * of size {@code unit}.
     */
    Dial(float box, float most, float numW, float unitW, float unit) {
        r = box / 2 - LINE;
        float inside = r - LINE / 2 - 2;
        boolean large = box >= LARGE;
        float s = large ? Math.min(most, 110 / numW) : most, y = 18, u = 48;
        if (!large) {
            // The number is centred, so its corners are what reaches the ring, and the unit goes under it.
            s = Math.min(s, inside / (float) Math.hypot(numW / 2, CAP / 2));
            s = Math.min(s, (box / 2 - (CAP + DESCENT) * unit - 2) / (CAP / 2));
            y = s * CAP / 2;
            u = Math.min(y + 6 + CAP * unit, box / 2 - DESCENT * unit);
        }
        size = s;
        numY = y;
        unitY = u;
        // The gap at the bottom is a quarter of the ring, and wider when the ends would touch the unit.
        double end = Math.PI / 4;
        if (r * Math.cos(end) - LINE / 2 < unitW / 2 + 2) {
            end = Math.min(end, Math.asin(Math.max(0, (u - CAP * unit - LINE / 2 - 2) / r)));
        }
        float below = (float) Math.toDegrees(end);
        start = 180 - below;
        sweep = 180 + 2 * below;
    }

    /** The box for the dial on a speed card {@code w} by {@code h} units: as large as leaves the trip its room. */
    static float box(float w, float h) {
        return Math.max(96, Math.min(164, Math.min(h - 24, w - 182)));
    }
}
