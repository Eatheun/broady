package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** The recovery rule: only real crashes count, and three inside ten minutes mean something keeps crashing Broady. */
public class RecoveryTest {
    private static final long SEC = 1_000L;
    private static final long MIN = 60 * SEC;

    /** The crash times saved between runs, as {@code CustomCards} keeps them. */
    private String saved = "";

    /**
     * One run of Broady the way {@code CustomCards} sees it: the start decides on recovery mode and forgets the crashes
     * when it enters it, and the run either ends on its own after {@code lasted} - a short trip, Android closing it
     * for memory - which marks nothing, or crashes then, which the uncaught exception handler marks. Returns whether
     * the run came up in recovery mode.
     */
    private boolean run(long start, long lasted, boolean crashes) {
        boolean recovery = Recovery.shouldEnter(Recovery.read(saved), start);
        if (recovery) saved = "";
        if (crashes) saved = Recovery.write(Recovery.record(Recovery.read(saved), start + lasted));
        return recovery;
    }

    @Test public void threeShortCleanRunsDoNotEnterRecovery() {
        assertFalse(run(0, 10 * SEC, false));
        assertFalse(run(20 * SEC, 10 * SEC, false));
        assertFalse(run(40 * SEC, 10 * SEC, false));
        // The start after them, still inside a minute of the first, comes up with the custom files on.
        assertFalse(run(MIN, 10 * SEC, false));
    }

    @Test public void threeCrashesDo() {
        assertFalse(run(0, 2 * SEC, true));
        assertFalse(run(5 * SEC, 2 * SEC, true));
        assertFalse(run(10 * SEC, 2 * SEC, true));
        assertTrue(run(15 * SEC, 2 * SEC, false));
        // Entering recovery mode forgets the crashes, so the start after it does not enter it again.
        assertFalse(run(20 * SEC, 2 * SEC, false));
    }

    @Test public void aCrashCountsHoweverLongTheRunWas() {
        assertFalse(run(0, 3 * MIN, true));
        assertFalse(run(4 * MIN, 2 * MIN, true));
        assertFalse(run(7 * MIN, 2 * MIN, true));
        assertTrue(run(9 * MIN + 30 * SEC, SEC, false));
    }

    @Test public void cleanRunsBetweenCrashesDoNotAddToThem() {
        assertFalse(run(0, SEC, true));
        assertFalse(run(10 * SEC, SEC, false));
        assertFalse(run(20 * SEC, SEC, true));
        assertFalse(run(30 * SEC, SEC, false));
        assertFalse(run(40 * SEC, SEC, false));
    }

    @Test public void oldCrashesFallOutOfTheWindow() {
        assertFalse(run(0, SEC, true));
        assertFalse(run(5 * MIN, SEC, true));
        // The first crash is more than ten minutes old when the third comes, so only two are inside the window.
        assertFalse(run(10 * MIN + 30 * SEC, SEC, true));
        assertFalse(run(11 * MIN, SEC, false));
        assertFalse(Recovery.shouldEnter(Arrays.asList(MIN, 2 * MIN, 3 * MIN), 11 * MIN));
        assertTrue(Recovery.shouldEnter(Arrays.asList(MIN, 2 * MIN, 3 * MIN), 10 * MIN));
    }

    @Test public void aCrashDatedAfterNowIsDropped() {
        // The unit's clock went back, as it can before it has the time from GPS or the network.
        assertFalse(Recovery.shouldEnter(Arrays.asList(5 * MIN, 6 * MIN, 7 * MIN), MIN));
    }

    @Test public void recordingKeepsOnlyTheWindow() {
        List<Long> crashes = Recovery.record(Arrays.asList(0L, 11 * MIN), 12 * MIN);
        assertEquals(Arrays.asList(11 * MIN, 12 * MIN), crashes);
        assertEquals(Arrays.asList(0L), Recovery.record(Collections.<Long>emptyList(), 0));
    }

    @Test public void theSavedFormReadsBack() {
        List<Long> crashes = Arrays.asList(1_766_000_000_000L, 1_766_000_060_000L);
        assertEquals(crashes, Recovery.read(Recovery.write(crashes)));
        assertEquals("", Recovery.write(Collections.<Long>emptyList()));
        assertEquals(Collections.<Long>emptyList(), Recovery.read(""));
        assertEquals(Collections.<Long>emptyList(), Recovery.read(null));
        assertEquals(Arrays.asList(5L, 7L), Recovery.read("5,x,,7"));
    }
}
