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

    /** The firmware's request takes 0 to 40, so a maximum it names counts only from 1 to 40; otherwise it is 40. */
    @Test public void theMaximumIsTheNamedOneInsideTheRangeElseForty() {
        for (int named : new int[] {1, 30, 40}) assertEquals(named, VolumeSteps.mcuMax(named, 0));
        for (int named : new int[] {-5, 0, 41, 100}) assertEquals("named " + named, 40, VolumeSteps.mcuMax(named, 0));
    }

    /** The slider never reads past its end: a level above the named maximum is the maximum while it lasts. */
    @Test public void maxNeverDropsBelowTheCurrentLevel() {
        assertEquals(35, VolumeSteps.mcuMax(30, 35));
        assertEquals(30, VolumeSteps.mcuMax(30, 5));
        assertEquals(40, VolumeSteps.mcuMax(0, -1));
    }

    /** The firmware's Bluetooth service stores these in key_bt_state; its volume slider takes 3, 4 and 5 as a call. */
    @Test public void aCallIsIncomingOutgoingOrActive() {
        assertTrue("CALL_INCOMING", VolumeSteps.inCall(3));
        assertTrue("CALL_OUTGOING, dialling", VolumeSteps.inCall(4));
        assertTrue("CALL_ACTIVE", VolumeSteps.inCall(5));
        assertFalse("nothing stored", VolumeSteps.inCall(0));
        assertFalse("CONNECTING", VolumeSteps.inCall(1));
        assertFalse("CONNECTED, no call", VolumeSteps.inCall(2));
    }

    private static VolumeSteps to(int target) {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(target);
        return s;
    }

    /** One step on a unit with 40 levels. */
    private static VolumeSteps.Action step(VolumeSteps s, int cur, int via) {
        s.step(cur, via, 40);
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
        }
    }

    /** The request is ignored and none has ever worked: give up at once, and try again for a new target. */
    @Test public void givesUpWhenTheRequestIsIgnored() {
        VolumeSteps s = to(20);
        step(s, 10, UNKNOWN);
        assertEquals(VolumeSteps.Action.GIVE_UP, step(s, 10, UNKNOWN));
        assertEquals("the real level, not the one asked for", 10, s.level(10));
        assertEquals(VolumeSteps.Action.DONE, step(s, 10, UNKNOWN));

        s.setTarget(20);
        assertEquals(VolumeSteps.Action.SEND, step(s, 10, UNKNOWN));
    }

    /** The answer comes after the check: the step stops at the real level, and the next target goes on from there. */
    @Test public void aLateAnswerOnlyEndsThatTarget() {
        for (int via : new int[] {UNKNOWN, REQUEST}) {
            VolumeSteps s = to(40);
            step(s, 20, via);
            assertEquals(via == REQUEST ? VolumeSteps.Action.DONE : VolumeSteps.Action.GIVE_UP, step(s, 20, via));
            assertEquals("the real level", 20, s.level(20));
            assertFalse(s.waiting());

            s.saw(21);
            assertEquals("the late answer", 21, s.level(21));
            s.setTarget(40);
            assertEquals(VolumeSteps.Action.SEND, step(s, 21, via));
            assertEquals(22, s.request);
            assertEquals(VolumeSteps.Action.SEND, step(s, 22, via));
            assertEquals(23, s.request);
        }
    }

    /** The knob is turned between two steps: the target ends, and nothing more is sent. */
    @Test public void aTurnOfTheKnobEndsTheTarget() {
        for (int knob : new int[] {5, 9, 12, 25}) {
            VolumeSteps s = to(20);
            step(s, 10, UNKNOWN);
            assertEquals("to " + knob, VolumeSteps.Action.DONE, step(s, knob, UNKNOWN));
            assertEquals("the real level", knob, s.level(knob));
            assertEquals(UNKNOWN, s.rememberVia);
            assertFalse(s.waiting());
        }
    }

    /** The request worked and the knob took it back before the check: that is the knob, not an ignored request. */
    @Test public void aTurnBackToTheOldLevelIsNotAnIgnoredRequest() {
        VolumeSteps s = to(20);
        step(s, 10, UNKNOWN);
        s.saw(11);
        assertEquals("still on its way", 20, s.level(11));
        s.saw(10);
        assertEquals("the real level at once", 10, s.level(10));
        assertEquals(VolumeSteps.Action.DONE, step(s, 10, UNKNOWN));
        assertEquals(REQUEST, s.rememberVia);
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
            steps.step(mcu, REQUEST, max);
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

    /** Once the unit is there, or stops answering, the level is the one read, so a turn of the knob counts. */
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
        assertEquals(VolumeSteps.Action.DONE, step(k.steps, 27, REQUEST));
        assertEquals("the real level, not the one asked for", 27, k.steps.level(27));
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
