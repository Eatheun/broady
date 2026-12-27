package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.github.eatheun.broady.ui.ScreenRoom;

/** The filter, the grid and the marks of its pages on All Apps. */
public class AppsRoomTest {
    private static final float BAR = 96;
    private static final ScreenRoom WIDE = new ScreenRoom(1280, 720 - BAR), SMALL = new ScreenRoom(1024, 600 - BAR);

    @Test public void theFilterStandsInTheTitleRowOfAWideScreen() {
        AppsRoom r = AppsRoom.of(WIDE, false);
        assertEquals(WIDE.title, r.filter, 0);
        assertEquals(204, BAR + r.grid, 0);
        assertEquals("two rows of 184", 368, r.gridH, 0);
        assertEquals(580, BAR + r.marks, 0);
    }

    @Test public void aRowForTheFilterPushesTheGridDown() {
        AppsRoom r = AppsRoom.of(SMALL, true);
        assertEquals(260, BAR + r.grid, 0);
        assertEquals("two rows of 104", 208, r.gridH, 0);
        assertEquals(472, BAR + r.marks, 0);
        assertEquals("a wide screen with a large text size", 276, BAR + AppsRoom.of(WIDE, true).grid, 0);
    }

    /** What takes the finger never lies half under something else that does. */
    @Test public void nothingLiesOverTheNextRow() {
        for (ScreenRoom s : new ScreenRoom[] {WIDE, SMALL}) {
            AppsRoom r = AppsRoom.of(s, true);
            assertTrue(r.filter >= s.title + ScreenRoom.TITLE_H);
            assertTrue(r.grid >= r.filter + ScreenRoom.TITLE_H);
            for (boolean row : new boolean[] {false, true}) {
                r = AppsRoom.of(s, row);
                assertTrue(r.marks >= r.grid + r.gridH && r.marks + AppsRoom.MARKS_H <= s.player);
            }
        }
    }

    @Test public void theGridEndsOverAKeyboard() {
        AppsRoom r = AppsRoom.of(SMALL, true).over(280);
        assertEquals("right under the title row", SMALL.title + ScreenRoom.TITLE_H + 4, r.grid, 0);
        assertTrue(r.marks + AppsRoom.MARKS_H <= 280);
        assertEquals("and no lower than without it", AppsRoom.of(SMALL, true).grid + 208, sum(AppsRoom.of(SMALL, true).over(900)), 0);
    }

    @Test public void aTallKeyboardLeavesARowThatCanBeTapped() {
        assertEquals(84, AppsRoom.of(SMALL, true).over(120).gridH, 0);
    }

    private static float sum(AppsRoom r) {
        return r.grid + r.gridH;
    }
}
