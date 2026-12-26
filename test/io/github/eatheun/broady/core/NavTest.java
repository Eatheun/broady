package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The held turn instruction: which reposts count as unchanged, and when the cards are told to redraw. */
public class NavTest {
    private int redraws;
    private final Nav.Listener card = () -> redraws++;

    @Before public void start() {
        Nav.clear();
        Nav.add(card);
    }

    @After public void stop() {
        Nav.remove(card);
        Nav.clear();
    }

    @Test public void theSameTextIsUnchanged() {
        // A navigation app reposts the same instruction every second; the listener must skip it.
        Nav.set("300 m", "Turn right", "12 min", null, null);
        assertTrue(Nav.unchanged("300 m", "Turn right", "12 min", null));
        Nav.set("300 m", null, null, null, null);
        assertTrue(Nav.unchanged("300 m", null, null, null));
    }

    @Test public void anySingleChangedTextIsAChange() {
        Nav.set("300 m", "Turn right", "12 min", null, null);
        assertFalse(Nav.unchanged("200 m", "Turn right", "12 min", null));
        assertFalse(Nav.unchanged("300 m", "Turn left", "12 min", null));
        assertFalse(Nav.unchanged("300 m", "Turn right", "11 min", null));
        assertFalse(Nav.unchanged("300 m", null, "12 min", null));
        assertFalse(Nav.unchanged("300 m", "Turn right", null, null));
    }

    /** Tinted in one colour, an icon with a solid background would be a blot, so it keeps its own colours. */
    @Test public void anIconWithASolidBackgroundIsAPicture() {
        int clear = 0x00FFFFFF, solid = 0xFFFFFFFF;
        assertTrue("a square", Nav.filled(128, 128, (x, y) -> solid));
        assertTrue("a disc", Nav.filled(128, 128, (x, y) -> Math.hypot(x - 63.5, y - 63.5) < 64 ? solid : clear));
        assertFalse("nothing at all", Nav.filled(128, 128, (x, y) -> clear));
        assertFalse("a thick arrow", Nav.filled(96, 96, (x, y) ->
                x >= 36 && x < 60 && y > 40 || y <= 40 && Math.abs(x - 48) < y ? solid : clear));
        assertTrue("smaller than the places looked at", Nav.filled(4, 4, (x, y) -> solid));
    }

    @Test public void nothingIsUnchangedOnceCleared() {
        Nav.set("300 m", "Turn right", "12 min", null, null);
        Nav.clear();
        assertFalse(Nav.unchanged("300 m", "Turn right", "12 min", null));
        assertFalse(Nav.unchanged(null, null, null, null));
    }

    @Test public void cardsRedrawForEachInstructionAndOnceWhenItEnds() {
        Nav.set("300 m", "Turn right", "12 min", null, null);
        assertEquals(1, redraws);
        Nav.set("200 m", "Turn right", "12 min", null, null);
        assertEquals(2, redraws);
        Nav.clear();
        Nav.clear();
        assertEquals(3, redraws);
    }
}
