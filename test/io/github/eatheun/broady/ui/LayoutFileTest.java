package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import io.github.eatheun.broady.cards.custom.CardFile;

/**
 * The layout file reader, format 1. Besides reading a good file, these check the three cases the app depends on: a
 * damaged file, a file for another screen size, and a file naming a card the app does not know. Each must come back as
 * null so Home uses the built-in fallback instead of showing half of a layout. {@link BlueprintTest} checks format 2.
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
            // No format, or the wrong one, and a format 2 file with no shell.
            "{\"default\": []}",
            "{\"format\": 3, \"default\": []}",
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

    private static String card(String id, String x, String y, String w, String h) {
        return "{\"id\": \"" + id + "\", \"x\": " + x + ", \"y\": " + y + ", \"w\": " + w + ", \"h\": " + h + "}";
    }

    private static String error(String cards) {
        return LayoutFile.read(file(cards), 1280, 720, 1, KNOWN).error;
    }

    /** Turn, speed and drive draw at no less than their least size; every other card adapts to the place it is given. */
    @Test public void onlyTurnSpeedAndDriveAreDrawnLargerThanASmallPlace() {
        String[] own = {"media", "shortcuts", "clock", "volume", "brightness", "map"};
        for (String id : own) assertDrawn(id, 330, 200, 330, 200);
        assertDrawn("media", 300, 240, 300, 240);
        assertDrawn("turn", 200, 80, 264, 100);
        assertDrawn("speed", 200, 300, 264, 300);
        assertDrawn("drive", 600, 150, 600, 200);
        for (String id : new String[] {"turn", "speed", "drive", "media"}) assertDrawn(id, 700, 400, 700, 400);
    }

    private static void assertDrawn(String id, float w, float h, float drawnW, float drawnH) {
        LayoutFile f = LayoutFile.read(file(card(id, "0", "0", "" + w, "" + h)), 1280, 720, 1, LayoutFile.CARDS);
        assertNull(id, f.error);
        LayoutFile.Card c = f.cards().get(0);
        float[] drawn = LayoutFile.drawn(c.id, c.w, c.h);
        assertEquals(id + " width", drawnW, drawn[0], 0);
        assertEquals(id + " height", drawnH, drawn[1], 0);
    }

    /** A card nobody can see whole, or that is there twice, refuses the file, as it does in format 2. */
    @Test public void rejectsACardOffTheStageOrThereTwice() {
        assertNull(error(card("clock", "0", "0", "1280", "720")));
        assertNull("rounded thirds still end at the edge", error(card("clock", "853.34", "0", "426.67", "720")));
        String off = "puts clock outside the 1280x720 stage";
        String[][] places = {{"0", "0", "1e40", "100"}, {"0", "0", "100", "1e40"}, {"0", "4000", "100", "100"},
                {"-1e40", "0", "1e40", "100"}, {"-20", "0", "100", "100"}, {"0", "-20", "100", "100"},
                {"1200", "0", "100", "100"}, {"0", "700", "100", "100"}};
        for (String[] p : places) assertEquals(off, error(card("clock", p[0], p[1], p[2], p[3])));
        assertEquals("has clock twice", error(card("clock", "0", "0", "100", "100") + ","
                + card("media", "0", "0", "100", "100") + "," + card("clock", "200", "0", "100", "100")));
    }
}
