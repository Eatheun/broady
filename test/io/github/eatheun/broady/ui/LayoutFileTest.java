package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/**
 * The layout file reader. Besides reading a good file, these check the three cases the app depends on: a damaged
 * file, a file for another screen size, and a file naming a card the app does not know. Each must come back as null
 * so Home keeps the built-in layout instead of showing half of one.
 */
public class LayoutFileTest {
    private static final String[] KNOWN = {"clock", "drive", "shortcuts", "media", "volume", "brightness"};

    private static final String CARD =
            "      {\"id\": \"clock\", \"x\": 128, \"y\": 36, \"w\": 410, \"h\": 270}";

    private static String file(String cards) {
        return "{\n  \"format\": 1,\n  \"default\": [\n" + cards + "\n  ]\n}\n";
    }

    @Test public void readsTheDefaultCardsInOrder() {
        LayoutFile f = LayoutFile.parse(file(CARD + ",\n" + CARD.replace("clock", "drive")), 1280, 720, KNOWN);
        assertEquals(2, f.cards().size());
        assertEquals("clock", f.cards().get(0).id);
        assertEquals("drive", f.cards().get(1).id);
        assertEquals(128f, f.cards().get(0).x, 0.001f);
        assertEquals(270f, f.cards().get(0).h, 0.001f);
    }

    @Test public void picksTheScreenThatMatchesAndFallsBackOtherwise() {
        String text = "{\n  \"format\": 1,\n  \"default\": [" + CARD.replace("clock", "media") + "],\n"
                + "  \"screens\": [\n"
                + "    {\"width\": 1024, \"height\": 600, \"cards\": [" + CARD.replace("clock", "drive") + "]},\n"
                + "    {\"width\": 1280, \"height\": 720, \"cards\": [" + CARD + "]}\n"
                + "  ]\n}";
        assertEquals("drive", LayoutFile.parse(text, 1024, 600, KNOWN).cards().get(0).id);
        assertEquals("clock", LayoutFile.parse(text, 1280, 720, KNOWN).cards().get(0).id);
        // No screen matches, so the default list is used.
        assertEquals("media", LayoutFile.parse(text, 800, 480, KNOWN).cards().get(0).id);
    }

    @Test public void readsAnEmptyLayout() {
        assertEquals(0, LayoutFile.parse(file(""), 1280, 720, KNOWN).cards().size());
    }

    /** A card the app cannot build, or a number left out, must reject the whole file. */
    @Test public void rejectsADamagedOrUnknownLayout() {
        String[] broken = {
            null, "", "{", "[]", "{}",
            // No format, or the wrong one.
            "{\"default\": []}",
            "{\"format\": 2, \"default\": []}",
            // A card the app does not know.
            file("      {\"id\": \"nope\", \"x\": 0, \"y\": 0, \"w\": 10, \"h\": 10}"),
            // A number left out, or not a number.
            file("      {\"id\": \"clock\", \"y\": 0, \"w\": 10, \"h\": 10}"),
            file("      {\"id\": \"clock\", \"x\": \"wide\", \"y\": 0, \"w\": 10, \"h\": 10}"),
            // A card with no size at all, or a size that cannot be seen.
            file("      {\"id\": \"clock\"}"),
            file("      {\"id\": \"clock\", \"x\": 0, \"y\": 0, \"w\": 0, \"h\": 10}"),
            // Shapes that are not lists of objects.
            file("      \"clock\""),
            "{\"format\": 1, \"default\": {}}",
            "{\"format\": 1, \"default\": [], \"screens\": {}}",
            "{\"format\": 1, \"default\": [], \"screens\": [{}]}",
            "{\"format\": 1, \"default\": [], \"screens\": [[],[]]}",
        };
        for (String text : broken) assertNull("must be rejected: " + text, LayoutFile.parse(text, 1280, 720, KNOWN));
    }
}