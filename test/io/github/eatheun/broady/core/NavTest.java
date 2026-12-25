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
