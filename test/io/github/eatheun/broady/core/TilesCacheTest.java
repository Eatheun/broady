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
 * a retry after 30 seconds, a day for a tile the server does not have, a server that refuses left alone, a queue of as
 * many tiles as memory holds and at least 24, and a 40 MiB disk trimmed down to 30 MiB.
 */
public class TilesCacheTest {

    private static final long NOW = 1_700_000_000_000L;
    private static final long MIB = 1_048_576L;

    @Rule public final TemporaryFolder tmp = new TemporaryFolder();

    private static final long A = 1, B = 2, C = 3, DAY = 86_400_000L, MINUTE = 60_000L;

    @Test public void cacheIsFreshForSevenDays() {
        assertTrue(TilesCache.fresh(NOW, NOW));
        assertTrue(TilesCache.fresh(NOW - 604_799_999L, NOW));
        assertFalse(TilesCache.fresh(NOW - 604_800_000L, NOW));
    }

    /** Saved while the unit's date was wrong. An hour is no more than a clock being set right. */
    @Test public void aTileFromTheFutureIsOld() {
        assertTrue(TilesCache.fresh(NOW + 3_600_000L, NOW));
        assertFalse(TilesCache.fresh(NOW + DAY, NOW));
        assertFalse(TilesCache.fresh(NOW + 365 * DAY, NOW));
    }

    @Test public void aKeyHoldsTheZoomTheColumnAndTheRow() {
        assertEquals("16/35210/21493", TilesCache.name(TilesCache.key(16, 35210, 21493), '/'));
        assertEquals("22_4194303_4194303", TilesCache.name(TilesCache.key(22, 4194303, 4194303), '_'));
        assertEquals("0/0/0", TilesCache.name(TilesCache.key(0, 0, 0), '/'));
    }

    @Test public void newestRequestIsServedFirst() {
        TilesCache c = asked(A, B, C);
        assertEquals(C, c.disk().key);
        assertEquals(B, c.disk().key);
        assertEquals(A, c.disk().key);
        assertNull(c.disk());
    }

    /** While driving, the tiles still missing are asked for at each draw, the car's own last. */
    @Test public void aWaitingTileAskedForAgainGoesFirst() {
        TilesCache c = asked(A, B, C);
        assertFalse(c.request(A, false, NOW));
        assertEquals(A, c.disk().key);
        assertEquals(C, c.disk().key);
        assertEquals(B, c.disk().key);
        assertNull(c.disk());
    }

    @Test public void sameTileIsNotRequestedTwiceUntilItIsDone() {
        TilesCache c = asked(A);
        assertFalse(c.request(A, false, NOW));

        // Being loaded: it still counts as requested.
        TilesCache.Tile t = c.disk();
        assertFalse(c.request(A, false, NOW));
        assertNull(c.disk());

        assertTrue(c.done(t));
        assertTrue(c.idle());
        assertTrue(c.request(A, false, NOW));
    }

    @Test public void fullQueueDropsTheOldestRequest() {
        TilesCache c = asked();
        for (int i = 1; i <= 25; i++) assertTrue(c.request(i, false, NOW));
        for (int i = 25; i >= 2; i--) assertEquals(i, c.disk().key);
        assertNull(c.disk());

        // What was dropped may be requested again.
        assertTrue(c.request(1, false, NOW));
    }

    /** A 1920x1080 map can touch 9 columns and 6 rows of 256 px tiles, and asks for them all in one draw. */
    @Test public void everyTileOfALargeMapWaitsInTheQueue() {
        TilesCache c = asked();
        c.fit(54);
        for (int i = 1; i <= 55; i++) assertTrue(c.request(i, false, NOW));
        for (int i = 55; i >= 2; i--) assertEquals(i, c.disk().key);
        assertNull(c.disk());
    }

