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
        for (int code : new int[] {401, 429}) {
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

    /** The driver opens another app and comes back: the memory was freed, and the old tile must show again at once. */
    @Test public void anOldTileComesBackFromTheDiskWhileTheServerIsLeftAlone() {
        for (int code : new int[] {0, 403, 404, 429, 500}) {
            TilesCache c = asked(A);
            c.missing(c.disk(), true, NOW);
            assertTrue(c.refused(c.web(), code, 0, NOW));
            for (int times = 1; times <= 3; times++) {
                c.clear();
                assertTrue("after " + code, c.request(A, false, NOW + times));
                c.missing(c.disk(), true, NOW + times);
                assertNull(c.web());
                assertTrue(c.idle());
                // It is in memory again: nothing is left to do for it, however often the map draws.
                assertFalse(c.request(A, true, NOW + times));
            }
        }
    }

    @Test public void readingAnOldTileAgainDoesNotPutItsRetryOff() {
        TilesCache c = asked(A);
        c.missing(c.disk(), true, NOW);
        c.refused(c.web(), 0, 0, NOW);
        assertTrue(c.request(A, false, NOW + 20_000));
        c.missing(c.disk(), true, NOW + 20_000);
        assertFalse(c.request(A, true, NOW + 29_999));
        assertTrue(c.request(A, true, NOW + 30_000));
        assertEquals(A, c.web().key);
    }

    /** One the server was never asked for, as it was refusing already. */
    @Test public void anOldTileFirstReadInAPauseComesBackToo() {
        TilesCache c = asked();
        fail(c, B, 429, NOW);
        for (int times = 1; times <= 3; times++) {
            assertTrue(c.request(A, false, NOW + times));
            c.missing(c.disk(), true, NOW + times);
            assertNull(c.web());
        }
        assertTrue(c.request(A, true, NOW + MINUTE));
        assertEquals(A, c.web().key);
    }

    @Test public void aTileKnownNotToBeOnTheDiskIsNotLookedForAtEachDraw() {
        TilesCache c = asked();
        fail(c, B, 429, NOW);
        assertTrue(c.request(A, false, NOW + 1));
        c.missing(c.disk(), false, NOW + 1);
        assertFalse(c.request(A, false, NOW + 2));

        // Android emptied the disk cache after the tile failed: one look finds that out.
        c = asked(A);
        c.missing(c.disk(), true, NOW);
        c.refused(c.web(), 0, 0, NOW);
        assertTrue(c.request(A, false, NOW + 1));
        c.missing(c.disk(), false, NOW + 1);
        assertFalse(c.request(A, false, NOW + 2));
        assertTrue(c.request(A, false, NOW + 30_000));
    }

    /** Low memory freed the picture while the tile still waits for a slow server: it must not stay blank until then. */
    @Test public void anOldTileFreedWhileItWaitsIsReadAgain() {
        TilesCache c = asked();
        assertTrue(c.request(A, true, NOW));
        assertTrue(c.request(A, false, NOW));
        TilesCache.Tile t = c.disk();
        assertEquals(A, t.key);
        assertNull(c.web());
        c.missing(t, true, NOW);
        assertEquals(A, c.web().key);
        assertNull(c.web());
    }

    @Test(timeout = 20_000) public void anOldTileFreedWhileItIsDownloadedIsReadAgain() {
        TilesCache c = asked();
        assertTrue(c.request(A, true, NOW));
        TilesCache.Tile first = c.web();
        assertTrue(c.request(A, false, NOW));
        assertEquals(A, c.disk().key);
        assertStopped(first);
        assertFalse(c.refused(first, 0, 0, NOW));
        assertFalse(c.request(A, false, NOW));
    }

    /** The map can draw between the read of an old tile and its picture coming to the main thread. */
    @Test public void anOldTileOnItsWayToTheMapIsNotReadTwice() {
        TilesCache c = asked(A);
        TilesCache.Tile t = c.disk();
        c.missing(t, true, NOW);
        assertFalse(c.request(A, false, NOW));
        assertNull(c.disk());
        t.shown = true;
        assertTrue(c.request(A, false, NOW));
        assertEquals(A, c.disk().key);
    }

    /** Some servers answer 403 for a tile they do not have. */
    @Test public void oneForbiddenTileDoesNotStopTheOthers() {
        TilesCache c = asked();
        fail(c, A, 403, NOW);
        assertTrue(asks(c, B, NOW + 1));
        // It waits for longer than the longest pause, or it would be the first one asked for after each.
        assertFalse(c.retry(NOW + 1));
        assertFalse(c.request(A, false, NOW + 30 * MINUTE + 1));
        assertTrue(c.request(A, false, NOW + 60 * MINUTE));
    }

    @Test public void aForbiddenTileWaitsLongerThanTheServerAskedFor() {
        TilesCache c = asked(A);
        c.missing(c.disk(), false, NOW);
        assertTrue(c.refused(c.web(), 403, DAY, NOW));
        assertTrue(asks(c, B, NOW + 1));
        assertFalse(c.request(A, false, NOW + DAY));
    }

    /** The first draw of a parked car's map, 9 by 6 tiles, at the edge of a source that answers 403 past it. */
    @Test public void aMapAtTheEdgeOfItsSourceGetsEveryTileThereIs() {
        for (int edge = 4; edge < 9; edge++) {
            TilesCache c = asked();
            c.fit(54);
            for (int i : MapRules.nearestLast(9, 6, 3.6, 3.3)) c.request(i, false, NOW);
            int[] got = drain(c, edge, NOW);
            assertEquals("tiles west of column " + edge, edge * 6, got[0]);
        }
    }

    @Test public void forbiddenTilesWithNoTileInBetweenAreARefusal() {
        TilesCache c = asked();
        fail(c, 100, 403, NOW);
        long now = NOW;
        int key = 101;
        for (long wait : new long[] {1, 2, 4, 8, 16, 30, 30}) {
            fail(c, key++, 403, now);
            assertFalse(asks(c, B, now + wait * MINUTE - 1));
            now += wait * MINUTE;
        }
        // A tile came, so the next one that is forbidden stands alone again.
        assertTrue(c.request(C, false, now));
        c.missing(c.disk(), false, now);
        c.done(c.web());
        fail(c, key, 403, now);
        assertTrue(asks(c, B, now));
    }

    /** A new column of tiles comes on the map every 5 seconds, and the map draws every second. */
    @Test public void aServerThatForbidsEverythingIsHardlyAsked() {
        // Two at a time: one tile held back, the refusal and one that was out already, then two after a minute's pause.
        int asked = drive(asked(), 90);
        assertTrue("asked " + asked + " times in 90 s", asked <= 5);

        // The same when it has sent tiles before, as when a key runs out on the way.
        TilesCache c = asked(A);
        c.missing(c.disk(), false, NOW);
        c.done(c.web());
        asked = drive(c, 3600);
        assertTrue("asked " + asked + " times in an hour", asked <= 20);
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
        fail(c, B, 403, NOW);
        assertFalse(asks(c, C, NOW));
        c.reset();
        assertTrue(asks(c, A, NOW));
        fail(c, B, 403, NOW);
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
        assertStopped(t);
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

    private static void assertStopped(TilesCache.Tile t) {
        try {
            t.download.load("http://127.0.0.1:1/tile", null, 5000, 1, System.nanoTime() + 15_000_000_000L, 0);
            org.junit.Assert.fail("it was not stopped");
        } catch (IOException e) {
            assertEquals("stopped", e.getMessage());
        }
    }

    /**
     * Two downloads at a time until nothing waits: the server has the tiles west of column {@code edge} of 9 and answers
     * 403 for the rest. Returns how many tiles came, and how many were asked for.
     */
    private static int[] drain(TilesCache c, int edge, long now) {
        for (TilesCache.Tile t; (t = c.disk()) != null; ) c.missing(t, false, now);
        int came = 0, asked = 0;
        java.util.ArrayDeque<TilesCache.Tile> out = new java.util.ArrayDeque<>();
        while (true) {
            for (TilesCache.Tile t; out.size() < 2 && (t = c.web()) != null; asked++) out.add(t);
            if (out.isEmpty()) return new int[] {came, asked};
            TilesCache.Tile t = out.remove();
            if (t.key % 9 >= edge) c.refused(t, 403, 0, now);
            else if (c.done(t)) came++;
        }
    }

    /** How often a server that answers 403 for everything is asked in a drive of so many seconds. */
    private static int drive(TilesCache c, int seconds) {
        int asked = 0;
        for (int s = 0; s < seconds; s++) {
            for (int i = 0; i < 24; i++) c.request(1000 + s / 5 * 4 + i, false, NOW + s * 1000L);
            asked += drain(c, 0, NOW + s * 1000L)[1];
        }
        return asked;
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
