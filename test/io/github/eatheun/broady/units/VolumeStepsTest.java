package io.github.eatheun.broady.units;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import io.github.eatheun.kit.Steps;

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

    private static long clock;

    private static VolumeSteps to(int target) {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(target);
        return s;
    }

    /** One step on a unit with 40 levels, long after the one before. */
    private static VolumeSteps.Action step(VolumeSteps s, int cur, int via) {
        s.step(cur, via, 40, clock += 1000);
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
            steps.setTarget(Math.round(Steps.tap(level, up ? 1 : 0, Steps.step(max)) * max));
        }

        /** One pass of the loop; false once there is nothing left to send. */
        boolean pass() {
            steps.step(mcu, REQUEST, max, clock += 1000);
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

    /**
     * A NWD unit with a clock, run as NwdUnit runs it: one step is posted at a time, the firmware stores a level 4 to
     * 16 ms after the request, and the observer is told of each change, now and then twice.
     */
    private static final class Unit {
        final VolumeSteps steps = new VolumeSteps();
        /** The level each request asked for, and when each one for a louder level went out. */
        final List<Integer> sent = new ArrayList<>();
        final List<Long> louder = new ArrayList<>();
        long now = 5000, stepAt = -1, answerAt = -1;
        int mcu, answer, via = UNKNOWN, remembered, warned;
        boolean silent, inCall;
        /** The source is watched, as a built-in slider watches it, or not, as a custom card's is not. */
        final boolean watched;
        /** The stored-level observer is registered, as NwdUnit keeps it while a target runs. */
        boolean observed;

        Unit(int mcu) {
            this(mcu, false);
        }

        Unit(int mcu, boolean watched) {
            this.mcu = mcu;
            this.watched = watched;
        }

        /** The observer is registered for a watcher, and, for an unwatched source, while a target runs. */
        private void refreshObserved() {
            observed = watched || steps.hasTarget();
        }

        /** The finger is at this level now. */
        void drag(int level) {
            steps.setTarget(level);
            refreshObserved();
            if (!steps.waiting()) stepAt = now + 1;
        }

        /** The level changes, and the observer is told, if one is registered. */
        void store(int level) {
            mcu = level;
            if (!observed) return;
            for (int told = sent.size() % 3 == 0 ? 2 : 1; told > 0; told--) if (steps.saw(mcu)) step();
            refreshObserved();
        }

        void step() {
            stepAt = -1;
            if (inCall) {
                steps.reset();
                refreshObserved();
                return;
            }
            steps.step(mcu, via, 40, now);
            refreshObserved();
            if (steps.rememberVia != UNKNOWN) {
                via = steps.rememberVia;
                remembered++;
            }
            if (steps.action == VolumeSteps.Action.GIVE_UP) warned++;
            if (steps.action == VolumeSteps.Action.SEND) {
                assertEquals("one level from the stored one", 1, Math.abs(steps.request - mcu));
                assertEquals("one request at a time", -1, answerAt);
                sent.add(steps.request);
                if (steps.request > mcu) louder.add(now);
                answer = steps.request;
                if (!silent) answerAt = now + 4 + sent.size() * 5 % 13;
            } else if (steps.action != VolumeSteps.Action.WAIT) {
                return;
            }
            stepAt = now + steps.delay;
        }

        void run(int ms) {
            for (int i = 0; i < ms; i++) {
                now++;
                if (now == answerAt) {
                    answerAt = -1;
                    store(answer);
                }
                if (now == stepAt) step();
            }
        }

        /** Cancel the step that is running, as unwatch does. */
        void reset() {
            steps.reset();
            refreshObserved();
        }

        /** Run until the level is there, and say how long that took. */
        int until(int level) {
            int ms = 0;
            for (; mcu != level; ms++) {
                assertTrue("never at " + level + ", but at " + mcu, ms < 20000);
                run(1);
            }
            return ms;
        }

        /** Drag from one level to another within this time, a move every 10 ms. */
        void drag(int from, int to, int ms) {
            for (int t = 10; t <= ms; t += 10) {
                drag(from + Math.round((to - from) * t / (float) ms));
                run(10);
            }
        }

        /** Going up, no two requests are closer than the pace. */
        void checkPace() {
            assertTrue(louder.size() > 1);
            for (int i = 1; i < louder.size(); i++) {
                long gap = louder.get(i) - louder.get(i - 1);
                assertTrue("louder after " + gap + " ms", gap >= VolumeSteps.LOUDER_MS);
            }
        }
    }

    /** A quick drag up is there soon after the finger, but not at once: the pace holds. */
    @Test public void aQuickDragUpKeepsUpWithoutAJump() {
        Unit u = new Unit(5);
        u.drag(5, 25, 300);
        int late = u.until(25);
        assertTrue("there " + late + " ms after the finger", late <= 350);
        u.run(1000);
        assertEquals("one request a level", 20, u.sent.size());
        u.checkPace();
        assertEquals("recorded once", 1, u.remembered);
        assertEquals(0, u.warned);
        assertEquals("nothing left to do", -1, u.stepAt);
    }

    /** A drag through a source nobody watches is there as soon as through a watched one. */
    @Test public void anUnwatchedSourceKeepsUpWithTheFinger() {
        for (boolean watched : new boolean[] {false, true}) {
            Unit u = new Unit(5, watched);
            u.drag(5, 25, 300);
            int late = u.until(25);
            assertTrue("watched=" + watched + ", there " + late + " ms after the finger", late <= 350);
            u.run(1000);
            assertEquals("watched=" + watched + ", one request a level", 20, u.sent.size());
            u.checkPace();
            assertEquals("watched=" + watched + ", nothing left to do", -1, u.stepAt);
            assertEquals("watched=" + watched + ", observer left as the watch leaves it", watched, u.observed);
        }
    }

    /** From silent to full takes over a second, however far the finger is ahead. */
    @Test public void fromSilentToFullIsNoJump() {
        Unit u = new Unit(0);
        u.drag(40);
        int ms = u.until(40);
        assertTrue("in " + ms + " ms", ms >= 1150 && ms <= 1300);
        u.checkPace();
    }

    /** Getting quieter is not paced: it goes as fast as the firmware answers. */
    @Test public void aQuickDragDownIsThereWithTheFinger() {
        Unit u = new Unit(25);
        u.drag(25, 5, 300);
        int late = u.until(5);
        assertTrue("there " + late + " ms after the finger", late <= 50);
        assertEquals("one request a level", 20, u.sent.size());
    }

    /** The finger turns round on the way: the level turns with it, and the way up again still keeps the pace. */
    @Test public void theFingerMayTurnRoundOnTheWay() {
        Unit u = new Unit(10);
        for (int i = 0; i < 6; i++) {
            u.drag(30);
            u.run(37);
            int top = u.mcu;
            u.drag(5);
            u.run(40);
            assertTrue("down from " + top + " to " + u.mcu, u.mcu < top);
        }
        u.drag(12);
        u.until(12);
        u.run(1000);
        assertEquals(12, u.mcu);
        u.checkPace();
    }

    /** The knob on the way, while an answer is awaited or the pace is: the target ends, and a new one counts. */
    @Test public void theKnobEndsTheTargetAtAnyMoment() {
        boolean paced = false, awaited = false;
        for (int ms = 60; ms < 125; ms++) {
            Unit u = new Unit(10);
            u.drag(30);
            u.run(ms);
            // While a request is under way its answer may still come after the knob, but nothing more is asked for.
            if (u.steps.waiting()) awaited = true;
            else paced = true;
            int asked = u.sent.size();
            u.answerAt = -1;
            u.store(u.mcu - 3);
            int knob = u.mcu;
            assertEquals("shown at once", knob, u.steps.level(knob));
            u.run(1000);
            assertEquals("after " + ms, asked, u.sent.size());
            assertEquals(knob, u.mcu);
            assertEquals(-1, u.stepAt);
            u.drag(knob + 2);
            u.until(knob + 2);
        }
        assertTrue(paced && awaited);
    }

    /** The knob moved while the pace is awaited, and the step comes before the observer is told. */
    @Test public void aStepSeesTheKnobBeforeTheObserver() {
        VolumeSteps s = to(20);
        s.step(10, REQUEST, 40, 100);
        assertTrue(s.saw(11));
        s.step(11, REQUEST, 40, 110);
        assertEquals(VolumeSteps.Action.WAIT, s.action);
        assertEquals(20, s.delay);
        s.step(9, REQUEST, 40, 130);
        assertEquals(VolumeSteps.Action.DONE, s.action);
    }

    /** Told again of the same level, now or late: nothing is sent twice and the target stays. */
    @Test public void theSameLevelAgainChangesNothing() {
        VolumeSteps s = to(20);
        step(s, 10, REQUEST);
        assertFalse("read again before the answer", s.saw(10));
        assertTrue("the answer", s.saw(11));
        assertFalse("told twice", s.saw(11));
        assertEquals(VolumeSteps.Action.SEND, step(s, 11, REQUEST));
        assertFalse("told late, after the next request", s.saw(11));
        assertEquals(20, s.level(11));
        assertTrue(s.waiting());
    }

    /** The firmware never answers: one request, and the message when the time for an answer is over. */
    @Test public void noAnswerEndsWithTheMessage() {
        Unit u = new Unit(10);
        u.silent = true;
        u.drag(5, 25, 200);
        u.run(40);
        assertEquals(1, u.sent.size());
        assertEquals("not yet", 0, u.warned);
        u.run(20);
        assertEquals("after 250 ms", 1, u.warned);
        assertEquals("the real level", 10, u.steps.level(u.mcu));
        u.run(1000);
        assertEquals(1, u.sent.size());
        assertEquals(-1, u.stepAt);
        assertFalse("observer gone after giving up", u.observed);
    }

    /** A reset on the way drops the observer of an unwatched source at once. */
    @Test public void resetDropsTheObserverOfAnUnwatchedSource() {
        Unit u = new Unit(10);
        u.drag(30);
        u.run(50);
        assertTrue("observer while a target runs", u.observed);
        int asked = u.sent.size();
        u.reset();
        assertFalse("observer gone after reset", u.observed);
        assertFalse(u.steps.waiting());
        u.run(1000);
        assertEquals(asked, u.sent.size());
        assertEquals(-1, u.stepAt);
    }

    /** A call begins on the way: nothing is asked for any more, also when the pace was awaited. */
    @Test public void aCallOnTheWayStopsTheRequests() {
        for (int ms = 60; ms < 125; ms++) {
            Unit u = new Unit(10);
            u.drag(30);
            u.run(ms);
            int asked = u.sent.size();
            u.inCall = true;
            u.run(1000);
            assertEquals("after " + ms, asked, u.sent.size());
            assertEquals("the real level", u.mcu, u.steps.level(u.mcu));
            assertEquals(-1, u.stepAt);
        }
    }

    /** A target runs from setTarget until it ends, is given up, or is reset, and not after. */
    @Test public void aTargetRunsUntilItEndsIsGivenUpOrIsReset() {
        VolumeSteps s = new VolumeSteps();
        assertFalse(s.hasTarget());
        s.setTarget(20);
        assertTrue(s.hasTarget());
        assertEquals(VolumeSteps.Action.DONE, step(s, 20, REQUEST));
        assertFalse("reached", s.hasTarget());

        VolumeSteps givenUp = to(20);
        step(givenUp, 10, UNKNOWN);
        assertEquals(VolumeSteps.Action.GIVE_UP, step(givenUp, 10, UNKNOWN));
        assertFalse("given up", givenUp.hasTarget());

        VolumeSteps reset = to(20);
        step(reset, 10, UNKNOWN);
        assertTrue(reset.hasTarget());
        reset.reset();
        assertFalse("reset", reset.hasTarget());

        VolumeSteps knob = to(20);
        step(knob, 10, UNKNOWN);
        knob.saw(7);
        assertFalse("knob", knob.hasTarget());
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
