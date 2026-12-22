package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The recovery rule: only real crashes count, and three inside ten minutes mean something keeps crashing Broady. */
public class RecoveryTest {
    private static final long SEC = 1_000L;
    private static final long MIN = 60 * SEC;

    /** The crash record saved between runs, as {@code CustomCards} keeps it. */
    private String saved = "";

    /**
     * One run of Broady, through the steps {@code CustomCards} takes: {@link Recovery#atStart} when it starts, and
     * {@link Recovery#atCrash} when it crashes after {@code lasted}. A run that ends on its own - a short trip, Android
     * closing it for memory - takes no step at its end, as nothing in Broady runs then. Returns whether the run came up
     * in recovery mode.
     */
    private boolean run(long start, long lasted, boolean crashes) {
        Recovery.Start s = Recovery.atStart(saved, start);
        saved = s.saved;
        if (crashes) saved = Recovery.atCrash(saved, start + lasted);
        return s.recovery;
    }

    /** The crash record after crashes at these times, one after another, starting from none. */
    private static String crashesAt(long... times) {
        String record = "";
        for (long t : times) record = Recovery.atCrash(record, t);
        return record;
    }

    @Test public void threeShortCleanRunsDoNotEnterRecovery() {
        assertFalse(run(0, 10 * SEC, false));
        assertFalse(run(20 * SEC, 10 * SEC, false));
        assertFalse(run(40 * SEC, 10 * SEC, false));
        // A start is not a crash: the starts leave the crash record as empty as they found it.
        assertEquals("", saved);
        // The start after them, still inside a minute of the first, comes up with the custom files on.
        assertFalse(run(MIN, 10 * SEC, false));
    }

    @Test public void threeCrashesDo() {
        assertFalse(run(0, 2 * SEC, true));
        assertFalse(run(5 * SEC, 2 * SEC, true));
        assertFalse(run(10 * SEC, 2 * SEC, true));
        assertTrue(run(15 * SEC, 2 * SEC, false));
        // Entering recovery mode forgets the crashes, so the start after it does not enter it again.
        assertEquals("", saved);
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
        String three = crashesAt(MIN, 2 * MIN, 3 * MIN);
        assertFalse(Recovery.atStart(three, 11 * MIN).recovery);
        assertTrue(Recovery.atStart(three, 10 * MIN).recovery);
    }

    @Test public void aCrashDatedAfterNowIsDropped() {
        // The unit's clock went back, as it can before it has the time from GPS or the network.
        assertFalse(Recovery.atStart(crashesAt(5 * MIN, 6 * MIN, 7 * MIN), MIN).recovery);
    }

    @Test public void recordingKeepsOnlyTheWindow() {
        assertEquals("660000,720000", crashesAt(0, 11 * MIN, 12 * MIN));
        assertEquals("0", crashesAt(0));
    }

    @Test public void theSavedFormReadsBack() {
        assertEquals("1766000000000,1766000060000", crashesAt(1_766_000_000_000L, 1_766_000_060_000L));
        assertTrue(Recovery.atStart("1766000000000,1766000060000,1766000120000", 1_766_000_180_000L).recovery);
        assertFalse(Recovery.atStart("", 0).recovery);
        assertFalse(Recovery.atStart(null, 0).recovery);
        // Anything in the record that is not a time is skipped, and the times around it still count.
        assertEquals("5,7,8", Recovery.atCrash("5,x,,7", 8));
        assertTrue(Recovery.atStart("5,x,,7,8", 9).recovery);
    }
}
