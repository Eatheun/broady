package io.github.eatheun.broady.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The map's rules: the Web Mercator position of a fix, the rule that the map draws again only for a move of at least a
 * pixel, when a fix is saved for the next start, and the muted colours from theme.css.
 */
public class MapRulesTest {
    private static final int ZOOM = 16;
    /** A 256 px tile on the 1280x720 stage at scale 1. */
    private static final double TILE_PX = 256;
    private static final long MINUTE = 60_000L;

    @Test public void memoryHoldsEveryTileTheMapCanDrawWhereverTheCarIs() {
        int[][] sizes = {{1280, 720}, {1024, 600}, {1920, 1080}, {2560, 1440}, {2560, 1600}, {256, 256}, {300, 1}};
        for (int[] s : sizes) {
            for (double ts : new double[] {192, 256, 256.5, 384}) {
                int most = 0;
                for (double a = 0; a < 1; a += 0.01) {
                    for (double b = 0; b < 1; b += 0.01) {
                        int cols = (int) (Math.floor(a + s[0] / ts) - Math.floor(a)) + 1;
                        int rows = (int) (Math.floor(b + s[1] / ts) - Math.floor(b)) + 1;
                        most = Math.max(most, cols * rows);
                    }
                }
                int held = MapRules.tilesHeld(s[0], s[1], ts);
                assertTrue(s[0] + "x" + s[1] + " at " + ts + ": " + held + " held, " + most + " drawn", held > most);
            }
        }
    }

    @Test public void memoryHoldsNoMoreThanOneRowOverTheMap() {
        // 6 x 4 tiles at most, and 6 more: 3.75 MB of plain tiles.
        assertEquals(30, MapRules.tilesHeld(1280, 720, 256));
        assertEquals(0, MapRules.tilesHeld(0, 0, 256));
    }

    @Test public void projectsLikeTheTileServers() {
        // The map's centre is the middle of the middle tiles, and the date line and the poles of the square are edges.
        assertEquals(32768.0, MapRules.tileX(0, ZOOM), 1e-9);
        assertEquals(32768.0, MapRules.tileY(0, ZOOM), 1e-9);
        assertEquals(0.0, MapRules.tileX(-180, ZOOM), 1e-9);
        assertEquals(0.0, MapRules.tileY(85.05112878, ZOOM), 1e-6);
        // The tile with the Greenwich observatory in it at zoom 16, x 32767 (just west of 0) and y 21801, as the
        // slippy map formula in its other form, y = (1 - asinh(tan(lat)) / pi) / 2 * 2^zoom, gives it.
        assertEquals(32767, (int) Math.floor(MapRules.tileX(-0.0015, ZOOM)));
        assertEquals(21801, (int) Math.floor(MapRules.tileY(51.4779, ZOOM)));
    }

    @Test public void staysOnTheMapPastTheMercatorEdge() {
        assertEquals(MapRules.tileY(85.05112878, ZOOM), MapRules.tileY(90, ZOOM), 1e-9);
        assertEquals(MapRules.tileY(-85.05112878, ZOOM), MapRules.tileY(-90, ZOOM), 1e-9);
        assertFalse(Double.isNaN(MapRules.tileY(90, ZOOM)));
    }

    /** GPS jitter while parked moves a fix by well under a metre, which at zoom 16 is under a pixel: no new frame. */
    @Test public void aMoveUnderAPixelDrawsNothing() {
        double lat = 52.5163, lon = 13.3777;
        double x = MapRules.tileX(lon, ZOOM), y = MapRules.tileY(lat, ZOOM);
        // About 0.5 m north and 0.3 m east: a pixel there is about 1.45 m.
        assertFalse(MapRules.moved(x, y, MapRules.tileX(lon + 0.000005, ZOOM), MapRules.tileY(lat + 0.000005, ZOOM),
                TILE_PX));
        assertFalse(MapRules.moved(x, y, x, y, TILE_PX));
    }

    @Test public void aMoveOfAPixelDrawsAgain() {
        double x = 1000, y = 2000;
        assertTrue(MapRules.moved(x, y, x + 1 / TILE_PX, y, TILE_PX));
        assertTrue(MapRules.moved(x, y, x, y - 1 / TILE_PX, TILE_PX));
        assertFalse(MapRules.moved(x, y, x + 0.99 / TILE_PX, y - 0.99 / TILE_PX, TILE_PX));
        // The same move on a smaller screen is fewer pixels.
        assertFalse(MapRules.moved(x, y, x + 1 / TILE_PX, y, TILE_PX * 0.9));
        // Ten metres on the road, about seven pixels at 52 degrees north.
        double lat = 52.5163, lon = 13.3777;
        assertTrue(MapRules.moved(MapRules.tileX(lon, ZOOM), MapRules.tileY(lat, ZOOM), MapRules.tileX(lon, ZOOM),
                MapRules.tileY(lat + 0.00009, ZOOM), TILE_PX));
    }

