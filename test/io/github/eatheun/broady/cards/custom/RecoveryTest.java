package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The recovery rule: only real crashes count, those Java never sees included, and three inside ten minutes mean
 * something keeps crashing Broady.
 */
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

    // ---------- the mark of a card that is loading ----------

    /** The unit's boot number, and the mark on disk, as {@code CustomCards} keeps it. */
    private int boot = 7;
    private String mark = "";

    /** A start that also reads the mark the run before left behind, and removes it, as {@code CustomCards} does. */
    private boolean start(long now) {
        Recovery.Start s = Recovery.atStart(Recovery.atLeftover(saved, mark, boot, now), now);
        saved = s.saved;
        mark = "";
        return s.recovery;
    }

    /** A run that starts at {@code now} and dies while its one card is loading, a second later. */
    private boolean diesLoading(long now) {
        boolean recovery = start(now);
        mark = new Recovery.Loads().starts(boot, now + SEC);
        return recovery;
    }

    @Test public void threeRunsThatDieWhileACardLoadsEnterRecovery() {
        assertFalse(diesLoading(0));
        assertFalse(diesLoading(10 * SEC));
        assertFalse(diesLoading(20 * SEC));
        assertTrue(start(30 * SEC));
        // Entering recovery mode forgets the crashes and the mark, so the start after it does not enter it again.
        assertFalse(start(40 * SEC));
    }

    @Test public void aRunThatDiesLoadingCountsWithUncaughtExceptions() {
        assertFalse(run(0, SEC, true));
        assertFalse(diesLoading(10 * SEC));
        assertFalse(start(5 * MIN));
        saved = Recovery.atCrash(saved, 5 * MIN + SEC);
        assertEquals("1000,11000,301000", saved);
        assertTrue(start(5 * MIN + 10 * SEC));
    }

    @Test public void aCardThatClosesLeavesNoMark() {
        // Home hidden, the card taken off, or loaded and stayed up. Android closing Broady for memory while it is hidden
        // comes after this, so it finds no mark to leave, nor does the ignition going off later in the trip.
        for (int i = 0; i < 4; i++) {
            assertFalse(start(i * 20 * SEC));
            Recovery.Loads loads = new Recovery.Loads();
            assertEquals("7," + (i * 20 * SEC + SEC), loads.starts(boot, i * 20 * SEC + SEC));
            mark = loads.ends();
            assertEquals("", mark);
        }
        assertFalse(start(80 * SEC));
        assertEquals("", saved);
    }

    @Test public void aRebootOrAPowerCutWhileACardLoadsIsNotACrash() {
        for (int i = 0; i < 4; i++) {
            assertFalse(diesLoading(i * MIN));
            boot++;
        }
        assertFalse(start(4 * MIN));
        assertEquals("", saved);
        // The crashes marked before the unit started again still count as they did.
        saved = crashesAt(MIN, 2 * MIN);
        assertEquals(saved, Recovery.atLeftover(saved, "7,180000", 8, 4 * MIN));
    }

    @Test public void anUncaughtExceptionThatAlsoLeavesTheMarkCountsOnce() {
        assertFalse(diesLoading(0));
        saved = Recovery.atCrash(saved, 3 * SEC);
        assertFalse(diesLoading(10 * SEC));
        assertEquals("3000", saved);
        saved = Recovery.atCrash(saved, 13 * SEC);
        assertFalse(start(20 * SEC));
        assertEquals("3000,13000", saved);
    }

    @Test public void severalCardsLoadingAtOnceCountOnce() {
        assertFalse(start(0));
        Recovery.Loads loads = new Recovery.Loads();
        loads.starts(boot, SEC);
        loads.starts(boot, 2 * SEC);
        mark = loads.starts(boot, 3 * SEC);
        assertFalse(start(10 * SEC));
        assertEquals("3000", saved);
    }

    @Test public void theMarkStaysUntilTheLastCardLoadingIsDone() {
        Recovery.Loads loads = new Recovery.Loads();
        loads.starts(boot, SEC);
        loads.starts(boot, 2 * SEC);
        assertEquals("7,2000", loads.ends());
        assertEquals("", loads.ends());
        // The same card again, as when Home comes back: a mark of its own.
        assertEquals("7,30000", loads.starts(boot, 30 * SEC));
        assertEquals("", loads.ends());
    }

    @Test public void aMarkCountsAtTheTimeItWasMade() {
        // Broady is opened again long after it died, so the crash is no part of any trouble now.
        assertFalse(diesLoading(0));
        assertFalse(start(30 * MIN));
        assertEquals("1000", saved);
        assertFalse(Recovery.atStart(crashesAt(SEC, 29 * MIN, 29 * MIN + SEC), 30 * MIN).recovery);
    }

    @Test public void aMarkReadTwiceCountsOnce() {
        // Broady died after saving the crash record and before removing the mark.
        String once = Recovery.atLeftover("", "7,1000", 7, 5 * SEC);
        assertEquals("1000", once);
        assertEquals(once, Recovery.atLeftover(once, "7,1000", 7, 9 * SEC));
    }

    @Test public void aCrashDatedAfterNowDoesNotHideTheMark() {
        // The clock went back after an uncaught exception; the next run then died while a card was loading.
        assertEquals("1000", Recovery.atLeftover("300000", "7,1000", 7, 5 * SEC));
    }

    @Test public void whatIsNotAMarkCountsForNothing() {
        // A power cut can leave the file empty or cut short.
        for (String broken : new String[] {"", ",", "7", "7,", ",1000", "x,1000", "7,x", "7,1000,"})
            assertEquals(broken, "5", Recovery.atLeftover("5", broken, 7, 5 * SEC));
    }
}
