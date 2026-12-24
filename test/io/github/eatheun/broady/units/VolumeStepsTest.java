package io.github.eatheun.broady.units;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.github.eatheun.broady.cards.LevelSteps;

/**
 * The volume steps. NwdUnit only runs their effects; the order and the decisions are tested here without Android.
 */
public class VolumeStepsTest {

    /** The "via" values stored in the user preferences, so their numbers must not change. */
    private static final int UNKNOWN = 0, OLD_KEY = 1, OLD_ADJUST = 2, REQUEST = 3;

    /** Before the upper limit has ever been learned, the slider uses a maximum of 40. */
    @Test public void defaultMaximumIsForty() {
        assertEquals(40, VolumeSteps.mcuMax(VolumeSteps.DEFAULT_MAX, 0));
    }

    /** mcuMax: the stored maximum, but never below the current level (and at least 1). */
    @Test public void maxNeverDropsBelowCurrentOrOne() {
        assertEquals(40, VolumeSteps.mcuMax(40, 0));
        assertEquals(55, VolumeSteps.mcuMax(40, 55));
        assertEquals(10, VolumeSteps.mcuMax(10, 5));
        assertEquals(1, VolumeSteps.mcuMax(0, 0));
        assertEquals(1, VolumeSteps.mcuMax(-5, -5));
    }

    /** The Bluetooth states that are a call, and the MCU states that are the ignition being off. */
    @Test public void readsTheCallAndIgnitionStates() {
        for (int state = -1; state <= 7; state++) {
            assertEquals("bt " + state, state == 3 || state == 4 || state == 5, VolumeSteps.inCall(state));
            assertEquals("mcu " + state, state == 0 || state == 3, VolumeSteps.ignitionOff(state));
        }
    }

    private static VolumeSteps to(int target) {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(target);
        return s;
    }

    /** One step on a unit with 40 levels that names no maximum, with the ignition on. */
    private static VolumeSteps.Action step(VolumeSteps s, int cur, int via) {
        s.step(cur, via, 40, true);
        return s.action;
    }

    /** With no target nothing is sent. */
    @Test public void noTargetSendsNothing() {
        assertEquals(VolumeSteps.Action.DONE, step(new VolumeSteps(), 0, UNKNOWN));
    }

    /** The target is reached or the level cannot be read: stop. */
    @Test public void stopsAtTargetAndWhenTheLevelIsUnreadable() {
        assertEquals(VolumeSteps.Action.DONE, step(to(20), 20, UNKNOWN));
        assertEquals(VolumeSteps.Action.DONE, step(to(20), -1, UNKNOWN));
    }

    /** However far the target is, each request is one level from the stored one. */
    @Test public void eachRequestIsOneLevelAway() {
        VolumeSteps up = to(40);
        assertEquals(VolumeSteps.Action.SEND, step(up, 10, UNKNOWN));
        assertEquals(11, up.request);
        assertTrue(up.waiting());
        assertEquals(VolumeSteps.Action.SEND, step(up, 11, REQUEST));
        assertEquals(12, up.request);

        VolumeSteps down = to(0);
        assertEquals(VolumeSteps.Action.SEND, step(down, 20, UNKNOWN));
        assertEquals(19, down.request);
    }

    /** A target past the maximum stops at the maximum, and one at 0 stops at 0. */
    @Test public void neverAsksForALevelOutsideTheRange() {
        VolumeSteps up = to(60);
        assertEquals(VolumeSteps.Action.SEND, step(up, 39, REQUEST));
        assertEquals(40, up.request);
        assertEquals(VolumeSteps.Action.DONE, step(up, 40, REQUEST));

        VolumeSteps down = to(0);
        assertEquals(VolumeSteps.Action.SEND, step(down, 1, REQUEST));
        assertEquals(0, down.request);
        assertEquals(VolumeSteps.Action.DONE, step(down, 0, REQUEST));
    }

    /** The request that worked is recorded once. */
    @Test public void remembersThatTheRequestWorked() {
        VolumeSteps s = to(20);
        step(s, 0, UNKNOWN);
        assertEquals(UNKNOWN, s.rememberVia);
        step(s, 1, UNKNOWN);
        assertEquals(REQUEST, s.rememberVia);
        step(s, 2, REQUEST);
        assertEquals(UNKNOWN, s.rememberVia);
    }

    /** A stored method from an older version never worked here: it counts as unknown, and the request replaces it. */
    @Test public void anOldStoredMethodCountsAsUnknown() {
        for (int old : new int[] {OLD_KEY, OLD_ADJUST}) {
            VolumeSteps s = to(12);
            assertEquals(VolumeSteps.Action.SEND, step(s, 10, old));
            step(s, 11, old);
            assertEquals(REQUEST, s.rememberVia);

            VolumeSteps ignored = to(12);
            step(ignored, 10, old);
            assertEquals(VolumeSteps.Action.GIVE_UP, step(ignored, 10, old));
            assertEquals(-1, ignored.learnMax);
        }
    }