    @Test public void aSmallMapStillHasAQueueOfTwentyFour() {
        TilesCache c = asked();
        c.fit(54);
        c.fit(5);
        for (int i = 1; i <= 25; i++) assertTrue(c.request(i, false, NOW));
        for (int i = 25; i >= 2; i--) assertEquals(i, c.disk().key);
        assertNull(c.disk());
    }

    /** Old tiles must show while the server hangs: looking on the disk never waits for a download. */
    @Test public void theDiskIsReadWhileTheServerIsSlow() {
        TilesCache c = asked(A, B, C);
        c.missing(c.disk(), true, NOW);
        assertEquals(C, c.web().key);
        assertEquals(B, c.disk().key);
        assertEquals(A, c.disk().key);
        assertNull(c.web());
    }

    /** The car's tile is asked for last, so it is the first one the server is asked for, then the next nearest. */
    @Test public void theServerIsAskedInTheOrderOfTheRequests() {
        TilesCache c = asked(A, B, C);
        for (int i = 0; i < 3; i++) c.missing(c.disk(), false, NOW);
        assertEquals(C, c.web().key);
        assertEquals(B, c.web().key);
        assertEquals(A, c.web().key);
        assertNull(c.web());
    }

    @Test public void anEmptyPlaceGoesBeforeOneWithAnOldTile() {
        TilesCache c = asked(A, B);
        c.missing(c.disk(), true, NOW);
        c.missing(c.disk(), false, NOW);
        assertEquals(A, c.web().key);
        TilesCache.Tile old = c.web();
        assertEquals(B, old.key);
        assertTrue(old.old);
    }

    /** An old tile is in memory already: it is not read from the disk, and drawn, once more for each try. */
    @Test public void anOldTileInMemoryGoesStraightToTheServer() {
        TilesCache c = asked();
        assertTrue(c.request(A, true, NOW));
        assertNull(c.disk());
        TilesCache.Tile t = c.web();
        assertTrue(t.old);
        assertTrue(c.failed(t, TilesCache.RETRY, NOW));
        assertFalse(c.request(A, true, NOW + 29_999));
        assertTrue(c.request(A, true, NOW + 30_000));
    }

    @Test public void failedTileIsRetriedAfterThirtySeconds() {
        TilesCache c = asked(A);
        c.refused(c.disk(), 0, 0, NOW);
        assertFalse(c.request(A, false, NOW + 29_999));
        assertTrue(c.request(A, false, NOW + 30_000));
    }

    @Test public void retryLetsFailedTilesBeRequestedAtOnce() {
        TilesCache c = asked(A, B);
        c.done(c.disk());
        c.failed(c.disk(), TilesCache.RETRY, NOW);
        assertFalse(c.request(A, false, NOW + 1));

        assertTrue(c.retry(NOW + 1));
        assertFalse(c.retry(NOW + 1));
        assertTrue(c.request(A, false, NOW + 1));
    }

    @Test public void retryWithNoFailedTileHasNothingToRedraw() {
        TilesCache c = asked(A);
        assertFalse(c.retry(NOW));
        c.done(c.disk());
        assertFalse(c.retry(NOW));
    }

    @Test public void successClearsAnEarlierFailure() {
        TilesCache c = asked(A);
        c.failed(c.disk(), TilesCache.RETRY, NOW);
        assertTrue(c.request(A, false, NOW + 30_000));
        c.done(c.disk());
        assertTrue(c.request(A, false, NOW + 1));
    }

    /** Only the marks that still hold a tile back are kept, and never more than a thousand. */
    @Test public void marksOfFailedTilesDoNotPileUp() {
        TilesCache c = asked();
        for (int i = 0; i < 100_000; i++) fail(c, i, 0, NOW + i * 1000L);
        assertEquals(30, marks(c, 0, 100_000, NOW + 99_999_000L));

        TilesCache gone = asked();
        for (int i = 0; i < 5000; i++) fail(gone, i, 404, NOW);
        assertEquals(1000, marks(gone, 0, 5000, NOW));
    }

