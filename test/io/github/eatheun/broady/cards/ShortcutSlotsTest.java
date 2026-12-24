package io.github.eatheun.broady.cards;

import static io.github.eatheun.broady.cards.ShortcutSlots.DEFAULT;
import static io.github.eatheun.broady.cards.ShortcutSlots.EMPTY;
import static io.github.eatheun.broady.cards.ShortcutSlots.MISSING;
import static io.github.eatheun.broady.cards.ShortcutSlots.SAVED;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.TextFit;

/** Which saved shortcuts the card shows, and that the names of common apps fit its cells. */
public class ShortcutSlotsTest {
    private static void shows(int[] holds, int... slots) {
        assertArrayEquals(slots, ShortcutSlots.shown(holds));
    }

    @Test public void theFirstOfTheDefaultsAndOfTheSavedPicks() {
        shows(new int[] {DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT}, 0, 1, 2, 3);
        shows(new int[] {SAVED, SAVED, SAVED, SAVED, SAVED, SAVED}, 0, 1, 2, 3);
    }

    @Test public void aSavedPickIsShownBeforeADefault() {
        shows(new int[] {DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT, SAVED}, 0, 1, 2, 5);
        shows(new int[] {SAVED, DEFAULT, SAVED, DEFAULT, SAVED, SAVED}, 0, 2, 4, 5);
    }

    @Test public void filledSlotsComeFirst() {
        shows(new int[] {EMPTY, SAVED, EMPTY, SAVED, SAVED, SAVED}, 1, 3, 4, 5);
        shows(new int[] {EMPTY, SAVED, EMPTY, DEFAULT, EMPTY, EMPTY}, 1, 3, 0, 2);
    }

    @Test public void aPickWhoseAppIsMissingIsTheLastToBeOffered() {
        shows(new int[] {MISSING, SAVED, SAVED, SAVED, EMPTY, EMPTY}, 1, 2, 3, 4);
        shows(new int[] {MISSING, SAVED, SAVED, SAVED, MISSING, MISSING}, 1, 2, 3, 0);
    }

    /** The names are 24 units at the normal text size and at least that, still whole, at the large one. */
    @Test public void commonNamesFitWhole() {
        for (String name : new String[] {"Settings", "Bluetooth", "Spotify", "YouTube", "Contacts", "Messages"}) {
            float w = SpeedPanelTextTest.width(name);
            assertTrue(name + " is " + w, w <= ShortcutSlots.LABEL_W);
            float size = TextFit.size(SpeedPanelTextTest.SIZE, SpeedPanelTextTest.LARGE,
                    s -> w * s / SpeedPanelTextTest.SIZE <= ShortcutSlots.LABEL_W);
            assertTrue(name + " grows, to " + size, size > SpeedPanelTextTest.SIZE);
            assertTrue(name + " is whole at " + size, w * size / SpeedPanelTextTest.SIZE <= ShortcutSlots.LABEL_W);
        }
    }

    @Test public void theCellsFitTheCard() {
        float[] card = LayoutFile.min("shortcuts");
        int rows = ShortcutSlots.SHOWN / ShortcutSlots.COLS;
        assertTrue(6 + ShortcutSlots.COLS * ShortcutSlots.CELL_W + 6 <= card[0]);
        assertTrue(80 + rows * ShortcutSlots.CELL_H <= card[1]);
        assertTrue(ShortcutSlots.CELL_W >= 76 && ShortcutSlots.CELL_H >= 76);
    }
}
