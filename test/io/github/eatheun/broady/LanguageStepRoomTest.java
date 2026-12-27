package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Where the parts of the first start's language step are. */
public class LanguageStepRoomTest {
    /** The screens as the units make them, at their narrowest and lowest too. */
    private static final float[][] SCREENS = {{1280, 720}, {1024, 600}, {1280, 672}, {1600, 900}, {1600, 600}, {1024, 768}};

    @Test public void twelveLanguagesAreInSightAtOnce() {
        LanguageStepRoom large = new LanguageStepRoom(1280, 720, 12), small = new LanguageStepRoom(1024, 600, 12);
        assertEquals(119, large.tileH, 0);
        assertEquals(103, small.tileH, 0);
        for (float[] s : SCREENS) {
            LanguageStepRoom r = new LanguageStepRoom(s[0], s[1], 12);
            assertEquals(r.all, r.seen, 0);
        }
    }

    @Test public void moreOfThemGoOnUnderTheFoot() {
        for (float[] s : SCREENS) {
            LanguageStepRoom r = new LanguageStepRoom(s[0], s[1], 13);
            assertTrue(r.all > r.seen);
            float cut = r.seen % (r.tileH + r.gap) / r.tileH;
            assertTrue("a part of a row is in sight, " + cut, cut > .2f && cut < .8f);
        }
    }

    @Test public void fewerAreNotLarger() {
        assertEquals(119, new LanguageStepRoom(1280, 720, 5).tileH, 0);
        assertEquals("two rows", 2 * 119 + 16, new LanguageStepRoom(1280, 720, 5).seen, 0);
    }

    @Test public void everythingIsInSightAndLargeEnoughForAFinger() {
        for (float[] s : SCREENS) {
            for (int n : new int[] {1, 11, 12, 13, 40}) {
                LanguageStepRoom r = new LanguageStepRoom(s[0], s[1], n);
                assertTrue(r.tileH >= 76);
                assertEquals("the tiles end at the other side", s[0] - r.side, r.x(2) + r.tileW, .01f);
                assertTrue("they end above the button", r.top + r.seen + r.foot <= r.next + .01f);
                assertTrue(r.next + LanguageStepRoom.NEXT_H <= s[1] - 28);
                assertEquals("the last row ends where all do", r.all, r.y(n - 1) + r.tileH, .01f);
            }
        }
    }
}
