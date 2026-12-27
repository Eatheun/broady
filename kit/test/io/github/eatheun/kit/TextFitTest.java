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

    @Test public void aTextIsAsLargeAsItsRoomAllows() {
        assertEquals("it fits as it is", 30, TextFit.size(16, 30, size -> true), 0);
        assertEquals(21, TextFit.size(16, 30, size -> size <= 21.5), 0);
        assertEquals("never under the least, whether that fits or not", 16, TextFit.size(16, 30, size -> false), 0);
        assertEquals("nor between two steps", 16.5f, TextFit.size(16.5f, 30, size -> false), 0);
    }
}