    /** The request is ignored: give up at once, without learning a maximum, and try again for a new target. */
    @Test public void givesUpWhenTheRequestIsIgnored() {
        VolumeSteps s = to(20);
        step(s, 10, UNKNOWN);
        assertEquals(VolumeSteps.Action.GIVE_UP, step(s, 10, UNKNOWN));
        assertEquals(-1, s.learnMax);
        assertEquals("the real level, not the one asked for", 10, s.level(10));
        assertEquals(VolumeSteps.Action.DONE, step(s, 10, UNKNOWN));

        s.setTarget(20);
        assertEquals(VolumeSteps.Action.SEND, step(s, 10, UNKNOWN));
    }

    /** The request is known to work but the volume stops rising: the upper limit is learned. */
    @Test public void learnsTheMaximumWhenVolumeStopsRising() {
        VolumeSteps s = to(30);
        step(s, 25, REQUEST);
        assertEquals(VolumeSteps.Action.AT_LIMIT, step(s, 25, REQUEST));
        assertEquals(25, s.learnMax);
    }

    /** An ignored request teaches nothing when learning was off, as with the ignition off, on sending or on checking. */
    @Test public void learnsNothingWhileLearningIsOff() {
        for (int off = 0; off < 3; off++) {
            VolumeSteps s = to(30);
            s.step(25, REQUEST, 40, off == 1);
            s.step(25, REQUEST, 40, off == 2);
            assertEquals(VolumeSteps.Action.AT_LIMIT, s.action);
            assertEquals(-1, s.learnMax);
        }
    }

    /** The learning floor: 10 is recorded as the maximum, 9 is not. */
    @Test public void learnsAMaximumOnlyFromTenUp() {
        VolumeSteps ten = to(30);
        step(ten, 10, REQUEST);
        assertEquals(VolumeSteps.Action.AT_LIMIT, step(ten, 10, REQUEST));
        assertEquals(10, ten.learnMax);

        VolumeSteps nine = to(30);
        step(nine, 9, REQUEST);
        assertEquals(VolumeSteps.Action.AT_LIMIT, step(nine, 9, REQUEST));
        assertEquals(-1, nine.learnMax);
    }

    /** A request down that is ignored says nothing about the maximum, even if the target has since moved up. */
    @Test public void doesNotLearnAMaximumWhenSteppingDown() {
        VolumeSteps s = to(5);
        step(s, 20, REQUEST);
        s.setTarget(30);
        assertEquals(VolumeSteps.Action.AT_LIMIT, step(s, 20, REQUEST));
        assertEquals(-1, s.learnMax);
    }

    /** The knob is turned between two steps: the target ends, nothing more is sent, and nothing is learned from it. */
    @Test public void aTurnOfTheKnobEndsTheTarget() {
        for (int knob : new int[] {5, 9, 12, 25}) {
            VolumeSteps s = to(20);
            step(s, 10, UNKNOWN);
            assertEquals("to " + knob, VolumeSteps.Action.DONE, step(s, knob, UNKNOWN));
            assertEquals("the real level", knob, s.level(knob));
            assertEquals(UNKNOWN, s.rememberVia);
            assertEquals(-1, s.learnMax);
            assertFalse(s.waiting());
        }
    }

    /** The request worked and the knob took it back before the check: that is the knob, not the limit. */
    @Test public void aTurnBackToTheOldLevelIsNotTheLimit() {
        VolumeSteps s = to(20);
        step(s, 10, REQUEST);
        s.saw(11);
        assertEquals("still on its way", 20, s.level(11));
        s.saw(10);
        assertEquals("the real level at once", 10, s.level(10));
        assertEquals(VolumeSteps.Action.DONE, step(s, 10, REQUEST));
        assertEquals(-1, s.learnMax);
    }

    /** A level asked for in Broady after the knob was turned counts, from where the knob left it. */
    @Test public void aNewTargetAfterTheKnobCounts() {
        VolumeSteps s = to(20);
        step(s, 10, REQUEST);
        s.saw(7);
        s.setTarget(9);
        assertEquals(VolumeSteps.Action.SEND, step(s, 7, REQUEST));
        assertEquals(8, s.request);
    }

    /** The stored level disappears between two steps: stop, and do not take that for a request that worked. */
    @Test public void stopsWhenTheLevelDisappears() {
        VolumeSteps s = to(20);
        step(s, 10, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, step(s, -1, UNKNOWN));
        assertEquals(UNKNOWN, s.rememberVia);
        assertEquals("no target left when it is back", VolumeSteps.Action.DONE, step(s, 10, UNKNOWN));
    }

    /** Something is pending only while the target is not reached. */
    @Test public void pendingUntilTheTargetIsReached() {
        VolumeSteps s = new VolumeSteps();
        assertFalse(s.pending(10));
        s.setTarget(12);
        assertTrue(s.pending(10));
        assertFalse(s.pending(12));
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
            steps.step(mcu, REQUEST, max, true);
            if (steps.action != VolumeSteps.Action.SEND) return false;
            mcu = steps.request;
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
        step(k.steps, 27, REQUEST);
        assertEquals(VolumeSteps.Action.AT_LIMIT, step(k.steps, 27, REQUEST));
        assertEquals("the limit, not the level asked for", 27, k.steps.level(27));
    }

    /** Reset cancels the step that is waiting. */
    @Test public void resetCancelsAPendingStep() {
        VolumeSteps s = to(20);
        step(s, 0, UNKNOWN);
        assertTrue(s.waiting());
        s.reset();
        assertFalse(s.waiting());
        assertEquals(VolumeSteps.Action.DONE, step(s, 0, UNKNOWN));
    }
}
