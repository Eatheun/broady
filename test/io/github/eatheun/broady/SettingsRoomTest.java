package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The room of Settings beside each shell: all of a page is in sight where that is possible, and rows stay high enough. */
public class SettingsRoomTest {
    /** Beside a top bar 96 units deep, on 1280x720 and on 1024x600. */
    private final SettingsRoom large = new SettingsRoom(1248, 720 - 96), small = new SettingsRoom(992, 600 - 96);
    /** Over a bar 104 units deep along the foot, on the same two screens. */
    private final SettingsRoom dock = new SettingsRoom(1248, 720 - 104), smallDock = new SettingsRoom(992, 600 - 104);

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
        assertEquals(8, dock.air);
        assertTrue(firstPage(dock) + SettingsRoom.GAP <= dock.h);
    }

    @Test public void aPageOfFiveRowsIsAlwaysWhole() {
        assertEquals(92, large.row(5));
        assertEquals(76, small.row(5));
        assertEquals(76, smallDock.row(5));
        for (SettingsRoom r : new SettingsRoom[] {large, small, dock, smallDock, new SettingsRoom(888, 600)}) {
            int high = fiveRows(r), foot = SettingsRoom.foot(high, (int) r.h, 16);
            assertTrue(high + " and " + foot + " of " + r.h, foot >= 8 && high + foot <= r.h);
        }
    }

    @Test public void theAirUnderAPageGivesWayBeforeThePageScrolls() {
        assertEquals(16, SettingsRoom.foot(480, 496, 16));
        assertEquals(15, SettingsRoom.foot(481, 496, 16));
        assertEquals(8, SettingsRoom.foot(488, 496, 16));
        assertEquals(0, SettingsRoom.foot(496, 496, 16));
        // What scrolls anyway has all of it at its end.
        assertEquals(16, SettingsRoom.foot(497, 496, 16));
    }

    @Test public void aRowIsNeverLowerThanAFinger() {
        assertEquals(SettingsRoom.ROW, small.row(9));
        assertEquals(SettingsRoom.HIGH_ROW, large.row(1));
    }

    @Test public void theTitleIsInTheSamePlaceOnEveryPage() {
        assertPlaces(large, 16, 100, 108);
        assertPlaces(small, 8, 92, 92);
        assertPlaces(dock, 8, 92, 92);
        assertPlaces(smallDock, 8, 92, 92);
    }

    /** Where the title row starts, and the cards of the first page and of the others. */
    private static void assertPlaces(SettingsRoom r, int title, int first, int others) {
        assertEquals(title, r.air);
        assertEquals(first, r.firstTop());
        assertEquals(others, r.pageTop());
    }

    @Test public void faintButtonsHaveLessAirOnlyInNarrowCards() {
        assertFalse(large.tight());
        assertTrue(small.tight());
    }

    @Test public void twoCardsStandSideBySideWhereEachIsWideEnough() {
        assertTrue(small.two(480));
        assertTrue(small.two(488));
        assertFalse(small.two(489));
        // Beside a bar down the side of 1024x600 there is room for one only.
        assertFalse(new SettingsRoom(888, 600).two(480));
    }
}
