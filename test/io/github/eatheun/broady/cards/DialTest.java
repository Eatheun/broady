package io.github.eatheun.broady.cards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The speedometer: at every size it is drawn, with one, two and three digits and at both text sizes, the number, the unit
 * and the ring do not touch. The widths are those of Roboto Bold's digits and of "km/h" in Roboto Medium, as wide as
 * any unit Broady shows.
 */
public class DialTest {
    private static final float DIGIT = 0.575f, UNIT = 2.33f, CAP = 0.711f;

    @Test public void nothingInTheDialTouches() {
        // The drive card's box, then the speed card's in Solid at 1280x720, 1280x672 and 1024x600, and the least one.
        float[] boxes = {164, Dial.box(300, 187), Dial.box(300, 171), Dial.box(320, 147), Dial.box(518, 186), Dial.box(264, 140)};
        for (float box : boxes) {
            for (float scale : new float[] {1, 1.2f}) {
                for (int digits = 1; digits <= 3; digits++) check(box, scale, digits);
            }
        }
    }

    private static void check(float box, float scale, int digits) {
        String where = digits + " digits in " + box + " at " + scale;
        float unit = 24 * scale;
        Dial d = new Dial(box, 62 * scale, digits * DIGIT, UNIT * unit, unit);
        float inside = d.r - Dial.LINE / 2, half = digits * DIGIT * d.size / 2, top = d.numY - CAP * d.size;
        assertTrue(where + ": the ring is in the box", d.r + Dial.LINE / 2 <= box / 2);
        assertTrue(where + ": the number is over the ring", Math.hypot(half, Math.max(-top, d.numY)) <= inside);
        assertTrue(where + ": the unit is over the number", d.unitY - CAP * unit >= d.numY);
        assertTrue(where + ": the unit leaves the box", d.unitY + 0.244f * unit <= box / 2 + 0.01f);
        double end = Math.toRadians(180 - d.start);
        assertTrue(where + ": the ring ends on the unit", d.r * Math.cos(end) - Dial.LINE / 2 >= UNIT * unit / 2
                || d.r * Math.sin(end) + Dial.LINE / 2 <= d.unitY - CAP * unit);
        assertTrue(where + ": driving text, " + d.size, box < 110 || d.size >= TurnBox.DRIVING);
        assertEquals(where + ": the gap is in the middle", 540, 2 * d.start + d.sweep, 0.01);
    }

    /** The drive card's dial is as it was. */
    @Test public void theLargeDialHasAQuarterLeftOpen() {
        Dial d = new Dial(164, 62, 2 * DIGIT, UNIT * 24, 24);
        assertEquals(135, d.start, 0.01);
        assertEquals(270, d.sweep, 0.01);
        assertEquals(62, d.size, 0);
    }
}
