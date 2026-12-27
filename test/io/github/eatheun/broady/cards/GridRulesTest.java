package io.github.eatheun.broady.cards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The app grid turns its page the way the finger went, and a key goes from page to page along the row. */
public class GridRulesTest {
    private static final float WIDTH = 1128;

    private static int turn(float dx, float vx) {
        return GridRules.turn(dx, vx, WIDTH);
    }

    /** The line of a name, at the normal and at the large text size. */
    private static final float LINE = 28.8f, LARGE_LINE = 34.56f;

    /** Rows of the screen 1280x720 with the filter in the title row, and of 1024x600 with a row for it. */
    @Test public void anIconIsAsLargeAsItsRowLetsIt() {
        assertEquals(92, GridRules.icon(184, LINE));
        assertEquals(92, GridRules.icon(300, LINE));
        assertEquals(80, GridRules.icon(148, LARGE_LINE));
        assertEquals(60, GridRules.icon(104, LINE));
        assertEquals(56, GridRules.icon(104, LARGE_LINE));
    }

    @Test public void anAppHasTheSameAirOverItsIconAndUnderItsName() {
        assertEquals(14 + 92 + 14 + LINE + 14, GridRules.high(184, LINE), 1e-3f);
        assertEquals(4 + 60 + 4 + LINE + 4, GridRules.high(104, LINE), 1e-3f);
    }

    /** Whatever the height of a row, an app stays inside it, and its icon can still be told from others. */
    @Test public void anAppStaysInItsRow() {
        for (float row = 84; row < 400; row++) {
            for (float line : new float[] {LINE, LARGE_LINE}) {
                assertTrue(row + " high", GridRules.high(row, line) <= row);
                assertTrue(row + " high", GridRules.icon(row, line) + line + GridRules.air(row) <= row);
                assertTrue(row + " high", GridRules.icon(row, line) >= 36);
            }
        }
    }

    @Test public void aSlowDragTurnsFromAQuarterPage() {
        assertEquals(1, turn(-300, 0));
        assertEquals(-1, turn(300, 0));
        assertEquals(0, turn(-250, -100));
        assertEquals(0, turn(250, 100));
    }

    @Test public void aFlingTurnsAfterAShortDrag() {
        assertEquals(1, turn(-60, -1500));
        assertEquals(-1, turn(60, 1500));
    }

    /** Dragged past a quarter page one way and flung back the other: neither the page dragged to nor the one behind. */
    @Test public void aFlingBackStays() {
        assertEquals(0, turn(-400, 1500));
        assertEquals(0, turn(400, -1500));
        assertEquals(0, turn(-60, 1500));
    }

    /** Dragged one way, then flung past where the finger came down: the page goes with the fling. */
    @Test public void aFlingPastTheStartTurnsWithTheFling() {
        assertEquals(1, turn(-20, -1500));
        assertEquals(-1, turn(20, 1500));
    }

    @Test public void aKeyGoesAlongTheRow() {
        assertEquals(1, GridRules.beside(0, 1, 30, 12));
        assertEquals(0, GridRules.beside(1, -1, 30, 12));
        assertEquals(10, GridRules.beside(11, -1, 30, 12));
    }

    @Test public void aKeyAtTheEndOfARowGoesToTheSameRowOfTheNextPage() {
        assertEquals(12, GridRules.beside(5, 1, 30, 12));
        assertEquals(18, GridRules.beside(11, 1, 30, 12));
        assertEquals(5, GridRules.beside(12, -1, 30, 12));
        assertEquals(11, GridRules.beside(18, -1, 30, 12));
    }

    /** The last page may have nothing on its second row. */
    @Test public void aKeyGoesToTheFirstAppWhenTheRowIsEmptyThere() {
        assertEquals(24, GridRules.beside(23, 1, 27, 12));
    }

    @Test public void aKeyLeavesTheGridAtItsEnds() {
        assertEquals(-1, GridRules.beside(0, -1, 30, 12));
        assertEquals(-1, GridRules.beside(6, -1, 30, 12));
        assertEquals(-1, GridRules.beside(29, 1, 30, 12));
        assertEquals(-1, GridRules.beside(26, 1, 27, 12));
        assertEquals(-1, GridRules.beside(5, 1, 12, 12));
    }

    /** While the keyboard is up a page has one row. */
    @Test public void aKeyGoesFromPageToPageOfOneRow() {
        assertEquals(6, GridRules.beside(5, 1, 14, 6));
        assertEquals(5, GridRules.beside(6, -1, 14, 6));
        assertEquals(-1, GridRules.beside(13, 1, 14, 6));
    }
}
