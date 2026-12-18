package com.goldendash.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Aturan cache tile: umur cache, batas ukuran, dan jeda coba ulang. */
public class TilesCacheTest {

    private static final long DAY = 24 * 3600_000L;

    @Test public void cacheIsFreshWithinMaxAge() {
        long now = 1_000_000L;
        assertTrue(TilesCache.fresh(now, now));
        assertTrue(TilesCache.fresh(now - DAY, now));
        assertTrue(TilesCache.fresh(now - TilesCache.MAX_AGE + 1, now));
    }

    @Test public void cacheIsStaleAtOrAfterMaxAge() {
        long now = 1_000_000L;
        assertFalse(TilesCache.fresh(now - TilesCache.MAX_AGE, now));
        assertFalse(TilesCache.fresh(now - TilesCache.MAX_AGE - 1, now));
        assertFalse(TilesCache.fresh(now - 8 * DAY, now));
    }

    @Test public void retryIsSuppressedSoonAfterFailure() {
        long now = 1_000_000L;
        assertTrue(TilesCache.retrySoon(now, now));
        assertTrue(TilesCache.retrySoon(now - 10_000, now));
        assertTrue(TilesCache.retrySoon(now - TilesCache.RETRY + 1, now));
    }

    @Test public void retryIsAllowedAfterTheWait() {
        long now = 1_000_000L;
        assertFalse(TilesCache.retrySoon(now - TilesCache.RETRY, now));
        assertFalse(TilesCache.retrySoon(now - 60_000, now));
    }

    @Test public void queueIsTrimmedOnlyOverTheLimit() {
        assertFalse(TilesCache.queueOver(0));
        assertFalse(TilesCache.queueOver(TilesCache.QUEUE_MAX));
        assertTrue(TilesCache.queueOver(TilesCache.QUEUE_MAX + 1));
    }

    @Test public void diskIsTrimmedOnlyOverTheLimit() {
        assertFalse(TilesCache.overDisk(TilesCache.DISK_MAX));
        assertTrue(TilesCache.overDisk(TilesCache.DISK_MAX + 1));
    }

    @Test public void trimmingStopsAtThreeQuartersOfTheLimit() {
        long floor = TilesCache.DISK_MAX * 3 / 4;
        // Pemangkasan berhenti tepat di batas 3/4, tidak lebih jauh.
        assertFalse(TilesCache.keepTrimming(floor));
        assertTrue(TilesCache.keepTrimming(floor + 1));
        assertTrue(TilesCache.keepTrimming(TilesCache.DISK_MAX));
    }
}