package io.github.eatheun.broady.cards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Safe levels: a tap anywhere on a bar changes the level by at most one step, on the Home slider and on the
 * vertical track in the level dialog, and a drag starts from the level at the press. The bars only run the
 * effects; the rules are tested here without Android.
 */
public class LevelStepsTest {

    private static final float DELTA = 1e-6f;

    /** One step is a twentieth of the level, the same step a screen reader moves. */
    @Test public void oneStepIsATwentieth() {
        assertEquals(0.05f, LevelSteps.STEP, DELTA);
    }

    /** A tap at the far right of the horizontal bar rises by one step, not to the top. */
    @Test public void horizontalTapAtTheFarRightRisesByOneStep() {
        assertEquals(0.55f, LevelSteps.tap(0.5f, 1f, LevelSteps.STEP), DELTA);
    }

    /** A tap at the far left of the horizontal bar falls by one step, not to the bottom. */
    @Test public void horizontalTapAtTheFarLeftFallsByOneStep() {
        assertEquals(0.45f, LevelSteps.tap(0.5f, 0f, LevelSteps.STEP), DELTA);
    }

    /** A tap just past the current level still moves by one whole step, in either direction. */
    @Test public void horizontalTapJustPastTheCurrentLevelMovesOneStep() {
        assertEquals(0.55f, LevelSteps.tap(0.5f, 0.51f, LevelSteps.STEP), DELTA);
        assertEquals(0.45f, LevelSteps.tap(0.5f, 0.49f, LevelSteps.STEP), DELTA);
    }

    /** A tap on the current level changes nothing. */
    @Test public void horizontalTapOnTheCurrentLevelChangesNothing() {
        assertEquals(0.5f, LevelSteps.tap(0.5f, 0.5f, LevelSteps.STEP), DELTA);
    }

    /** A tap anywhere on the horizontal bar changes the level by at most one step. */
    @Test public void horizontalTapAnywhereChangesByAtMostOneStep() {
        for (int i = 0; i <= 10; i++) {
            float current = i / 10f;
            for (int j = 0; j <= 20; j++) {
                float fraction = j / 20f;
                float after = LevelSteps.tap(current, fraction, LevelSteps.STEP);
                assertTrue("tap at " + fraction + " from " + current + " moved to " + after,
                        Math.abs(after - current) <= LevelSteps.STEP + DELTA);
                assertTrue("tap at " + fraction + " from " + current + " left the 0..1 range: " + after,
                        after >= 0f && after <= 1f);
            }
        }
    }

    /** A tap at the top of the vertical track rises by one step, not to the top. */
    @Test public void verticalTapAtTheTopRisesByOneStep() {
        assertEquals(0.55f, LevelSteps.tapVertical(0.5f, 0f, LevelSteps.STEP), DELTA);
    }

    /** A tap at the bottom of the vertical track falls by one step, not to the bottom. */
    @Test public void verticalTapAtTheBottomFallsByOneStep() {
        assertEquals(0.45f, LevelSteps.tapVertical(0.5f, 1f, LevelSteps.STEP), DELTA);
    }

    /** A tap above the current knob on the vertical track rises one step; below it, one step down. */
    @Test public void verticalTapAboveAndBelowTheCurrentLevelMovesOneStep() {
        // The knob at 0.5 sits at y fraction 0.5: above it is a smaller y fraction.
        assertEquals(0.55f, LevelSteps.tapVertical(0.5f, 0.49f, LevelSteps.STEP), DELTA);
        assertEquals(0.45f, LevelSteps.tapVertical(0.5f, 0.51f, LevelSteps.STEP), DELTA);
        assertEquals(0.5f, LevelSteps.tapVertical(0.5f, 0.5f, LevelSteps.STEP), DELTA);
    }

    /** A tap anywhere on the vertical track changes the level by at most one step. */
    @Test public void verticalTapAnywhereChangesByAtMostOneStep() {
        for (int i = 0; i <= 10; i++) {
            float current = i / 10f;
            for (int j = 0; j <= 20; j++) {
                float yFraction = j / 20f;
                float after = LevelSteps.tapVertical(current, yFraction, LevelSteps.STEP);
                assertTrue("tap at y " + yFraction + " from " + current + " moved to " + after,
                        Math.abs(after - current) <= LevelSteps.STEP + DELTA);
                assertTrue("tap at y " + yFraction + " from " + current + " left the 0..1 range: " + after,
                        after >= 0f && after <= 1f);
            }
        }
    }

    /** The shell's minus and plus are taps at the ends: from any level with room for it, exactly one step each. */
    @Test public void aTapAtAnEndIsOneWholeStepFromAnyLevel() {
        for (int i = 1; i <= 19; i++) {
            float current = i / 20f;
            assertEquals("plus from " + current, (i + 1) / 20f, LevelSteps.tap(current, 1f, LevelSteps.STEP), DELTA);
            assertEquals("minus from " + current, (i - 1) / 20f, LevelSteps.tap(current, 0f, LevelSteps.STEP), DELTA);
        }
    }

