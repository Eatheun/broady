package io.github.eatheun.kit;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** A larger text size in a line that has only so much room. */
public class TextFitTest {
    @Test public void aLineWithRoomGetsTheLargerSize() {
        assertEquals(30, TextFit.size(24, 30, 200, 200), 0);
    }

    @Test public void aLineTooWideIsHeldBackUntilItFits() {
        assertEquals(27, TextFit.size(24, 30, 200, 180), 1e-4f);
    }

    /** The end of such a line is cut: smaller than normal could not be read while driving. */
    @Test public void noLineGoesUnderTheNormalSize() {
        assertEquals(24, TextFit.size(24, 30, 200, 90), 0);
        assertEquals(24, TextFit.size(24, 24, 200, 90), 0);
        assertEquals("a line with no room at all", 24, TextFit.size(24, 30, 200, -4), 0);
    }
}