    @Test public void measuresShortDistances() {
        // A thousandth of a degree of latitude is about 111 m anywhere; of longitude, half that at 60 degrees.
        assertEquals(111.2, MapRules.metres(10, 20, 10.001, 20), 0.1);
        assertEquals(55.6, MapRules.metres(60, 20, 60, 20.001), 0.1);
        assertEquals(0.0, MapRules.metres(1, 2, 1, 2), 1e-9);
    }

    @Test public void theFirstFixOfARunIsSavedAtOnce() {
        assertTrue(MapRules.saveDue(0, 0, 0, 0, 0, 5_000L));
        assertTrue(MapRules.saveDue(52.5, 13.4, 0, 52.5, 13.4, 1L));
    }

    /** A parked car, or one creeping in traffic, rewrites nothing; a car on the move saves at most twice a minute. */
    @Test public void aFixIsSavedAgainOnlyWhenFarAndLateEnough() {
        long at = 10 * MINUTE;
        // 111 m away, but only 29 s later.
        assertFalse(MapRules.saveDue(10, 20, at, 10.001, 20, at + 29_999L));
        assertTrue(MapRules.saveDue(10, 20, at, 10.001, 20, at + 30_000L));
        // An hour later, but only about 44 m away.
        assertFalse(MapRules.saveDue(10, 20, at, 10.0004, 20, at + 60 * MINUTE));
        assertTrue(MapRules.saveDue(10, 20, at, 10.00045, 20, at + 60 * MINUTE));
    }

    /** The colour a 0xRRGGBB pixel becomes under the matrix, as Android's ColorMatrix works it out, clamped. */
    private static int apply(float[] m, int rgb) {
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF, out = 0;
        for (int c = 0; c < 3; c++) {
            float v = m[c * 5] * r + m[c * 5 + 1] * g + m[c * 5 + 2] * b + m[c * 5 + 4];
            out = out << 8 | Math.max(0, Math.min(255, Math.round(v)));
        }
        return out;
    }

    @Test public void opaqueInkDrawsTilesInTheTwoThemeColours() {
        float[] m = MapRules.muted(0xFFF2EFE9, 0xFF5E5850);
        assertEquals(0xF2EFE9, apply(m, 0xFFFFFF));
        assertEquals(0x5E5850, apply(m, 0x000000));
        // A colour lands between them by its brightness alone: a grey and a blue of the same brightness match.
        assertNear(apply(m, 0x7F7F7F), apply(m, 0x6480C8), 1);
        // Alpha is left alone.
        assertEquals(1f, m[18], 0f);
        assertEquals(0f, m[15] + m[16] + m[17] + m[19], 0f);
    }

    /** The night look turns light tiles dark: their light parts take the dark map colour, their dark parts the ink. */
    @Test public void theNightColoursTurnLightTilesDark() {
        float[] m = MapRules.muted(0xFF262A33, 0xFFA7ACB8);
        assertEquals(0x262A33, apply(m, 0xFFFFFF));
        assertEquals(0xA7ACB8, apply(m, 0x000000));
    }

    @Test public void transparentInkLeavesTilesAsTheyAre() {
        float[] identity = {1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0};
        assertArrayEquals(identity, MapRules.muted(0xFFF2EFE9, 0x005E5850), 0f);
    }

    @Test public void halfInkKeepsHalfOfTheTilesOwnColour() {
        float[] m = MapRules.muted(0xFFFFFFFF, 0x80000000);
        // White and black ink alone would turn pure red into its brightness, 54; half of that and half of 255.
        assertNear(0x9A1B1B, apply(m, 0xFF0000), 1);
    }

