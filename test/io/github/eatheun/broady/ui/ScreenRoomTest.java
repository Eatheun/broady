package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The title, the content and the mini player of a screen beside the shell. */
public class ScreenRoomTest {
    /** Under a bar across the top, which takes 96 of the window. */
    private static final float BAR = 96;

    @Test public void aWideScreenHasAirAroundItsTitle() {
        ScreenRoom r = new ScreenRoom(1280, 720 - BAR);
        assertFalse(r.tight);
        assertEquals(1248, r.wide, 0);
        assertEquals(112, BAR + r.title, 0);
        assertEquals(204, BAR + r.content, 0);
        assertEquals(616, BAR + r.player, 0);
    }

    @Test public void aNarrowScreenHasLess() {
        ScreenRoom r = new ScreenRoom(1024, 600 - BAR);
        assertTrue(r.tight);
        assertEquals(104, BAR + r.title, 0);
        assertEquals(188, BAR + r.content, 0);
        assertEquals(496, BAR + r.player, 0);
    }

    @Test public void soDoesALowOneHoweverWideItIs() {
        assertTrue(new ScreenRoom(1600, 600 - BAR).tight);
        assertFalse("a shell down the side leaves enough", new ScreenRoom(1176, 720).tight);
    }
}
