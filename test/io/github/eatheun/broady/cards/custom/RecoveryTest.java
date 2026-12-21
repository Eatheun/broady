package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** The recovery rule: three starts inside ten minutes means something is crashing as Broady comes up. */
public class RecoveryTest {
    private static final long MIN = 60_000L;

    @Test public void firstStartsDoNotEnterRecovery() {
        assertFalse(Recovery.shouldEnter(Collections.<Long>emptyList(), 0));
        assertFalse(Recovery.shouldEnter(Arrays.asList(0L), MIN));
    }

    @Test public void theThirdStartInsideTheWindowDoes() {
        assertTrue(Recovery.shouldEnter(Arrays.asList(0L, MIN), 2 * MIN));
    }

    @Test public void oldStartsFallOutOfTheWindow() {
        // The first start is more than ten minutes old, so this is only the second inside the window.
        assertFalse(Recovery.shouldEnter(Arrays.asList(0L), 11 * MIN));
        assertFalse(Recovery.shouldEnter(Arrays.asList(0L, 11 * MIN), 12 * MIN));
        // Two starts inside the window, and this one makes three.
        assertTrue(Recovery.shouldEnter(Arrays.asList(11 * MIN, 11 * MIN + 30_000L), 12 * MIN));
    }

    @Test public void recordingKeepsOnlyTheWindow() {
        List<Long> starts = Recovery.record(Arrays.asList(0L, 11 * MIN), 12 * MIN);
        assertEquals(Arrays.asList(11 * MIN, 12 * MIN), starts);
        assertEquals(Arrays.asList(0L), Recovery.record(Collections.<Long>emptyList(), 0));
    }
}