    /**
     * A step is whole levels of the unit, a twentieth of its range to the nearest one and never none: 2 of the 40 a NWD
     * unit starts with, 1 of the 15 of Android's media volume, and 1 on a unit with few.
     */
    @Test public void aStepIsWholeLevelsAndAtLeastOne() {
        int[][] levels = {{1, 1}, {7, 1}, {9, 1}, {10, 1}, {15, 1}, {30, 2}, {40, 2}, {100, 5}, {255, 13}};
        for (int[] l : levels) assertEquals(l[0] + " levels", l[1] / (float) l[0], LevelSteps.step(l[0]), DELTA);
    }

    /** Taps at the ends stay inside the level range instead of stepping past it. */
    @Test public void tapsAtTheEndsStayInsideTheRange() {
        assertEquals(1f, LevelSteps.tap(1f, 1f, LevelSteps.STEP), DELTA);
        assertEquals(1f, LevelSteps.tap(0.98f, 1f, LevelSteps.STEP), DELTA);
        assertEquals(0f, LevelSteps.tap(0f, 0f, LevelSteps.STEP), DELTA);
        assertEquals(0f, LevelSteps.tap(0.02f, 0f, LevelSteps.STEP), DELTA);
        assertEquals(1f, LevelSteps.tapVertical(1f, 0f, LevelSteps.STEP), DELTA);
        assertEquals(0f, LevelSteps.tapVertical(0f, 1f, LevelSteps.STEP), DELTA);
    }

    /** Pressing the horizontal bar and not moving leaves the level where it was. */
    @Test public void horizontalDragFromThePressDoesNotJump() {
        assertEquals(0.5f, LevelSteps.drag(0.5f, 0.9f, 0.9f), DELTA);
    }

    /** A horizontal drag follows the finger's movement from the press, not its absolute position. */
    @Test public void horizontalDragFollowsTheMovementFromThePress() {
        assertEquals(0.7f, LevelSteps.drag(0.5f, 0.5f, 0.7f), DELTA);
        assertEquals(0.4f, LevelSteps.drag(0.5f, 0.5f, 0.4f), DELTA);
        // Pressed far to the right of the level, a small drag to the left still lowers the level from 0.5.
        assertEquals(0.45f, LevelSteps.drag(0.5f, 0.9f, 0.85f), DELTA);
    }

    /** A drag on the vertical track follows the finger up and down from the press. */
    @Test public void verticalDragFollowsTheMovementFromThePress() {
        assertEquals(0.5f, LevelSteps.dragVertical(0.5f, 0.2f, 0.2f), DELTA);
        // Dragging up (smaller y fraction) raises the level.
        assertEquals(0.7f, LevelSteps.dragVertical(0.5f, 0.5f, 0.3f), DELTA);
        // Dragging down (larger y fraction) lowers the level.
        assertEquals(0.4f, LevelSteps.dragVertical(0.5f, 0.5f, 0.6f), DELTA);
    }

    /**
     * A finger that wobbles within the touch slop while tapping is still a tap, in either direction, and so moves
     * the level by at most one step: any movement at all counting as a drag would turn real taps into no change.
     */
    @Test public void aPressWithinTheSlopIsStillATap() {
        assertFalse(LevelSteps.isDrag(100f, 100f, 8f));
        assertFalse(LevelSteps.isDrag(100f, 101f, 8f));
        assertFalse(LevelSteps.isDrag(100f, 99f, 8f));
        assertFalse(LevelSteps.isDrag(100f, 108f, 8f));
        assertFalse(LevelSteps.isDrag(100f, 92f, 8f));
    }

    /** A finger that moves past the touch slop, in either direction along the bar, is a drag. */
    @Test public void aPressPastTheSlopIsADrag() {
        assertTrue(LevelSteps.isDrag(100f, 108.5f, 8f));
        assertTrue(LevelSteps.isDrag(100f, 91.5f, 8f));
        assertTrue(LevelSteps.isDrag(100f, 160f, 8f));
    }

    /** A drag stays inside the level range. */
    @Test public void dragsStayInsideTheRange() {
        assertEquals(1f, LevelSteps.drag(0.9f, 0.5f, 1f), DELTA);
        assertEquals(0f, LevelSteps.drag(0.1f, 0.5f, 0f), DELTA);
        assertEquals(1f, LevelSteps.dragVertical(0.9f, 0.5f, 0f), DELTA);
        assertEquals(0f, LevelSteps.dragVertical(0.1f, 0.5f, 1f), DELTA);
    }
}
