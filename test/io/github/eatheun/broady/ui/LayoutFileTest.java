package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import io.github.eatheun.broady.cards.custom.CardFile;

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

    /** A {@code custom:<id>} card is a name Home can try to build; the card itself may still be missing. */
    @Test public void acceptsACustomCardId() {
        LayoutFile f = LayoutFile.parse(file("      {\"id\": \"custom:hello\", \"x\": 0, \"y\": 0, \"w\": 100, \"h\": 100}"),
                1280, 720, KNOWN);
        assertNotNull(f);
        assertEquals("custom:hello", f.cards().get(0).id);
        assertEquals("hello", LayoutFile.customCardId("custom:hello"));
        assertNull(LayoutFile.customCardId("clock"));
        for (String bad : new String[] {"custom:", "custom:Hello", "custom:../x", "custom:a b", "custom:1x"}) {
            assertNull("must be rejected: " + bad, LayoutFile.parse(
                    file("      {\"id\": \"" + bad + "\", \"x\": 0, \"y\": 0, \"w\": 10, \"h\": 10}"),
                    1280, 720, KNOWN));
        }
    }

    /**
     * A layout names a custom card by its card.json id, so both files take exactly the ids docs/CUSTOM_CARDS.md
     * allows: lower-case letters, digits, {@code -} and {@code _}, starting with a letter, up to 64 characters.
     */
    @Test public void aCustomCardIdIsACardJsonId() {
        String max = "a" + repeat('b', 63);
        Object[][] cases = {{"a", true}, {"hello", true}, {"a-b_9", true}, {max, true}, {max + "c", false},
                {"", false}, {"Hello", false}, {"1x", false}, {"-x", false}, {"a b", false}, {"a.b", false},
                {"\u00e9t\u00e9", false}, {"a/b", false}};
        for (Object[] c : cases) {
            String id = (String) c[0];
            boolean ok = (Boolean) c[1];
            assertEquals("layout " + id, ok, LayoutFile.customCardId("custom:" + id) != null);
            assertEquals("card.json " + id, ok,
                    CardFile.parse("{\"format\": 1, \"id\": \"" + id + "\", \"title\": \"T\"}") != null);
        }
    }

    private static String repeat(char c, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(c);
        return b.toString();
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

    /** A mistake in the list for another screen size still rejects the file, so it shows on every unit it is tried on. */
    @Test public void rejectsAMistakeInAnyScreen() {
        String text = "{\n  \"format\": 1,\n  \"default\": [" + CARD + "],\n"
                + "  \"screens\": [\n"
                + "    {\"width\": 1280, \"height\": 720, \"cards\": [" + CARD + "]},\n"
                + "    {\"width\": 1024, \"height\": 600, \"cards\": [" + CARD.replace("clock", "nope") + "]}\n"
                + "  ]\n}";
        assertNull(LayoutFile.parse(text, 1280, 720, KNOWN));
        assertNull(LayoutFile.parse(text, 1024, 600, KNOWN));
        assertNull(LayoutFile.parse(text, 800, 480, KNOWN));
    }

    /**
     * The layout.json shipped in the app is the built-in Home, so it must read with the cards Home builds, on any
     * screen. The design board chose design A: the map is the whole screen, at the back, with no card around it, and
     * the turn, speed, shortcuts and player panels float over it.
     */
    @Test public void theShippedLayoutIsDesignA() throws IOException {
        String text = new String(Files.readAllBytes(Paths.get("res/raw/layout.json")), StandardCharsets.UTF_8);
        for (int[] size : new int[][] {{1280, 720}, {1024, 600}, {800, 480}}) {
            LayoutFile f = LayoutFile.parse(text, size[0], size[1], LayoutFile.CARDS);
            assertNotNull("the shipped layout must read at " + size[0] + "x" + size[1], f);
            List<String> ids = new ArrayList<String>();
            for (LayoutFile.Card c : f.cards()) ids.add(c.id);
            assertEquals(Arrays.asList("map", "turn", "speed", "shortcuts", "media"), ids);
            LayoutFile.Card map = f.cards().get(0);
            assertEquals(0f, map.x, 0f);
            assertEquals(0f, map.y, 0f);
            assertEquals(1280f, map.w, 0f);
            assertEquals(720f, map.h, 0f);
        }
    }
}