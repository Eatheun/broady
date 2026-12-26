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
    /** The boxes the cards draw it in: from the least speed card's to the drive card's. */
    private static final float LEAST = Dial.box(264, 140), MOST = 164;

    @Test public void nothingInTheDialTouches() {
        for (float box = LEAST; box <= MOST; box++) {
            for (float scale : new float[] {1, 1.2f}) {
                for (int digits = 1; digits <= 3; digits++) check(box, scale, digits);
            }
        }
    }

    private static void check(float box, float scale, int digits) {
        String where = digits + " digits in " + box + " at " + scale;
        float unit = 24 * scale;
        Dial d = dial(box, scale, digits);
        float inside = d.r - Dial.LINE / 2, half = digits * DIGIT * d.size / 2, top = d.numY - CAP * d.size;
        assertTrue(where + ": the ring is in the box", d.r + Dial.LINE / 2 <= box / 2);
        assertTrue(where + ": the number is over the ring", Math.hypot(half, Math.max(-top, d.numY)) <= inside);
        assertTrue(where + ": the unit is over the number", d.unitY - CAP * unit >= d.numY);
        assertTrue(where + ": the unit leaves the box", d.unitY + 0.244f * unit <= box / 2 + 0.01f);
        double end = Math.toRadians(180 - d.start);
        assertTrue(where + ": the ring ends on the unit", d.r * Math.cos(end) - Dial.LINE / 2 >= UNIT * unit / 2
                || d.r * Math.sin(end) + Dial.LINE / 2 <= d.unitY - CAP * unit);
        assertTrue(where + ": driving text, " + d.size, box < 100 || d.size >= TurnBox.DRIVING);
        assertEquals(where + ": the gap is in the middle", 540, 2 * d.start + d.sweep, 0.01);
    }

    private static Dial dial(float box, float scale, int digits) {
        return new Dial(box, 62 * scale, digits * DIGIT, UNIT * 24 * scale, 24 * scale);
    }

    /** From 9 to 10 and from 99 to 100 only the number changes. */
    @Test public void theRingAndTheUnitStayWhenTheSpeedGainsADigit() {
        for (float box = LEAST; box <= MOST; box++) {
            for (float scale : new float[] {1, 1.2f}) {
                for (int speed : new int[] {9, 99}) {
                    String where = speed + " to " + (speed + 1) + " in " + box + " at " + scale;
                    int digits = String.valueOf(speed).length();
                    Dial before = dial(box, scale, digits), after = dial(box, scale, digits + 1);
                    assertEquals(where + ": the start of the ring", before.start, after.start, 0);
                    assertEquals(where + ": the length of the ring", before.sweep, after.sweep, 0);
                    assertEquals(where + ": the unit", before.unitY, after.unitY, 0);
                }
            }
        }
    }

    @Test public void theFilledArcNeverStepsBackAsTheSpeedRises() {
        for (float box = LEAST; box <= MOST; box++) {
            for (float scale : new float[] {1, 1.2f}) {
                for (float shown : new float[] {1, 0.621371f}) {
                    float end = 0;
                    for (int kmh = 0; kmh <= 200; kmh++) {
                        Dial d = dial(box, scale, String.valueOf(Math.round(kmh * shown)).length());
                        float now = d.start + d.filled(kmh);
                        String where = kmh + " km/h in " + box + " at " + scale;
                        assertTrue(where + ": the arc ends at " + now + " after " + end, now >= end);
                        assertTrue(where + ": past the end of the ring", now <= d.start + d.sweep);
                        end = now;
                    }
                }
            }
        }
    }

    /** The drive card's dial is as it was. */
    @Test public void theLargeDialHasAQuarterLeftOpen() {
        Dial d = new Dial(164, 62, 2 * DIGIT, UNIT * 24, 24);
        assertEquals(135, d.start, 0.01);
        assertEquals(270, d.sweep, 0.01);
        assertEquals(62, d.size, 0);
    }
}