    @Test public void aTileTheServerDoesNotHaveIsLeftAloneForADay() {
        TilesCache c = asked();
        fail(c, A, 404, NOW);
        // A network that comes up does not change that; and the other tiles are asked for as before.
        assertFalse(c.retry(NOW + 1));
        assertFalse(c.request(A, false, NOW + DAY - 1));
        assertTrue(c.request(A, false, NOW + DAY));
        assertTrue(c.request(B, false, NOW));
    }

    @Test public void aServerThatRefusesIsLeftAloneForOneMinuteThenTwiceAsLongEachTime() {
        for (int code : new int[] {401, 403, 429}) {
            TilesCache c = asked();
            long now = NOW;
            for (long wait : new long[] {1, 2, 4, 8, 16, 30, 30}) {
                fail(c, A, code, now);
                assertFalse("asked " + code, asks(c, B, now + wait * MINUTE - 1));
                now += wait * MINUTE;
            }
            assertTrue(c.request(A, false, now));
            c.missing(c.disk(), false, now);
            c.done(c.web());
            // It answered, so the next refusal counts as the first.
            fail(c, A, code, now);
            assertFalse(asks(c, B, now + MINUTE - 1));
            assertTrue(asks(c, B, now + MINUTE));
        }
    }

    @Test public void retryAfterSaysHowLongTheServerIsLeftAlone() {
        for (int code : new int[] {429, 503}) {
            TilesCache c = asked();
            assertTrue(c.request(A, false, NOW));
            c.missing(c.disk(), false, NOW);
            assertTrue(c.refused(c.web(), code, 3_600_000L, NOW));
            assertFalse(c.retry(NOW + 1));
            assertFalse(asks(c, B, NOW + 3_599_999L));
            assertTrue(asks(c, C, NOW + 3_600_000L));
        }
    }

    /** Two requests are out when the first refusal comes. The second is the same one, and what waited is dropped. */
    @Test public void twoRefusalsAtOnceCountAsOne() {
        TilesCache c = asked(A, B, C);
        for (int i = 0; i < 3; i++) c.missing(c.disk(), false, NOW);
        TilesCache.Tile one = c.web(), two = c.web();
        c.refused(one, 429, 0, NOW);
        assertNull(c.web());
        c.refused(two, 429, 0, NOW + 5);
        assertTrue(c.idle());
        assertTrue(asks(c, A, NOW + MINUTE));
    }

    /** Old tiles are still read from the disk and shown while the server is left alone. */
    @Test public void theDiskIsReadWhileTheServerIsLeftAlone() {
        TilesCache c = asked();
        fail(c, A, 429, NOW);
        assertTrue(c.request(B, false, NOW + 1));
        assertEquals(B, c.disk().key);
    }

    @Test public void aBrokenTileDoesNotStopTheOthers() {
        TilesCache c = asked();
        fail(c, A, 500, NOW);
        assertTrue(asks(c, B, NOW + 1));
        assertTrue(c.request(A, false, NOW + 30_000));
    }

    @Test public void anotherSourceStartsWithNothingHeldAgainstIt() {
        TilesCache c = asked();
        fail(c, A, 403, NOW);
        c.reset();
        assertTrue(asks(c, A, NOW));
    }

    @Test public void clearDropsTheRequestsSoTheyCanBeAskedForAgain() {
        TilesCache c = asked(A, B);
        c.clear();
        assertNull(c.disk());
        assertTrue(c.request(A, false, NOW));
        assertTrue(c.request(B, false, NOW));
    }

    /** What a thread was at work on when the map went out of sight: its download stops, and that is no failure. */
    @Test(timeout = 20_000) public void clearStopsTheDownloads() {
        TilesCache c = asked(A);
        c.missing(c.disk(), false, NOW);
        TilesCache.Tile t = c.web();
        c.clear();
        try {
            t.download.load("http://127.0.0.1:1/tile", null, 5000, 1, System.nanoTime() + 15_000_000_000L, 0);
            org.junit.Assert.fail("it was not stopped");
        } catch (IOException e) {
            assertEquals("stopped", e.getMessage());
        }
        assertFalse(c.refused(t, 0, 0, NOW));
        assertFalse(c.done(t));
        assertTrue(c.request(A, false, NOW));
    }

