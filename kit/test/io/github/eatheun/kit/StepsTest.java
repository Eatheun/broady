package io.github.eatheun.kit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Safe levels: a tap anywhere on a bar changes the level by at most one step, and a drag starts from the level at the press. */
public class StepsTest {

    private static final float DELTA = 1e-6f;

    /** One step is a twentieth of the level, the same step a screen reader moves. */
    @Test public void oneStepIsATwentieth() {
        assertEquals(0.05f, Steps.STEP, DELTA);
    }

    /** A tap at the far right of the bar rises by one step, not to the top. */
    @Test public void tapAtTheFarRightRisesByOneStep() {
        assertEquals(0.55f, Steps.tap(0.5f, 1f, Steps.STEP), DELTA);
    }

    /** A tap at the far left of the bar falls by one step, not to the bottom. */
    @Test public void tapAtTheFarLeftFallsByOneStep() {
        assertEquals(0.45f, Steps.tap(0.5f, 0f, Steps.STEP), DELTA);
    }

    /** A tap just past the current level still moves by one whole step, in either direction. */
    @Test public void tapJustPastTheCurrentLevelMovesOneStep() {
        assertEquals(0.55f, Steps.tap(0.5f, 0.51f, Steps.STEP), DELTA);
        assertEquals(0.45f, Steps.tap(0.5f, 0.49f, Steps.STEP), DELTA);
    }

    /** A tap on the current level changes nothing. */
    @Test public void tapOnTheCurrentLevelChangesNothing() {
        assertEquals(0.5f, Steps.tap(0.5f, 0.5f, Steps.STEP), DELTA);
    }

    /** A tap anywhere on the bar changes the level by at most one step. */
    @Test public void tapAnywhereChangesByAtMostOneStep() {
        for (int i = 0; i <= 10; i++) {
            float current = i / 10f;
            for (int j = 0; j <= 20; j++) {
                float fraction = j / 20f;
                float after = Steps.tap(current, fraction, Steps.STEP);
                assertTrue("tap at " + fraction + " from " + current + " moved to " + after,
                        Math.abs(after - current) <= Steps.STEP + DELTA);
                assertTrue("tap at " + fraction + " from " + current + " left the 0..1 range: " + after,
                        after >= 0f && after <= 1f);
            }
        }
    }

    /** The shell's minus and plus are taps at the ends: from any level with room for it, exactly one step each. */
    @Test public void aTapAtAnEndIsOneWholeStepFromAnyLevel() {
        for (int i = 1; i <= 19; i++) {
            float current = i / 20f;
            assertEquals("plus from " + current, (i + 1) / 20f, Steps.tap(current, 1f, Steps.STEP), DELTA);
            assertEquals("minus from " + current, (i - 1) / 20f, Steps.tap(current, 0f, Steps.STEP), DELTA);
        }
    }

    /**
     * A step is whole levels of the unit, a twentieth of its range to the nearest one and never none: 2 of the 40 a NWD
     * unit starts with, 1 of the 15 of Android's media volume, and 1 on a unit with few.
     */
    @Test public void aStepIsWholeLevelsAndAtLeastOne() {
        int[][] levels = {{1, 1}, {7, 1}, {9, 1}, {10, 1}, {15, 1}, {30, 2}, {40, 2}, {100, 5}, {255, 13}};
        for (int[] l : levels) assertEquals(l[0] + " levels", l[1] / (float) l[0], Steps.step(l[0]), DELTA);
    }

    /** Taps at the ends stay inside the level range instead of stepping past it. */
    @Test public void tapsAtTheEndsStayInsideTheRange() {
        assertEquals(1f, Steps.tap(1f, 1f, Steps.STEP), DELTA);
        assertEquals(1f, Steps.tap(0.98f, 1f, Steps.STEP), DELTA);
        assertEquals(0f, Steps.tap(0f, 0f, Steps.STEP), DELTA);
        assertEquals(0f, Steps.tap(0.02f, 0f, Steps.STEP), DELTA);
    }

