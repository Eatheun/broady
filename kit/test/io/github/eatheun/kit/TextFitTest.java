package io.github.eatheun.kit;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** A larger text size in a line that has only so much room. */
public class TextFitTest {
    /** How wide eleven letters are, each a whole number of pixels: not less by the same share as their size. */
    private static double wide(double size) {
        return 11 * Math.ceil(size / 2);
    }

    @Test public void aLineWithRoomGetsTheLargerSize() {
        assertEquals(30, TextFit.size(24, 30, size -> wide(size) <= 165), 0);
    }

    @Test public void aLineTooWideIsHeldBackUntilItFits() {
        assertEquals(28, TextFit.size(24, 30, size -> wide(size) <= 160), 0);
        assertEquals(26, TextFit.size(24, 30, size -> wide(size) <= 143), 0);
    }

    /** The end of such a line is cut: smaller than normal could not be read while driving. */
    @Test public void noLineGoesUnderTheNormalSize() {
        assertEquals(24, TextFit.size(24, 30, size -> wide(size) <= 90), 0);
        assertEquals(24, TextFit.size(24, 24, size -> wide(size) <= 90), 0);
    }

    @Test public void aTextIsAsLargeAsItsRoomAllows() {
        assertEquals("it fits as it is", 30, TextFit.size(16, 30, size -> true), 0);
        assertEquals(21, TextFit.size(16, 30, size -> size <= 21.5), 0);
        assertEquals("never under the least, whether that fits or not", 16, TextFit.size(16, 30, size -> false), 0);
        assertEquals("nor between two steps", 16.5f, TextFit.size(16.5f, 30, size -> false), 0);
    }
}
