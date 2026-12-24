package io.github.eatheun.broady.units;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.github.eatheun.broady.cards.LevelSteps;

/**
 * The MCU volume steps. NwdUnit only runs their effects; the order and the decisions are tested here without Android.
 */
public class VolumeStepsTest {

    /** The "via" value stored in the user preferences, so its number must not change. */
    private static final int UNKNOWN = 0, KEY = 1, ADJUST = 2;

    /** Before the upper limit has ever been learned, the slider uses a maximum of 40. */
    @Test public void defaultMaximumIsForty() {
        assertEquals(40, VolumeSteps.mcuMax(VolumeSteps.DEFAULT_MAX, 0));
    }

    /** mcuMax: the stored maximum, but never below the current MCU value (and at least 1). */
    @Test public void maxNeverDropsBelowCurrentOrOne() {
        assertEquals(40, VolumeSteps.mcuMax(40, 0));
        assertEquals(55, VolumeSteps.mcuMax(40, 55));
        assertEquals(10, VolumeSteps.mcuMax(10, 5));
        assertEquals(1, VolumeSteps.mcuMax(0, 0));
        assertEquals(1, VolumeSteps.mcuMax(-5, -5));
    }

    /** With no target nothing is sent. */
    @Test public void noTargetSendsNothing() {
        VolumeSteps s = new VolumeSteps();
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, s.action);
    }

    /** The target is reached or the MCU has not been read: stop. */
    @Test public void stopsAtTargetAndWhenMcuIsUnreadable() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(20, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, s.action);

        VolumeSteps t = new VolumeSteps();
        t.setTarget(20);
        t.step(-1, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, t.action);
    }

    /** The first step uses the volume keys and rises while the target is above the current value. */
    @Test public void firstStepUsesTheVolumeKeys() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(KEY, s.via);
        assertEquals(true, s.up);
        assertEquals(true, s.waiting());
    }

    /** It falls when the target is below the current value. */
    @Test public void stepsDownTowardsALowerTarget() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(5);
        s.step(20, UNKNOWN);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(false, s.up);
    }

    /** The method that worked is remembered so the next step uses it again. */
    @Test public void remembersTheMethodThatWorked() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(UNKNOWN, s.rememberVia);

        // The MCU moved 0 -> 5 through the volume keys: that method is proven.
        s.step(5, UNKNOWN);
        assertEquals(KEY, s.rememberVia);
        assertEquals(KEY, s.via);
    }

    /** A head unit that only obeys adjustStreamVolume: that method is remembered, not the volume keys. */
    @Test public void remembersAdjustWhenOnlyAdjustWorked() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        s.step(0, UNKNOWN);

        // The MCU only moved 0 -> 5 after adjustStreamVolume.
        s.step(5, UNKNOWN);
        assertEquals(ADJUST, s.rememberVia);
        assertEquals(ADJUST, s.via);
    }

    /** After the app is reopened, the stored method is used straight away without trying the volume keys first. */
    @Test public void usesTheSavedMethodFromTheFirstStep() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, ADJUST);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(ADJUST, s.via);
    }

    /** A stored adjustStreamVolume that then stops moving means it is at the limit, not that it failed. */
    @Test public void savedAdjustThatStopsMovingIsAtTheLimit() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(30);
        s.step(25, ADJUST);
        s.step(25, ADJUST);
        assertEquals(VolumeSteps.Action.AT_LIMIT, s.action);
        assertEquals(25, s.learnMax);
    }

    /** A method already recorded does not need recording again. */
    @Test public void doesNotRememberAKnownMethodAgain() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, KEY);
        assertEquals(KEY, s.via);
        s.step(5, KEY);
        assertEquals(UNKNOWN, s.rememberVia);
    }

    /** The volume keys do not change the MCU: the second method (adjustStreamVolume) is tried. */
    @Test public void fallsBackToAdjustWhenKeysDoNothing() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(KEY, s.via);

        // The MCU does not move at all.
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(ADJUST, s.via);
    }

    /** Both fail: give up and go back to the keys for the next attempt. */
    @Test public void givesUpWhenNothingWorks() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        s.step(0, UNKNOWN);
        assertEquals(ADJUST, s.via);

        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.GIVE_UP, s.action);
        // After giving up no more steps are sent.
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, s.action);

        // A new target starts again from the volume keys.
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(KEY, s.via);
    }

    /** A known method but the volume stops moving: the MCU upper limit is learned. */
    @Test public void learnsTheMaximumWhenVolumeStopsRising() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(30);
        s.step(25, KEY);
        assertEquals(VolumeSteps.Action.SEND, s.action);

        s.step(25, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, s.action);
        assertEquals(25, s.learnMax);
    }

    /** The learning floor: 10 is recorded as the maximum, 9 is not. */
    @Test public void learnsAMaximumOnlyFromTenUp() {
        VolumeSteps ten = new VolumeSteps();
        ten.setTarget(30);
        ten.step(10, KEY);
        ten.step(10, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, ten.action);
        assertEquals(10, ten.learnMax);

        VolumeSteps nine = new VolumeSteps();
        nine.setTarget(30);
        nine.step(9, KEY);
        nine.step(9, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, nine.action);
        assertEquals(-1, nine.learnMax);
    }

    /** Falling to the floor: the current value is not the maximum, so it is not recorded. */
    @Test public void doesNotLearnAMaximumWhenSteppingDown() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(5);
        s.step(20, KEY);
        s.step(20, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, s.action);
        assertEquals(-1, s.learnMax);
    }

    /**
     * A NWD unit under the shell's minus and plus, as NwdUnit runs it: the knob moves one click for each pass of the
     * step loop, so the level it reports lags behind the taps.
     */
    private static final class Knob {
        final VolumeSteps steps = new VolumeSteps();
        final int max;
        int mcu;

        Knob(int max, int mcu) {
            this.max = max;
            this.mcu = mcu;
        }

        void tap(boolean up) {
            float level = steps.level(mcu) / (float) max;
            steps.setTarget(Math.round(LevelSteps.tap(level, up ? 1 : 0, LevelSteps.step(max)) * max));
        }

        /** One pass of the loop; false once there is nothing left to send. */
        boolean pass() {
            steps.step(mcu, KEY);
            if (steps.action != VolumeSteps.Action.SEND) return false;
            mcu += steps.up ? 1 : -1;
            return true;
        }

        int settle() {
            while (pass()) { }
            return mcu;
        }
    }

    /** Quick taps add up: four on plus from 10 of 40 are eight clicks, however far the knob is behind them. */
    @Test public void quickTapsAddUpWhileTheReportedLevelLags() {
        for (int passes = 0; passes <= 3; passes++) {
            Knob k = new Knob(40, 10);
            for (int tap = 0; tap < 4; tap++) {
                k.tap(true);
                for (int i = 0; i < passes; i++) k.pass();
            }
            assertEquals("plus, " + passes + " passes between taps", 18, k.settle());
            for (int tap = 0; tap < 4; tap++) {
                k.tap(false);
                for (int i = 0; i < passes; i++) k.pass();
            }
            assertEquals("minus, " + passes + " passes between taps", 10, k.settle());
        }
        Knob k = new Knob(40, 10);
        k.tap(true);
        k.tap(true);
        k.tap(false);
        assertEquals("plus, plus, minus", 12, k.settle());
    }

    /** On any range, every tap moves the knob until it is at that end, and a tap the other way undoes it. */
    @Test public void everyTapMovesTheKnobOnAnyRange() {
        for (int max : new int[] {1, 5, 7, 9, 10, 15, 25, 30, 40, 55}) {
            Knob k = new Knob(max, 0);
            while (k.mcu < max) {
                int from = k.mcu;
                k.tap(true);
                int up = k.settle();
                assertTrue("plus from " + from + " of " + max, up > from);
                if (up == max) break;
                k.tap(false);
                assertEquals("plus then minus from " + from + " of " + max, from, k.settle());
                k.tap(true);
                k.settle();
            }
            assertEquals(max, k.mcu);
            k.tap(true);
            assertEquals("plus at the top of " + max, max, k.settle());
            while (k.mcu > 0) {
                int from = k.mcu;
                k.tap(false);
                assertTrue("minus from " + from + " of " + max, k.settle() < from);
            }
            k.tap(false);
            assertEquals("minus at the bottom of " + max, 0, k.settle());
        }
    }

    /** Once the unit is there, or stops short at its limit, the level is the one read, so a turn of the knob counts. */
    @Test public void aChangeMadeElsewhereIsTakenUpAgain() {
        Knob k = new Knob(40, 10);
        k.tap(true);
        assertEquals("the level asked for, on the way", 12, k.steps.level(k.mcu));
        k.settle();
        k.mcu = 25;
        assertEquals(25, k.steps.level(k.mcu));
        k.tap(true);
        assertEquals(27, k.settle());

        k.tap(true);
        k.steps.step(27, KEY);
        k.steps.step(27, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, k.steps.action);
        assertEquals("the limit, not the level asked for", 27, k.steps.level(27));
    }

    /** Reset cancels the step that is waiting. */
    @Test public void resetCancelsAPendingStep() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(true, s.waiting());
        s.reset();
        assertEquals(false, s.waiting());
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, s.action);
    }
}
