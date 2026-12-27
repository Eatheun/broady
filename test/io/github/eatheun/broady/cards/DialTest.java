package io.github.eatheun.broady.cards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

import io.github.eatheun.broady.texts.Letters;
import io.github.eatheun.broady.texts.Texts;

/**
 * The speedometer: at every size it is drawn, with one, two and three digits and at both text sizes, the number, the unit
 * and the ring do not touch, in every language.
 */
public class DialTest {
    /** The width of a digit in Roboto Medium, how deep a letter reaches under its line, and the unit most drivers see. */
    private static final float DIGIT = Letters.width("0", Letters.MEDIUM, 1), DESCENT = 0.244f;
    private static final float UNIT = Letters.width("km/h", Letters.REGULAR, 1);
    /** More than the largest box a card draws it in, on the largest screen. */
    private static final float MOST = 320;

    @Test public void nothingInTheDialTouches() {
        nothingTouches("", UNIT);
    }

    @Test public void nothingInTheDialTouchesTheUnitOfAnyLanguage() throws Exception {
        for (Map.Entry<String, Map<String, String>> texts : Texts.all().entrySet()) {
            for (String key : new String[] {"unit_kmh", "unit_mph"}) {
                nothingTouches(texts.getKey() + " " + key + ": ",
                        Letters.width(texts.getValue().get(key), Letters.REGULAR, 1));
            }
        }
    }

    private static void nothingTouches(String of, float unitW) {
        for (float box = Dial.LEAST; box <= MOST; box++) {
            for (float scale : new float[] {1, 1.2f}) {
                for (int digits = 1; digits <= 3; digits++) check(of, unitW, box, scale, digits);
            }
        }
    }

    private static void check(String of, float unitW, float box, float scale, int digits) {
        String where = of + digits + " digits in " + box + " at " + scale;
        Dial d = new Dial(box, digits * DIGIT, unitW, scale);
        float inside = box / 2 - d.line, half = digits * DIGIT * d.size / 2, top = d.numY - Dial.CAP * d.size;
        assertTrue(where + ": the disc is inside the ring", d.disc / 2 < inside);
        assertTrue(where + ": the number leaves the disc", Math.hypot(half, Math.max(-top, d.numY)) <= d.disc / 2);
        assertTrue(where + ": the unit is over the number", d.unitY - Dial.CAP * d.unit >= d.numY);
        assertTrue(where + ": the unit leaves the box", d.unitY + DESCENT * d.unit <= box / 2);
        assertTrue(where + ": the unit is on the ring", Math.hypot(unitW * d.unit / 2, d.unitY) <= inside);
        assertTrue(where + ": the unit is small, " + d.unit, d.unit >= TurnBox.OTHER);
        assertTrue(where + ": no driving text, " + d.size, box < 104 || d.size >= TurnBox.DRIVING);
    }

    /** On a disc with room for it, the unit most drivers see stays on that with all its letters. */
    @Test public void theUnitIsOnTheDisc() {
        for (float box = Dial.LEAST; box <= MOST; box++) {
            Dial d = new Dial(box, 2 * DIGIT, UNIT, 1);
            assertTrue("in " + box, Math.hypot(UNIT * d.unit / 2, d.unitY) <= d.disc / 2 + 0.5f);
        }
    }

    /** From 9 to 10 and from 99 to 100 only the number changes. */
    @Test public void theUnitAndTheLineOfTheNumberStayWhenTheSpeedGainsADigit() {
        for (float box = Dial.LEAST; box <= MOST; box++) {
            for (float scale : new float[] {1, 1.2f}) {
                Dial one = new Dial(box, DIGIT, UNIT, scale);
                for (int digits = 2; digits <= 3; digits++) {
                    Dial more = new Dial(box, digits * DIGIT, UNIT, scale);
                    String where = digits + " digits in " + box + " at " + scale;
                    assertEquals(where + ": the number", one.numY, more.numY, 0);
                    assertEquals(where + ": the unit", one.unitY, more.unitY, 0);
                    assertEquals(where + ": the size of the unit", one.unit, more.unit, 0);
                }
            }
        }
    }

    @Test public void theRingNeverStepsBackAsTheSpeedRises() {
        float before = 0;
        for (int kmh = 0; kmh <= 200; kmh++) {
            float now = Dial.filled(kmh);
            assertTrue(kmh + " km/h: " + now + " after " + before, now >= before && now <= 1);
            before = now;
        }
        assertEquals("full", 1, before, 0);
    }

    /** On every card the dial keeps to it, and the text beside it too. */
    @Test public void theDialAndItsTextAreOnTheCard() {
        for (float w = 264; w <= 520; w++) for (float h = 140; h <= 300; h++) for (float scale : new float[] {1, 1.2f}) {
            float box = Dial.onSpeedCard(w, h, scale), x = Dial.textX(w, h, scale);
            String where = w + "x" + h + " at " + scale;
            assertTrue(where, box >= Dial.LEAST && box + 2 * Dial.EDGE <= h);
            assertTrue(where, x >= Dial.EDGE + box + 8 && w - x >= 140);
        }
    }
}
