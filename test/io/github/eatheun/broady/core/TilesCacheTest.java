package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * The tile cache rules. The numbers come straight from the app behaviour documented in Tiles: a 7 day cache,
 * a retry after 30 seconds, a queue of as many tiles as memory holds and at least 24, and a 40 MiB disk trimmed down
 * to 30 MiB.
 */
public class TilesCacheTest {

    private static final long NOW = 1_700_000_000_000L;
    private static final long MIB = 1_048_576L;

    @Rule public final TemporaryFolder tmp = new TemporaryFolder();

    @Test public void cacheIsFreshForSevenDays() {
        assertTrue(TilesCache.fresh(NOW, NOW));
        assertTrue(TilesCache.fresh(NOW - 604_799_999L, NOW));
        assertFalse(TilesCache.fresh(NOW - 604_800_000L, NOW));
    }

    @Test public void newestRequestIsServedFirst() {
        TilesCache c = new TilesCache();
        assertTrue(c.request("a", NOW));
        assertTrue(c.request("b", NOW));
        assertTrue(c.request("c", NOW));
        assertEquals("c", c.next());
        assertEquals("b", c.next());
        assertEquals("a", c.next());
        assertNull(c.next());
    }

    @Test public void sameTileIsNotRequestedTwiceUntilItIsDone() {
        TilesCache c = new TilesCache();
        assertTrue(c.request("a", NOW));
        assertFalse(c.request("a", NOW));

        // Being downloaded: it still counts as requested.
        assertEquals("a", c.next());
        assertFalse(c.request("a", NOW));

        c.done("a", true, NOW);
        assertTrue(c.request("a", NOW));
        assertEquals("a", c.next());
        assertNull(c.next());
    }

    @Test public void fullQueueDropsTheOldestRequest() {
        TilesCache c = new TilesCache();
        for (int i = 1; i <= 25; i++) assertTrue(c.request("t" + i, NOW));
        for (int i = 25; i >= 2; i--) assertEquals("t" + i, c.next());
        assertNull(c.next());

        // What was dropped may be requested again.
        assertTrue(c.request("t1", NOW));
    }

    @Test public void queueHoldsTwentyFourRequests() {
        TilesCache c = new TilesCache();
        for (int i = 1; i <= 24; i++) c.request("t" + i, NOW);
        for (int i = 24; i >= 1; i--) assertEquals("t" + i, c.next());
    }

    /** A 1920x1080 map can touch 9 columns and 6 rows of 256 px tiles, and asks for them all in one draw. */
    @Test public void everyTileOfALargeMapWaitsInTheQueue() {
        TilesCache c = new TilesCache();
        c.fit(54);
        for (int i = 1; i <= 55; i++) assertTrue(c.request("t" + i, NOW));
        for (int i = 55; i >= 2; i--) assertEquals("t" + i, c.next());
        assertNull(c.next());
    }

    @Test public void aSmallMapStillHasAQueueOfTwentyFour() {
        TilesCache c = new TilesCache();
        c.fit(54);
        c.fit(5);
        for (int i = 1; i <= 25; i++) assertTrue(c.request("t" + i, NOW));
        for (int i = 25; i >= 2; i--) assertEquals("t" + i, c.next());
        assertNull(c.next());
    }

    @Test public void failedTileIsRetriedAfterThirtySeconds() {
        TilesCache c = new TilesCache();
        c.request("a", NOW);
        c.next();
        c.done("a", false, NOW);
        assertFalse(c.request("a", NOW + 29_999));
        assertTrue(c.request("a", NOW + 30_000));
    }

    @Test public void retryLetsFailedTilesBeRequestedAtOnce() {
        TilesCache c = new TilesCache();
        c.request("a", NOW);
        c.request("b", NOW);
        c.next();
        c.next();
        c.done("a", false, NOW);
        c.done("b", true, NOW);
        assertFalse(c.request("a", NOW + 1));

        assertTrue(c.retry());
        assertTrue(c.request("a", NOW + 1));
        assertEquals("a", c.next());
        assertNull(c.next());
    }

