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
    /** The speed in km/h that fills the ring. */
    private static final float FULL = 140;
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
        if (box >= LARGE) {
            size = Math.min(most, 110 / numW);
            numY = 18;
            unitY = 48;
        } else {
            // The unit goes under the largest number there is room for, however large this one is. The number is
            // centred, so its corners are what reaches the ring.
            float tallest = Math.min(most, (box / 2 - (CAP + DESCENT) * unit - 2) / (CAP / 2));
            unitY = Math.min(tallest * CAP / 2 + 6 + CAP * unit, box / 2 - DESCENT * unit);
            size = Math.min(tallest, inside / (float) Math.hypot(numW / 2, CAP / 2));
            numY = size * CAP / 2;
        }
        // The gap at the bottom is a quarter of the ring, and wider when the ends would touch the unit.
        double end = Math.PI / 4;
        if (r * Math.cos(end) - LINE / 2 < unitW / 2 + 2) {
            end = Math.min(end, Math.asin(Math.max(0, (unitY - CAP * unit - LINE / 2 - 2) / r)));
        }
        float below = (float) Math.toDegrees(end);
        start = 180 - below;
        sweep = 180 + 2 * below;
    }

    /** How far round from {@link #start} the ring is filled at this speed, in degrees. */
    float filled(int kmh) {
        return sweep * Math.min(1, kmh / FULL);
    }

    /** The box for the dial on a speed card {@code w} by {@code h} units: as large as leaves the trip its room. */
    static float box(float w, float h) {
        return Math.max(96, Math.min(164, Math.min(h - 24, w - 182)));
    }
}
