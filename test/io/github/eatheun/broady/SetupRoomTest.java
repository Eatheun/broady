package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SetupRoomTest {
    @Test public void aLargeScreenHasMoreAirAndHigherRows() {
        SetupRoom r = new SetupRoom(1280, 720, 3);
        assertEquals(1152, r.wide, 0);
        assertEquals(84, r.row, 0);
        assertEquals(404, r.tiles, 0);
        assertEquals(298, r.tileW, 0);
        assertEquals(276, r.tileH, 0);
    }

    @Test public void aSmallScreenKeepsRowsAFingerHits() {
        SetupRoom r = new SetupRoom(1024, 600, 3);
        assertEquals(960, r.wide, 0);
        assertEquals(76, r.row, 0);
        assertEquals(352, r.tiles, 0);
        assertEquals(245, r.tileW, 0);
        assertEquals(228, r.tileH, 0);
    }

    @Test public void theButtonHasItsPlaceBesideTheLayouts() {
        for (int[] size : new int[][] {{1280, 720}, {1024, 600}, {1920, 720}, {1280, 480}}) {
            SetupRoom r = new SetupRoom(size[0], size[1], 3);
            float layouts = SetupRoom.TILES * (r.tileW + SetupRoom.GAP);
            assertTrue(size[0] + "x" + size[1], layouts + r.done <= r.wide);
            assertTrue(size[0] + "x" + size[1], r.tileH >= 100);
        }
    }
}