    /** Two 0xRRGGBB colours whose red, green and blue each differ by at most {@code most}. */
    private static void assertNear(int expected, int actual, int most) {
        for (int shift = 0; shift <= 16; shift += 8) {
            int d = Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF));
            assertTrue(String.format("%06X is not %06X", actual, expected), d <= most);
        }
    }

    /** The last tile asked for is fetched first, so the one under the car must come last and the corners first. */
    @Test public void theCarsOwnTileIsAskedForLast() {
        // A 1280x624 map: 6 by 4 tiles, the car at 3.7, 1.9 from its corner.
        int[] order = MapRules.nearestLast(6, 4, 3.7, 1.9);
        assertEquals(24, order.length);
        assertEquals(1 * 6 + 3, order[23]);
        assertEquals(2 * 6 + 3, order[22]);
        assertEquals(3 * 6, order[0]);
        boolean[] seen = new boolean[24];
        double before = Double.MAX_VALUE;
        for (int i : order) {
            assertFalse(seen[i]);
            seen[i] = true;
            double far = Math.hypot(i % 6 + 0.5 - 3.7, i / 6 + 0.5 - 1.9);
            assertTrue(far <= before);
            before = far;
        }
        assertEquals(0, MapRules.nearestLast(6, 0, 1, 1).length);
    }

    /** Solid at 1280x720, below its bar: next turn and speed on the left, media and shortcuts on the right. */
    @Test public void theCreditKeepsClearOfTheCards() {
        float[] cards = {16, 16, 316, 206, 16, 222, 316, 412, 859, 16, 1264, 309, 859, 325, 1264, 618};
        assertClear(1280, 634, 230, 14, cards, 16);
        assertEquals(6, MapRules.credit(1280, 634, 230, 14, 6, 6, false, cards)[0], 0);
    }

    /** Solid at 1024x600: cards in both bottom corners, so the credit goes between them. */
    @Test public void theCreditGoesBetweenTwoCards() {
        float[] cards = {16, 16, 336, 170, 688, 350, 1008, 498, 604, 16, 1008, 334, 16, 186, 336, 498};
        float[] at = MapRules.credit(1024, 514, 230, 14, 6, 6, false, cards);
        assertClear(1024, 514, 230, 14, cards, 16);
        assertEquals(688 - 6 - 230, at[0], 0);
        // The turn card is there only on a route; the credit stays where it was.
        assertArrayEquals(at, MapRules.credit(1024, 514, 230, 14, 6, 6, false, java.util.Arrays.copyOfRange(cards, 4, 16)), 0);
        assertEquals(514 - 6 - 14, at[1], 0);
    }

    /** The smallest drive card, 200 high, leaves 12 units above its turn box and below its trip. */
    @Test public void theCreditFitsTheStripOfTheSmallestDriveCard() {
        assertClear(324, 180, 230, 12, new float[] {12, 12, 268, 116, 12, 120, 312, 168}, 8);
    }

    /** The drive card's own map on a route: the turn box at the top left, the trip along the bottom. */
    @Test public void theCreditGoesBetweenTheTurnBoxAndTheTrip() {
        assertClear(438, 270, 230, 14, new float[] {12, 12, 312, 182, 12, 210, 426, 258}, 8);
    }

    @Test public void theCreditStartsInTheEndCornerOfAnOpenMap() {
        assertArrayEquals(new float[] {1044, 614}, MapRules.credit(1280, 634, 230, 14, 6, 6, false, new float[0]), 0);
        assertArrayEquals(new float[] {6, 614}, MapRules.credit(1280, 634, 230, 14, 6, 6, true, new float[0]), 0);
    }

    /** Nowhere is free: it is on the map all the same. */
    @Test public void theCreditOfACoveredMapStaysOnIt() {
        float[] at = MapRules.credit(300, 200, 230, 14, 6, 6, false, new float[] {0, 0, 300, 150, 0, 150, 300, 200});
        assertTrue(at[0] >= 0 && at[0] + 230 <= 300 && at[1] >= 0 && at[1] + 14 <= 200);
        assertEquals(0, MapRules.credit(100, 50, 230, 14, 6, 6, false, new float[0])[0], 0);
    }

    private static void assertClear(float w, float h, float tw, float th, float[] over, int values) {
        for (boolean rtl : new boolean[] {false, true}) {
            float[] at = MapRules.credit(w, h, tw, th, 6, 6, rtl, over);
            assertTrue(at[0] >= 0 && at[0] + tw <= w && at[1] >= 0 && at[1] + th <= h);
            for (int i = 0; i < values; i += 4) {
                assertTrue("covered by " + i / 4, at[0] + tw <= over[i] || at[0] >= over[i + 2]
                        || at[1] + th <= over[i + 1] || at[1] >= over[i + 3]);
            }
        }
    }
}
