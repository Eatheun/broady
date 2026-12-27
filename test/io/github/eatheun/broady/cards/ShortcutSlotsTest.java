package io.github.eatheun.broady.cards;

import static io.github.eatheun.broady.cards.ShortcutSlots.DEFAULT;
import static io.github.eatheun.broady.cards.ShortcutSlots.EMPTY;
import static io.github.eatheun.broady.cards.ShortcutSlots.SAVED;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

import org.junit.Test;

import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.TextFit;

/** Which saved shortcuts the card and the favourites show, and that the names of common apps fit its cells. */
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

    @Test public void aSlotWithNoAppTakesNoCellFromOneWithAnApp() {
        shows(new int[] {EMPTY, SAVED, EMPTY, SAVED, SAVED, SAVED}, 1, 3, 4, 5);
        shows(new int[] {DEFAULT, EMPTY, DEFAULT, EMPTY, EMPTY, DEFAULT}, 0, 1, 2, 5);
    }

    @Test public void theShownSlotsKeepTheirOrder() {
        shows(new int[] {EMPTY, SAVED, SAVED, SAVED, EMPTY, EMPTY}, 0, 1, 2, 3);
        shows(new int[] {EMPTY, EMPTY, DEFAULT, EMPTY, EMPTY, SAVED}, 0, 1, 2, 5);
    }

    private static void favourites(int[] holds, int... slots) {
        assertArrayEquals(slots, ShortcutSlots.favourites(holds, slots.length));
    }

    @Test public void theFavouritesFillTheGapsAsTheCardDoes() {
        favourites(new int[] {EMPTY, SAVED, EMPTY, SAVED, SAVED, SAVED}, 1, 3, 4, 5);
        favourites(new int[] {DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT, SAVED}, 0, 1, 2, 5);
        favourites(new int[] {EMPTY, SAVED, EMPTY, DEFAULT, EMPTY, EMPTY}, 1, 3, 0, 2);
    }

    @Test public void moreFavouritesThanTheCardShowsComeAfterItsOwn() {
        favourites(new int[] {SAVED, DEFAULT, SAVED, DEFAULT, SAVED, SAVED}, 0, 2, 4, 5, 1, 3);
        favourites(new int[] {SAVED, SAVED, SAVED, SAVED, SAVED, SAVED}, 0, 1, 2, 3, 4);
        favourites(new int[] {EMPTY, SAVED, SAVED, SAVED, SAVED, SAVED}, 1, 2, 3, 4, 5, 0);
    }

    /** Whatever the six slots hold, and however many favourites a layout asks for. */
    @Test public void theFavouritesAndTheCardShowTheSameAppsInTheSameOrder() {
        for (int code = 0; code < 729; code++) {
            int[] holds = new int[6];
            for (int i = 0, rest = code; i < 6; i++, rest /= 3) holds[i] = rest % 3;
            int[] saved = holds.clone(), card = apps(holds, ShortcutSlots.shown(holds));
            for (int n = 1; n <= 6; n++) {
                int[] bar = apps(holds, ShortcutSlots.favourites(holds, n));
                int both = Math.min(n, card.length);
                assertArrayEquals(n + " of " + Arrays.toString(holds), Arrays.copyOf(card, both), Arrays.copyOf(bar, both));
            }
            assertArrayEquals("nothing saved is changed", saved, holds);
        }
    }

    /** Those of {@code slots} that hold an app. */
    private static int[] apps(int[] holds, int[] slots) {
        return Arrays.stream(slots).filter(i -> holds[i] != EMPTY).toArray();
    }

    @Test public void shortNamesFitWholeOnTheNarrowestCard() {
        fitWhole(LayoutFile.min("shortcuts")[0], "Settings", "Bluetooth", "Spotify", "YouTube", "Contacts", "Messages");
    }

    @Test public void longerNamesFitWholeInTheSolidLayout() throws IOException {
        for (int height : new int[] {720, 672}) {
            fitWhole(solid(height).w, "Settings", "Bluetooth", "Apple Music", "Pengaturan", "Car Settings",
                    "Video Player", "Music Player", "File Manager", "Android Auto", "Google Maps", "YouTube Music");
        }
    }

    /** The names are 24 units at the normal text size and at least that, still whole, at the large one. */
    private static void fitWhole(float card, String... names) {
        float room = ShortcutSlots.labelW(card);
        for (String name : names) {
            float w = SpeedPanelTextTest.width(name);
            assertTrue(name + " is " + w + ", the room is " + room, w <= room);
            float size = TextFit.size(SpeedPanelTextTest.SIZE, SpeedPanelTextTest.LARGE,
                    s -> w * s / SpeedPanelTextTest.SIZE <= room);
            assertTrue(name + " grows, to " + size, size > SpeedPanelTextTest.SIZE);
            assertTrue(name + " is whole at " + size, w * size / SpeedPanelTextTest.SIZE <= room);
        }
    }

    @Test public void theCellsFitTheCard() throws IOException {
        float[] min = LayoutFile.min("shortcuts");
        for (float w : new float[] {min[0], solid(720).w, solid(672).w}) {
            assertTrue("at " + w, 2 * ShortcutSlots.EDGE + ShortcutSlots.COLS * ShortcutSlots.cellW(w) <= w + 0.01f);
        }
        int rows = ShortcutSlots.SHOWN / ShortcutSlots.COLS;
        for (float h = min[1]; h <= 400; h++) {
            float cell = ShortcutSlots.cellH(h);
            assertTrue("a cell takes a finger, at " + h, cell >= 76);
            assertTrue("the cells are on the card, at " + h, ShortcutSlots.gridY(h) + rows * cell <= h);
            assertTrue("none is over the title bar, at " + h, ShortcutSlots.headY(h) + 76 <= ShortcutSlots.gridY(h));
            for (float name : new float[] {30, 36}) {
                float icon = ShortcutSlots.icon(h, name);
                assertTrue("an icon and its name, at " + h + ": " + icon, icon >= 36 && icon <= 60 && icon + name <= cell);
                float y = ShortcutSlots.iconY(h, name), under = ShortcutSlots.nameY(h, name);
                assertTrue("one over the other, at " + h, y >= -4 && y + icon <= under && under + name <= cell + 0.01f);
            }
        }
    }

    @Test public void aCellIsNeverNarrowerThanOnTheNarrowestCard() {
        assertEquals(126, ShortcutSlots.cellW(LayoutFile.min("shortcuts")[0]), 0);
        assertEquals(126, ShortcutSlots.cellW(100), 0);
    }

    /** The shortcuts card's place in Solid, the built-in layout, on a screen 1280 units wide. */
    private static LayoutFile.Card solid(int height) throws IOException {
        String text = new String(Files.readAllBytes(Paths.get("res/raw/solid.json")), StandardCharsets.UTF_8);
        LayoutFile f = LayoutFile.read(text, 1280, height, 1, LayoutFile.CARDS);
        assertNull(f.error);
        for (LayoutFile.Card card : f.cards()) if ("shortcuts".equals(card.id)) return card;
        fail("Solid has no shortcuts card");
        return null;
    }
}