    @Test public void retryWithNoFailedTileHasNothingToRedraw() {
        TilesCache c = new TilesCache();
        assertFalse(c.retry());

        c.request("a", NOW);
        c.next();
        c.done("a", true, NOW);
        assertFalse(c.retry());

        c.request("b", NOW);
        c.next();
        c.done("b", false, NOW);
        assertTrue(c.retry());
        assertFalse(c.retry());
    }

    @Test public void successClearsAnEarlierFailure() {
        TilesCache c = new TilesCache();
        c.request("a", NOW);
        c.next();
        c.done("a", false, NOW);
        c.request("a", NOW + 30_000);
        c.next();
        c.done("a", true, NOW);
        assertTrue(c.request("a", NOW + 1));
    }

    @Test public void clearDropsTheWaitingRequestsSoTheyCanBeAskedForAgain() {
        TilesCache c = new TilesCache();
        assertTrue(c.request("a", NOW));
        assertTrue(c.request("b", NOW));
        c.clear();
        assertNull(c.next());

        assertTrue(c.request("a", NOW));
        assertTrue(c.request("b", NOW));
        assertEquals("b", c.next());
        assertEquals("a", c.next());
        assertNull(c.next());
    }

    @Test public void clearKeepsATileBeingLoadedRequestedUntilItIsDone() {
        TilesCache c = new TilesCache();
        assertTrue(c.request("a", NOW));
        assertTrue(c.request("b", NOW));
        assertEquals("b", c.next());
        c.clear();
        assertFalse(c.request("b", NOW));
        assertNull(c.next());

        c.done("b", true, NOW);
        assertTrue(c.request("b", NOW));
    }

    @Test public void clearKeepsTheRetryDelayOfAFailedTile() {
        TilesCache c = new TilesCache();
        assertTrue(c.request("a", NOW));
        assertEquals("a", c.next());
        c.done("a", false, NOW);
        c.clear();
        assertFalse(c.request("a", NOW + 29_999L));
        assertTrue(c.request("a", NOW + 30_000L));
    }

    @Test public void diskIsLeftAloneUpToFortyMebibytes() throws IOException {
        File[] byAge = tiles(40);
        TilesCache.trim(tmp.getRoot());
        assertOldestDeleted(byAge, 0);
    }

    @Test public void trimDeletesOldestTilesDownToThirtyMebibytes() throws IOException {
        File[] byAge = tiles(41);
        TilesCache.trim(tmp.getRoot());
        assertOldestDeleted(byAge, 11);
    }

    @Test public void oneByteOverTheLimitTrimsBelowThirtyMebibytes() throws IOException {
        File[] byAge = tiles(40);
        File extra = tile("extra", 1, NOW);
        TilesCache.trim(tmp.getRoot());
        // Ten tiles leave 30 MiB + 1 byte, still over the limit, so one more is dropped.
        assertOldestDeleted(byAge, 11);
        assertTrue(extra.exists());
    }

    @Test public void trimIgnoresAMissingFolder() {
        TilesCache.trim(new File(tmp.getRoot(), "missing"));
    }

    /** n tiles of 1 MiB, oldest first; the name order is deliberately different from the age order. */
    private File[] tiles(int n) throws IOException {
        File[] byAge = new File[n];
        for (int i = 0; i < n; i++) byAge[i] = tile("t" + (100 + i * 7 % 43), MIB, NOW - (n - i) * 60_000L);
        return byAge;
    }

    private File tile(String name, long size, long modified) throws IOException {
        File f = new File(tmp.getRoot(), name);
        try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
            r.setLength(size);
        }
        assertTrue(f.setLastModified(modified));
        return f;
    }

    private static void assertOldestDeleted(File[] byAge, int deleted) {
        for (int i = 0; i < byAge.length; i++) assertEquals("tile #" + i, i >= deleted, byAge[i].exists());
    }
}