    /** Pressing the bar and not moving leaves the level where it was. */
    @Test public void dragFromThePressDoesNotJump() {
        assertEquals(0.5f, Steps.drag(0.5f, 0.9f, 0.9f), DELTA);
    }

    /** A drag follows the finger's movement from the press, not its absolute position. */
    @Test public void dragFollowsTheMovementFromThePress() {
        assertEquals(0.7f, Steps.drag(0.5f, 0.5f, 0.7f), DELTA);
        assertEquals(0.4f, Steps.drag(0.5f, 0.5f, 0.4f), DELTA);
        // Pressed far to the right of the level, a small drag to the left still lowers the level from 0.5.
        assertEquals(0.45f, Steps.drag(0.5f, 0.9f, 0.85f), DELTA);
    }

    /**
     * A finger that wobbles within the touch slop while tapping is still a tap, in either direction, and so moves
     * the level by at most one step: any movement at all counting as a drag would turn real taps into no change.
     */
    @Test public void aPressWithinTheSlopIsStillATap() {
        assertFalse(Steps.isDrag(100f, 100f, 8f));
        assertFalse(Steps.isDrag(100f, 101f, 8f));
        assertFalse(Steps.isDrag(100f, 99f, 8f));
        assertFalse(Steps.isDrag(100f, 108f, 8f));
        assertFalse(Steps.isDrag(100f, 92f, 8f));
    }

    /** A finger that moves past the touch slop, in either direction along the bar, is a drag. */
    @Test public void aPressPastTheSlopIsADrag() {
        assertTrue(Steps.isDrag(100f, 108.5f, 8f));
        assertTrue(Steps.isDrag(100f, 91.5f, 8f));
        assertTrue(Steps.isDrag(100f, 160f, 8f));
    }

    /** A drag stays inside the level range. */
    @Test public void dragsStayInsideTheRange() {
        assertEquals(1f, Steps.drag(0.9f, 0.5f, 1f), DELTA);
        assertEquals(0f, Steps.drag(0.1f, 0.5f, 0f), DELTA);
    }

    /** A dragged thumb stays under the finger: its middle runs from half a thumb inside one end to half inside the other. */
    @Test public void thePlaceOfAFingerFollowsTheMiddleOfTheThumb() {
        assertEquals(0f, Steps.place(58, 440, 116), DELTA);
        assertEquals(1f, Steps.place(382, 440, 116), DELTA);
        assertEquals(0.5f, Steps.place(220, 440, 116), DELTA);
        // From the very end of the bar the first pixels of a drag count too.
        float from = Steps.place(440, 440, 116), now = Steps.place(440 - 32.4f, 440, 116);
        assertEquals(0.9f, Steps.drag(1f, from, now), DELTA);
    }

    /** The fill ends where the thumb does, from a thumb's length when there is no level to the whole bar. */
    @Test public void theFillGoesFromOneThumbToTheWholeBar() {
        assertEquals(52, Steps.filled(0f, 236, 52, 52));
        assertEquals(144, Steps.filled(0.5f, 236, 52, 52));
        assertEquals(236, Steps.filled(1f, 236, 52, 52));
    }

    /** A dragged thumb is longer than one at rest. It stays inside its bar at every level, the lowest ones too. */
    @Test public void aLongerThumbStaysInsideTheBar() {
        int gap = 4, wide = 52;
        for (int percent = 0; percent <= 100; percent++) {
            int filled = Steps.filled(percent / 100f, 236, 52, wide + 2 * gap), start = filled - gap - wide;
            assertTrue("starts at " + start + " at " + percent + "%", start >= gap);
            assertTrue("ends at " + filled + " at " + percent + "%", filled <= 236);
        }
        assertEquals("above that it changes nothing", 144, Steps.filled(0.5f, 236, 52, wide + 2 * gap));
    }

    /** A bar no longer than its thumb has nowhere to go, and does not divide by nothing. */
    @Test public void aBarAsLongAsItsThumbIsSafe() {
        assertEquals(0f, Steps.place(58, 116, 116), DELTA);
    }
}
