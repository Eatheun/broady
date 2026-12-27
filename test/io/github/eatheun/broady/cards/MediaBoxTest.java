package io.github.eatheun.broady.cards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.github.eatheun.broady.texts.Letters;
import io.github.eatheun.broady.ui.LayoutFile;

/** The player card: whatever its size and the text size, what is on it stays on it and nothing is over another. */
public class MediaBoxTest {
    private static final float[] LEAST = LayoutFile.min("media"), SCALES = {1, 1.2f};

    /** Run a check on cards from the least one to one that fills a large screen. */
    private interface Check {
        void of(MediaBox b, float w, float h, String where);
    }

    private static void everySize(Check c) {
        for (float w = LEAST[0]; w <= 1600; w += w < 700 ? 1 : 25) {
            for (float h = LEAST[1]; h <= 880; h += h < 360 ? 1 : 20) {
                for (float scale : SCALES) c.of(new MediaBox(w, h, scale), w, h, w + "x" + h + " at " + scale);
            }
        }
    }

    @Test public void nothingIsOverAnother() {
        everySize((b, w, h, where) -> {
            float words = b.textY + b.lines * b.line, bar = MediaBox.LINE / 2;
            assertTrue(where + ": the cover", b.cover >= 76 && b.coverY >= 0 && b.coverY + b.cover <= h);
            assertTrue(where + ": the texts are beside the cover", b.textX > MediaBox.EDGE + b.cover);
            assertTrue(where + ": the texts are on the card", b.textY >= MediaBox.EDGE - 0.01f);
            assertTrue(where + ": the progress is under the texts", b.barY - bar >= words - 0.01f);
            assertTrue(where + ": and under the cover or beside it",
                    b.barX > MediaBox.EDGE + b.cover || b.barY - bar >= b.coverY + b.cover - 0.01f);
            assertTrue(where + ": the controls are under the progress", b.keysY >= b.barY + bar - 0.01f);
            assertTrue(where + ": the controls keep off the edge", b.keysY + MediaBox.KEY <= h - 8);
            assertTrue(where + ": the progress is on the card", b.barX + b.barW <= w - MediaBox.EDGE + 0.01f);
        });
    }

    /** Three buttons beside each other, and the like button beside them or in the corner over them. */
    @Test public void everyButtonHasRoomForAFinger() {
        everySize((b, w, h, where) -> {
            for (boolean like : new boolean[] {false, true}) {
                assertTrue(where + ": three buttons", b.keysW(like) >= 3 * MediaBox.KEY);
                assertTrue(where + ": on the card", b.keysX(like) >= 0 && b.keysX(like) + b.keysW(like) <= w);
            }
            boolean beside = b.keysX(true) + b.keysW(true) <= b.likeX, over = b.likeY + MediaBox.KEY <= b.keysY;
            assertTrue(where + ": the like button is clear of the controls", beside || over);
            assertTrue(where + ": it is on the card", b.likeX + MediaBox.KEY <= w && b.likeY + MediaBox.KEY <= h);
            assertTrue(where + ": it is clear of the texts", b.likeY >= b.textY + b.lines * b.line
                    || b.textX + b.textW(true) <= b.likeX);
        });
    }

    /** A line of the texts holds one of 24 units at the normal text size, and more at the large one where there is room. */
    @Test public void everyLineIsWhole() {
        everySize((b, w, h, where) -> assertTrue(where + ": " + b.line, b.line >= 24 * Letters.LINE));
        assertTrue("larger", new MediaBox(405, 288, 1.2f).line > new MediaBox(405, 288, 1).line);
    }

    /** On a low card the state of the player and the times make way. */
    @Test public void aLowCardShowsLess() {
        assertEquals("Solid at 1280x720", 4, new MediaBox(405, 288, 1).lines);
        assertEquals("Solid at 1024x600", 3, new MediaBox(320, 228, 1).lines);
        everySize((b, w, h, where) -> assertEquals(where, b.full ? 4 : 3, b.lines));
    }
}
