package io.github.eatheun.broady.arcade;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The distance to the next turn beside a game must show whole at the normal text size, or it loses its unit, and be 32
 * units or larger, as docs/VISION.md asks of driving text. The widths are the advance widths of Roboto Bold, from the
 * hmtx table of Roboto-Bold.ttf in AOSP platform/external/roboto-fonts (android10-release): 2048 units to the em.
 */
public class TurnRowTest {
    private static final String CHARS = " ,.0123456789fkmti";
    private static final int[] ADVANCE = {510, 501, 596, 1175, 1175, 1175, 1175, 1175, 1175, 1175, 1175, 1175, 1175,
        734, 1094, 1773, 692, 543};
    private static final String[] FAR = {"500 m", "1000 m", "1.24 km", "12.5 km", "1,24 km", "125 km", "1,200 ft",
        "0.75 mi"};
    /** The room inside the panel on a screen narrower than 1200 units, and on a wider one. */
    private static final float THIN = 232 - 2 * 16, WIDE = 360 - 2 * 24;

    private static float width(String s, float size) {
        int units = 0;
        for (char ch : s.toCharArray()) units += ADVANCE[CHARS.indexOf(ch)];
        return units / 2048f * size;
    }

    private static void showsEveryDistance(TurnRow row) {
        assertTrue("driving text of " + row.size, row.size >= 32);
        for (String far : FAR) {
            float need = width(far, row.size);
            assertTrue(far + " needs " + need + " of " + row.words, need <= row.words);
        }
    }

    @Test public void theDistanceShowsWithItsUnitOnANarrowScreen() {
        showsEveryDistance(new TurnRow(true, THIN));
    }

    @Test public void theDistanceShowsWithItsUnitOnAWideScreen() {
        showsEveryDistance(new TurnRow(false, WIDE));
    }

    private static void keepsApart(TurnRow row, float room) {
        assertTrue(row.arrowX > 0);
        assertTrue("the arrow is " + row.arrow, row.arrow >= 44);
        assertTrue(row.arrowX + row.arrow < row.wordsX);
        assertTrue(row.wordsX + row.words < room);
    }

    @Test public void theArrowAndTheWordsKeepApartInsideTheBox() {
        keepsApart(new TurnRow(true, THIN), THIN);
        keepsApart(new TurnRow(false, WIDE), WIDE);
    }
}