    @Test public void clearKeepsTheRetryDelayOfAFailedTile() {
        TilesCache c = asked(A);
        c.failed(c.disk(), TilesCache.RETRY, NOW);
        c.clear();
        assertFalse(c.request(A, false, NOW + 29_999L));
        assertTrue(c.request(A, false, NOW + 30_000L));
    }

    private static TilesCache asked(long... keys) {
        TilesCache c = new TilesCache();
        for (long k : keys) assertTrue(c.request(k, false, NOW));
        return c;
    }

    /** One tile that is not on the disk and that the server answers with this error. */
    private static void fail(TilesCache c, long key, int code, long now) {
        assertTrue(c.request(key, false, now));
        c.missing(c.disk(), false, now);
        TilesCache.Tile t = c.web();
        assertEquals(key, t.key);
        assertTrue(c.refused(t, code, 0, now));
    }

    /** Whether the server would be asked for this tile, which is not on the disk. */
    private static boolean asks(TilesCache c, long key, long now) {
        c.request(key, false, now);
        TilesCache.Tile t = c.disk();
        if (t == null) return false;
        c.missing(t, false, now);
        TilesCache.Tile w = c.web();
        c.clear();
        return w != null;
    }

    /** How many of these tiles are held back. */
    private static int marks(TilesCache c, int from, int to, long now) {
        int n = 0;
        for (int i = from; i < to; i++) if (!c.request(i, false, now)) n++;
        return n;
    }

    /** Trips of 49 new tiles each used to add up without end, as only every 50th tile written in one run trimmed. */
    @Test public void theFirstTileOfARunTrims() throws IOException {
        File[] byAge = tiles(41);
        new TilesCache().save(new File(tmp.getRoot(), "new"), new byte[] {1});
        assertTrue(new File(tmp.getRoot(), "new").exists());
        assertOldestDeleted(byAge, 12);
    }

    @Test public void savingMakesTheFolderAndTrimsAgainAtTheFiftyFirst() throws IOException {
        TilesCache c = new TilesCache();
        c.save(new File(tmp.getRoot(), "in/first"), new byte[] {1});
        assertEquals(1, new File(tmp.getRoot(), "in/first").length());
        File[] byAge = tiles(41);
        for (int i = 2; i <= 50; i++) c.save(new File(tmp.getRoot(), "n" + i), new byte[] {1});
        assertOldestDeleted(byAge, 0);
        c.save(new File(tmp.getRoot(), "n51"), new byte[] {1});
        assertOldestDeleted(byAge, 12);
    }

    /** Below the limit an old tile stays, to be shown with no network. */
    @Test public void trimKeepsOldTilesBelowTheLimit() throws IOException {
        File old = tile("old", MIB, NOW - 400 * DAY);
        TilesCache.trim(tmp.getRoot());
        assertTrue(old.exists());
    }

    @Test public void eachDateIsReadOnceToTrim() {
        final int n = 2000;
        final int[] reads = {0};
        File folder = new File("many") {
            @Override public File[] listFiles() {
                File[] all = new File[n];
                for (int i = 0; i < n; i++) {
                    final long date = NOW + i * 7919L % n;
                    all[i] = new File("t" + i) {
                        @Override public long length() {
                            return 30 * 1024;
                        }

                        @Override public long lastModified() {
                            reads[0]++;
                            return date;
                        }

                        @Override public boolean delete() {
                            return true;
                        }
                    };
                }
                return all;
            }
        };
        TilesCache.trim(folder);
        assertEquals(n, reads[0]);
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
