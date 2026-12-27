package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The room of Settings beside each shell: all of a page is in sight where that is possible, and rows stay high enough. */
public class SettingsRoomTest {
    /** Beside a top bar 96 units deep, on 1280x720 and on 1024x600. */
    private final SettingsRoom large = new SettingsRoom(1248, 720 - 96), small = new SettingsRoom(992, 600 - 96);

    /** How far down the first page reaches: two cards with six rows under each other. */
    private static int firstPage(SettingsRoom r) {
        return r.firstTop() + 6 * SettingsRoom.ROW + 2 * 16 + SettingsRoom.GAP;
    }

    private static int fiveRows(SettingsRoom r) {
        return r.pageTop() + 5 * r.row(5) + 16;
    }

    @Test public void theFirstPageIsWholeWhereItFits() {
        assertEquals(16, large.air);
        assertEquals(100, large.firstTop());
        assertEquals(604, firstPage(large));
        // With a bar 104 deep along the foot there is room for all of it only with less air over the title.
        SettingsRoom dock = new SettingsRoom(1248, 720 - 104);
        assertEquals(8, dock.air);
        assertTrue(firstPage(dock) + SettingsRoom.GAP <= dock.h);
    }

    @Test public void aPageOfFiveRowsIsAlwaysWhole() {
        assertEquals(92, large.row(5));
        assertEquals(76, small.row(5));
        for (SettingsRoom r : new SettingsRoom[] {large, small, new SettingsRoom(1248, 616), new SettingsRoom(888, 600)}) {
            assertTrue(fiveRows(r) + " of " + r.h, fiveRows(r) + SettingsRoom.GAP <= r.h);
        }
    }

    @Test public void aRowIsNeverLowerThanAFinger() {
        assertEquals(SettingsRoom.ROW, small.row(9));
        assertEquals(SettingsRoom.HIGH_ROW, large.row(1));
    }

    @Test public void theTitleIsInTheSamePlaceOnEveryPage() {
        for (SettingsRoom r : new SettingsRoom[] {large, small}) {
            assertEquals(r.air + SettingsRoom.ROW + 8, r.firstTop());
            assertEquals(r.air + SettingsRoom.ROW + r.air, r.pageTop());
        }
    }

    @Test public void twoCardsStandSideBySideWhereEachIsWideEnough() {
        assertTrue(small.two(480));
        assertTrue(small.two(488));
        assertFalse(small.two(489));
        // Beside a bar down the side of 1024x600 there is room for one only.
        assertFalse(new SettingsRoom(888, 600).two(480));
    }
}
