package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import io.github.eatheun.broady.core.MapRules;

/**
 * Layout format 2, the blueprint: the grid that fills the screen, the shell, panels, card minimums, small-screen
 * variants and the checks a file must pass on load. The three curated layouts are checked at the sizes the plan names
 * (1280x720, 1280x672 for the K2401 with its system bar, and 1024x600), and the built-in fallback on every screen
 * Broady supports.
 */
public class BlueprintTest {
    private static final String SOLID = "res/raw/solid.json", COLUMN = "res/raw/column.json",
            DOCK = "res/raw/dock.json";

    private static String file(String shell, String home, String extra) {
        return "{\"format\": 2, \"name\": \"Test\", \"shell\": " + shell + ", \"home\": [" + home + "]" + extra + "}";
    }

    /** A shell on {@code edge} with the items every shell must hold. */
    private static String shell(String edge) {
        return "{\"edge\": \"" + edge + "\", \"items\": [\"home\", \"apps\", \"settings\"]}";
    }

    private static final String TOP = shell("top");

    private static String card(String id, int col, int row, int cols, int rows) {
        return "{\"card\": \"" + id + "\", \"col\": " + col + ", \"row\": " + row + ", \"cols\": " + cols
                + ", \"rows\": " + rows + "}";
    }

    private static LayoutFile at(String text, int w, int h) {
        return LayoutFile.read(text, w, h, 1, LayoutFile.CARDS);
    }

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    private static void near(String what, float want, float got) {
        assertEquals(what, want, got, 0.01f);
    }

    /** The grid fills the screen outside the shell: 12 by 6, with a 16-unit margin and gutter, and no scale. */
    @Test public void theGridFillsTheScreenOutsideTheShell() {
        LayoutFile f = at(file(TOP, card("turn", 1, 1, 3, 2) + ", " + card("media", 9, 4, 4, 3), ""), 1280, 720);
        assertNull(f.error);
        assertEquals(LayoutFile.GRID, f.format);
        assertEquals("Test", f.name);
        near("shell height", 80, f.shell.h);
        near("shell width", 1280 - 2 * 16, f.shell.w);
        near("shell y", 16, f.shell.y);
        near("area top", 96, f.area.y);
        near("area height", 624, f.area.h);
        // A column is (1280 - 13 * 16) / 12 wide and a row (624 - 7 * 16) / 6 tall.
        float cw = (1280 - 13 * 16) / 12f, rh = (624 - 7 * 16) / 6f;
        LayoutFile.Card turn = f.cards().get(0), media = f.cards().get(1);
        near("turn x", 16, turn.x);
        near("turn y", 96 + 16, turn.y);
        near("turn w", 3 * cw + 2 * 16, turn.w);
        near("turn h", 2 * rh + 16, turn.h);
        // The last column and row end on the margin, so the grid reaches both far edges.
        near("media right", 1280 - 16, media.x + media.w);
        near("media bottom", 720 - 16, media.y + media.h);
    }

    /**
     * The shell on each edge, a card with a gap of 16 to it: it takes a strip 96 deep on top and 104 at the bottom or the
     * start, and the grid has the rest.
     */
    @Test public void theShellSitsOnItsEdge() {
        String home = card("speed", 1, 1, 3, 2);
        LayoutFile bottom = at(file(shell("bottom"), home, ""), 1280, 672);
        near("bottom shell y", 672 - 104, bottom.shell.y);
        near("bottom shell height", 88, bottom.shell.h);
        near("bottom shell depth", 104, bottom.shellDepth());
        near("bottom area height", 672 - 104, bottom.area.h);
        near("bottom area y", 0, bottom.area.y);
        LayoutFile start = at(file(shell("start"), home, ""), 1280, 672);
        near("start shell x", 16, start.shell.x);
        near("start shell width", 88, start.shell.w);
        near("start shell depth", 104, start.shellDepth());
        near("start shell height", 672 - 2 * 16, start.shell.h);
        near("start area x", 104, start.area.x);
        near("start card x", 104 + 16, start.cards().get(0).x);
        assertEquals("start", start.shell.id);
        assertEquals(Arrays.asList("home", "apps", "settings"), start.items);
    }

    /**
     * A start shell follows the menu position: Home is mirrored only for a format 2 start shell that the menu puts at
     * the end edge. A top or bottom shell, a format 1 layout and a refused file are never mirrored.
     */
    @Test public void onlyAStartShellAtTheEndEdgeIsMirrored() throws IOException {
        LayoutFile column = at(read(COLUMN), 1280, 720);
        assertTrue(column.mirrored(true));
        assertFalse(column.mirrored(false));
        assertFalse("Solid", at(read(SOLID), 1280, 720).mirrored(true));
        assertFalse("Dock", at(read(DOCK), 1280, 720).mirrored(true));
        String format1 = "{\"format\": 1, \"default\": [{\"id\": \"clock\", \"x\": 128, \"y\": 36, \"w\": 410,"
                + " \"h\": 270}]}";
        assertFalse("format 1", at(format1, 1280, 720).mirrored(true));
        assertFalse("refused", at("{\"format\": 3}", 1280, 720).mirrored(true));
    }

    /** A panel covers its area and the margin and gutters around it, inside the grid's area. */
    @Test public void aPanelReachesIntoTheMargins() {
        String text = file(shell("start"), "",
                ", \"backdrop\": \"map\", \"panels\": [{\"col\": 1, \"row\": 1, \"cols\": 6, \"rows\": 6}]");
        LayoutFile f = at(text, 1280, 720);
        assertTrue(f.map);
        LayoutFile.Card p = f.panels.get(0);
        near("panel x", 104, p.x);
        near("panel y", 0, p.y);
        near("panel height", 720, p.h);
        float cw = (1176 - 13 * 16) / 12f;
        near("panel width", 6 * cw + 5 * 16 + 2 * 16, p.w);
        assertTrue("a backdrop left out is plain", !at(file(TOP, "", ""), 1280, 720).map);
    }

    /** Each card's minimum: the size of what it draws, and for turn, speed, drive, media and shortcuts, which
     *  fill their area, the least they can draw in. */
    @Test public void cardsGuardTheirOwnMinimums() {
        String[][] mins = {{"turn", "264", "100"}, {"speed", "264", "140"}, {"drive", "518", "200"},
            {"media", "320", "220"}, {"shortcuts", "264", "228"}, {"clock", "410", "280"}, {"volume", "340", "90"},
            {"brightness", "340", "90"}};
        for (String[] m : mins) {
            float[] got = LayoutFile.min(m[0]);
            assertNotNull(m[0], got);
            near(m[0] + " width", Float.parseFloat(m[1]), got[0]);
            near(m[0] + " height", Float.parseFloat(m[2]), got[1]);
            assertEquals(m[0], Arrays.asList("turn", "speed", "drive", "media", "shortcuts").contains(m[0]), LayoutFile.fills(m[0]));
        }
        assertNull(LayoutFile.min("custom:hello"));
        assertTrue(LayoutFile.fills("custom:hello"));
        // Two columns are 194.7 wide at 1280x720: too narrow for the turn card, so the layout is not used there.
        LayoutFile f = at(file(TOP, card("turn", 1, 1, 2, 2), ""), 1280, 720);
        assertEquals("gives turn 195x187, under its 264x100", f.error);
        assertTrue(f.cards().isEmpty());
        assertNull(LayoutFile.parse(file(TOP, card("turn", 1, 1, 2, 2), ""), 1280, 720, LayoutFile.CARDS));
        // A custom card has no minimum of its own here.
        assertNull(at(file(TOP, card("custom:hello", 1, 1, 1, 1), ""), 1280, 720).error);
    }

    /** What must hold on any screen: rejected whole, whichever variant the mistake is in. */
    @Test public void rejectsWhatNoScreenCanUse() {
        String ok = card("turn", 1, 1, 3, 2);
        String[][] cases = {
            {file("{\"edge\": \"left\", \"items\": []}", ok, ""), "names an unknown edge: left"},
            {file("{\"edge\": \"top\", \"items\": [\"radio\"]}", ok, ""), "names an unknown shell item: radio"},
            {file("{\"edge\": \"top\", \"items\": [\"favourites:7\"]}", ok, ""), "names an unknown shell item: favourites:7"},
            {file("{\"edge\": \"top\", \"items\": \"home\"}", ok, ""), "is damaged at items"},
            // The shell is the only way between Home, All Apps and Settings, so it must hold all three.
            {file("{\"edge\": \"top\", \"items\": []}", ok, ""), "has no home in its shell"},
            {file("{\"edge\": \"top\", \"items\": [\"home\", \"settings\", \"clock\"]}", ok, ""),
                "has no apps in its shell"},
            {file("{\"edge\": \"top\", \"items\": [\"home\", \"apps\", \"clock\"]}", ok, ""),
                "has no settings in its shell"},
            {"{\"format\": 2, \"home\": []}", "has no shell"},
            {file(TOP, card("map", 1, 1, 3, 2), ""), "names an unknown card: map"},
            {file(TOP, card("turn", 11, 1, 3, 2), ""), "puts turn outside the grid"},
            {file(TOP, card("turn", 1, 5, 3, 3), ""), "puts turn outside the grid"},
            {file(TOP, card("turn", 0, 1, 3, 2), ""), "is damaged at turn col"},
            {file(TOP, "{\"card\": \"turn\", \"col\": 1.5, \"row\": 1, \"cols\": 3, \"rows\": 2}", ""), "is damaged at turn col"},
            {file(TOP, "{\"card\": \"turn\", \"row\": 1, \"cols\": 3, \"rows\": 2}", ""), "is damaged at turn col"},
            {file(TOP, ok + ", " + card("speed", 3, 2, 3, 2), ""), "has turn and speed overlapping"},
            {file(TOP, ok, ", \"backdrop\": \"photo\""), "names an unknown backdrop: photo"},
            {file(TOP, ok, ", \"panels\": {}"), "is damaged at panels"},
            {file(TOP, ok, ", \"variants\": {}"), "is damaged at variants"},
            {file(TOP, ok, ", \"variants\": [{\"home\": []}]"), "is damaged at variants"},
            {file(TOP, ok, ", \"variants\": [{\"maxWidth\": \"narrow\", \"home\": []}]"),
                "is damaged at variants"},
            // A mistake in a variant for another screen still rejects the file at 1280x720.
            {file(TOP, ok, ", \"variants\": [{\"maxWidth\": 1100, \"home\": [" + card("nope", 1, 1, 1, 1) + "]}]"),
                "names an unknown card: nope"},
            {file(TOP, ok, ", \"variants\": [{\"maxWidth\": 1100, \"shell\": {\"edge\": \"bottom\","
                + " \"items\": [\"home\", \"apps\"]}}]"), "has no settings in its shell"},
        };
        for (String[] c : cases) assertEquals(c[0], c[1], at(c[0], 1280, 720).error);
        // Seven cards are one too many, even where they would fit.
        StringBuilder seven = new StringBuilder();
        for (int i = 0; i < 7; i++) seven.append(i > 0 ? ", " : "").append(card("custom:c" + i, 1 + i, 1, 1, 1));
        assertEquals("has 7 cards on Home, 6 at most", at(file(TOP, seven.toString(), ""), 1280, 720).error);
        // A panel under a card is not an overlap; cards sit on panels.
        assertNull(at(file(TOP, ok, ", \"panels\": [{\"col\": 1, \"row\": 1, \"cols\": 4, \"rows\": 6}]"), 1280, 720).error);
    }

    /** A file of 16 KB or more is refused before anything in it is used; a known format is a must. */
    @Test public void refusesABigFileOrAnUnknownFormat() {
        StringBuilder pad = new StringBuilder();
        while (pad.length() < LayoutFile.MAX_BYTES) pad.append("                ");
        String big = file(TOP, card("turn", 1, 1, 3, 2), ", \"description\": \"" + pad + "\"");
        assertEquals("is 16 KB or more", at(big, 1280, 720).error);
        assertNull(at(file(TOP, card("turn", 1, 1, 3, 2), ", \"description\": \"short\""), 1280, 720).error);
        assertEquals("has no format this app knows", at("{\"format\": 3}", 1280, 720).error);
        assertEquals("is not a JSON object", at("{", 1280, 720).error);
        assertEquals("is missing", at(null, 1280, 720).error);
    }

    /** The shell must hold its items: each button is 76 long, and the shell ends 16 before the edges of the screen. */
    @Test public void theShellMustHoldItsItems() {
        StringBuilder items = new StringBuilder("\"home\", \"apps\", \"settings\"");
        for (int i = 3; i < 9; i++) items.append(", \"maps\"");
        // Nine buttons need 9 * 76 = 684 units: more than a start shell has at 1280x672.
        String text = file("{\"edge\": \"start\", \"items\": [" + items + "]}", "", "");
        assertEquals("needs 684 units for its shell items, more than 640", at(text, 1280, 672).error);
        assertNull(at(text, 1280, 720).error);
        near("favourites", 4 * LayoutFile.SLOT, LayoutFile.length("favourites", true));
        near("favourites:2", 2 * LayoutFile.SLOT, LayoutFile.length("favourites:2", false));
        near("clock along the top", 180, LayoutFile.length("clock", true));
        near("clock down the side", 64, LayoutFile.length("clock", false));
    }

    /**
     * The arcade's button is there only while the arcade is on, right after All Apps, and only on a shell with room
     * for one more: it never makes a layout unusable.
     */
    @Test public void theArcadeIsShownWhenItIsOnAndFits() throws IOException {
        for (String name : new String[] {"solid", "dock", "column"}) {
            for (int[] size : new int[][] {{1280, 720}, {1280, 672}}) {
                LayoutFile f = at(read("res/raw/" + name + ".json"), size[0], size[1]);
                assertNull(f.error);
                List<String> on = f.shown(true), off = f.shown(false);
                assertFalse(name, off.contains("arcade"));
                assertEquals(name, on.indexOf("apps") + 1, on.indexOf("arcade"));
                assertEquals(name, off.size() + 1, on.size());
            }
        }
        // Nothing but the arcade makes way: a shell too long without it is refused, as ever.
        String full = "\"home\", \"apps\", \"arcade\", \"settings\", \"maps\", \"maps\", \"maps\", \"maps\"";
        assertNull(at(file("{\"edge\": \"start\", \"items\": [" + full + "]}", "", ""), 1280, 600).error);
        assertEquals("needs 608 units for its shell items, more than 568",
                at(file("{\"edge\": \"start\", \"items\": [" + full + ", \"maps\"]}", "", ""), 1280, 600).error);
    }

    /** Whether a curated layout, which must load as it is for small screens, has the arcade's button on this screen. */
    private static boolean smallHasArcade(String path, int w, int h) throws IOException {
        LayoutFile f = at(read(path), w, h);
        String where = path + " at " + w + "x" + h;
        assertNull(where, f.error);
        assertEquals(where, path.equals(SOLID) ? 0 : 1, f.variant);
        List<String> on = f.shown(true), off = f.shown(false);
        assertFalse(where, off.contains("arcade"));
        if (on.equals(off)) return false;
        assertEquals(where + ", right after All Apps", on.indexOf("apps") + 1, on.indexOf("arcade"));
        return true;
    }

    /**
     * At 1024x600 none of the three curated shells has room for the arcade's button, and each layout loads without it.
     * On a screen just large enough its shell has it: by the lengths in LAYOUTS.md and the gap of 16 at either end,
     * Solid needs 1080 units with it, Dock 1056, 8 of them between its brightness and the clock, and Column 628.
     */
    @Test public void aSmallScreenHasTheArcadeOnlyWhereItFits() throws IOException {
        for (String path : new String[] {SOLID, DOCK, COLUMN}) assertFalse(path, smallHasArcade(path, 1024, 600));
        assertFalse(smallHasArcade(SOLID, 1079, 600));
        assertTrue(smallHasArcade(SOLID, 1080, 600));
        assertFalse(smallHasArcade(DOCK, 1055, 600));
        assertTrue(smallHasArcade(DOCK, 1056, 600));
        assertFalse(smallHasArcade(COLUMN, 1024, 627));
        assertTrue(smallHasArcade(COLUMN, 1024, 628));
    }

    /** The first variant the screen is no wider than replaces the shell, panels and cards it gives, and keeps the rest. */
    @Test public void aVariantReplacesWhatItGivesOnNarrowerScreens() {
        String text = file(TOP, card("turn", 1, 1, 4, 3), ", \"backdrop\": \"map\", \"variants\": ["
                + "{\"maxWidth\": 1100, \"home\": [" + card("turn", 1, 1, 6, 3) + "]}, "
                + "{\"maxWidth\": 1279, \"shell\": " + shell("bottom") + "}]");
        LayoutFile big = at(text, 1280, 720);
        assertEquals(0, big.variant);
        assertEquals("top", big.shell.id);
        assertEquals("the width alone picks a variant", 0, at(text, 1280, 600).variant);
        LayoutFile mid = at(text, 1200, 720);
        assertEquals(2, mid.variant);
        assertEquals("bottom", mid.shell.id);
        assertTrue("a variant keeps the backdrop it leaves out", mid.map);
        assertEquals(1, mid.cards().size());
        LayoutFile small = at(text, 1024, 600);
        assertEquals("the first variant that holds wins", 1, small.variant);
        assertEquals("top", small.shell.id);
        near("the variant's turn", 6 * 68 + 5 * 16, small.cards().get(0).w);
    }

    /** The unit is the display's density, but the screen is never less than 1024 by 600 units. */
    @Test public void theScreenIsAtLeastTheSmallestSupportedSize() {
        near("1280x720 at 160 dpi", 1f, LayoutFile.scale(1280, 720, 1f));
        near("1920x1080 at 240 dpi", 1.5f, LayoutFile.scale(1920, 1080, 1.5f));
        near("1024x600 at 240 dpi", 1f, LayoutFile.scale(1024, 600, 1.5f));
        near("800x480 at 160 dpi", 0.78125f, LayoutFile.scale(800, 480, 1f));
        int[][] screens = {{800, 480}, {1024, 600}, {1024, 768}, {1280, 480}, {1280, 672}, {1920, 720}, {2000, 1200},
            {720, 1280}, {600, 1024}};
        for (int[] s : screens) {
            for (float density : new float[] {0.75f, 1f, 1.33f, 1.5f, 2f, 3f}) {
                float k = LayoutFile.scale(s[0], s[1], density);
                assertTrue(s[0] + "x" + s[1] + " at " + density, s[0] / k >= 1024 - 0.01f && s[1] / k >= 600 - 0.01f);
            }
        }
    }

    /**
     * A large screen is never more than 1600 by 900 units in both directions, so the bar and Home grow with All Apps and
     * Settings, which fill it from 1280x720: those are never drawn over 1.25 times as large.
     */
    @Test public void aLargeScreenShowsHomeAndTheBarLargerToo() {
        near("2160x1440 at 160 dpi", 1.35f, LayoutFile.scale(2160, 1440, 1f));
        near("1920x1080 at 160 dpi", 1.2f, LayoutFile.scale(1920, 1080, 1f));
        near("a wide, low screen keeps its density", 1f, LayoutFile.scale(1920, 720, 1f));
        near("1600x900 at 160 dpi", 1f, LayoutFile.scale(1600, 900, 1f));
        for (int w = 800; w <= 3840; w += 80) {
            for (int h = 480; h <= 2160; h += 60) {
                float k = LayoutFile.scale(w, h, 1f), stage = Math.min(w / k / 1280, h / k / 720);
                assertTrue(w + "x" + h + " draws the stage at " + stage, stage <= 1.25f + 0.001f);
            }
        }
    }

    /**
     * The clock, weather, levels and status that end a shell stand at its far end, and the buttons at its start. Whatever
     * the room, the items keep their order and length, and none leaves the shell.
     */
    @Test public void theShellFillsFromBothEnds() throws IOException {
        List<String> solid = at(read(SOLID), 1280, 720).shown(false);
        float[] x = LayoutFile.places(solid, true, 1248);
        near("Home", 4, x[0]);
        near("Settings, right after the other buttons", 4 + 4 * 76, x[solid.indexOf("settings")]);
        near("the status ends the bar", 1248 - 16 - 76, x[solid.indexOf("links")]);
        near("the levels side by side", x[solid.indexOf("volume")] + 76, x[solid.indexOf("brightness")]);
        int clock = solid.indexOf("clock");
        near("the clock has all the room between the two ends", x[clock + 1] - x[clock], LayoutFile.clockW(x, clock));
        near("from the buttons", x[solid.indexOf("settings")] + 76, x[clock]);
        // An item that shows something but has a button after it stays where it was.
        float[] first = LayoutFile.places(Arrays.asList("clock", "home", "apps", "settings"), true, 1248);
        near("a clock before the buttons", 4, first[0]);
        near("the button after it", 4 + 180, first[1]);

        for (String path : new String[] {SOLID, DOCK, COLUMN}) {
            for (int[] size : new int[][] {{1280, 720}, {1280, 672}, {1024, 600}, {1920, 720}}) {
                for (boolean arcade : new boolean[] {false, true}) {
                    LayoutFile f = at(read(path), size[0], size[1]);
                    List<String> items = f.shown(arcade);
                    boolean wide = !"start".equals(f.shell.id);
                    float room = wide ? f.shell.w : f.shell.h, end = 0;
                    float[] at = LayoutFile.places(items, wide, room);
                    for (int i = 0; i < items.size(); i++) {
                        assertTrue(path + ": " + items.get(i) + " in " + room, at[i] >= end - 0.01f);
                        end = at[i] + LayoutFile.length(items.get(i), wide);
                    }
                    assertTrue(path + " ends the shell in " + room, end <= room + 0.01f && end >= room - 16 - 0.01f);
                }
            }
        }
    }

    /**
     * Two levels side by side at "100%" are 12 units or more apart, as ci/check_look.py asks of the bar, wherever a layout
     * puts them: before its last button, at its end, or with only the clock at its end. Each text is centred in its slot,
     * and is held back to 64 units, which "100%" takes at the normal text size.
     */
    @Test public void levelsSideBySideNeverRunIntoEachOther() {
        for (String items : new String[] {"home,apps,settings,volume,brightness,favourites:3",
                "home,apps,volume,brightness,settings,clock", "volume,brightness,home,apps,settings",
                "home,apps,settings,volume,brightness", "home,apps,settings,favourites:5,clock,volume,brightness"}) {
            String shell = "{\"edge\": \"top\", \"items\": [\"" + items.replace(",", "\", \"") + "\"]}";
            for (int w = 1024; w <= 1600; w++) {
                LayoutFile f = at(file(shell, "", ""), w, 720);
                assertNull(items, f.error);
                float[] x = LayoutFile.places(f.items, true, f.shell.w);
                int v = f.items.indexOf("volume");
                float apart = x[v + 1] - x[v] - LEVEL_TEXT;
                assertTrue(items + " in " + w + ": " + apart + " apart", apart >= 12 - 0.01f);
            }
        }
    }

    /**
     * A level at "100%" right before the clock ends 12 units or more before it, as ci/check_look.py asks of the bar: in the
     * shipped Dock with the arcade on and off, and in a layout with the pair at the end, or before its last button. The
     * level's text is centred in its slot, and the clock's starts where the clock does.
     */
    @Test public void aLevelNeverRunsIntoTheClock() throws IOException {
        String start = "{\"edge\": \"bottom\", \"items\": [";
        for (String text : new String[] {read(DOCK),
                file(start + "\"home\", \"apps\", \"settings\", \"volume\", \"brightness\", \"clock\"]}", "", ""),
                file(start + "\"brightness\", \"clock\", \"home\", \"apps\", \"settings\"]}", "", "")}) {
            for (int w = 1024; w <= 1600; w++) {
                LayoutFile f = at(text, w, 720);
                assertNull(f.error);
                for (boolean arcade : new boolean[] {false, true}) {
                    List<String> items = f.shown(arcade);
                    float[] x = LayoutFile.places(items, true, f.shell.w);
                    int b = items.indexOf("brightness");
                    assertEquals("clock", items.get(b + 1));
                    float apart = x[b + 1] - x[b] - (76 + LEVEL_TEXT) / 2;
                    assertTrue(items + " in " + w + ": " + apart + " apart", apart >= 12 - 0.01f);
                }
            }
        }
    }

    /** The most a level's percent is wide in its slot of 76. */
    private static final float LEVEL_TEXT = 64;

    private static List<String> ids(LayoutFile f) {
        List<String> out = new ArrayList<String>();
        for (LayoutFile.Card c : f.cards()) out.add(c.id);
        return out;
    }

    /**
     * The three curated layouts at the plan's sizes: each loads as it is at 1280x720 and at 1280x672, and at 1024x600 with
     * the same shell edge, backdrop and cards, Dock and Column in their small-screen variant.
     */
    @Test public void theCuratedLayoutsAtThePlansSizes() throws IOException {
        String solid = read(SOLID), dock = read(DOCK), column = read(COLUMN);
        for (int[] size : new int[][] {{1280, 720}, {1280, 672}}) {
            LayoutFile s = at(solid, size[0], size[1]), d = at(dock, size[0], size[1]), c = at(column, size[0], size[1]);
            String where = " at " + size[0] + "x" + size[1];
            assertNull("Solid" + where, s.error);
            assertNull("Dock" + where, d.error);
            assertNull("Column" + where, c.error);
            for (LayoutFile f : new LayoutFile[] {s, d, c}) assertEquals(f.name + " uses no variant" + where, 0, f.variant);
            assertEquals("Solid", s.name);
            assertEquals(Arrays.asList("turn", "speed", "media", "shortcuts"), ids(s));
            assertEquals("top", s.shell.id);
            assertTrue(s.map);
            assertEquals("bottom", d.shell.id);
            assertEquals(Arrays.asList("drive", "media"), ids(d));
            assertEquals("start", c.shell.id);
            assertEquals(1, c.panels.size());
        }
        for (String text : new String[] {solid, dock, column}) {
            LayoutFile big = at(text, 1280, 720), small = at(text, 1024, 600);
            assertNull(big.name + ": " + small.error, small.error);
            assertEquals(big.name, text == solid ? 0 : 1, small.variant);
            assertEquals(big.name, ids(big), ids(small));
            assertEquals(big.name, big.shell.id, small.shell.id);
            assertEquals(big.name, big.map, small.map);
        }
    }

    /**
     * Dock switches to its small-screen variant only where the layout itself no longer fits, and the variant loads on every
     * screen that narrow. Solid needs none: its cards stand in the same corners on every screen.
     */
    @Test public void aSmallScreenVariantStartsWhereTheLayoutStopsFitting() throws IOException {
        for (int w = 1024; w <= 2560; w++) for (int h = 600; h <= 1600; h += 200) {
            LayoutFile f = at(read(SOLID), w, h);
            assertNull(w + "x" + h + ": " + f.error, f.error);
            assertEquals(0, f.variant);
            LayoutFile.Card turn = f.cards().get(0), speed = f.cards().get(1), media = f.cards().get(2), apps = f.cards().get(3);
            near("the turn is in a corner", 16, turn.x);
            near("under the bar", f.shell.y + f.shell.h + 16, turn.y);
            near("the speed is in a corner", 16, speed.x);
            near("at the foot", h - 16, speed.y + speed.h);
            near("the music is in a corner", w - 16, media.x + media.w);
            near("beside the turn", turn.y, media.y);
            near("the shortcuts are in a corner", w - 16, apps.x + apps.w);
            near("beside the speed", h - 16, apps.y + apps.h);
        }
        for (String path : new String[] {DOCK}) {
            String text = read(path), alone = text.substring(0, text.indexOf(",\n  \"variants\"")) + "}";
            for (int w = 1024; w <= 1280; w++) {
                String where = path + " at " + w + " wide";
                LayoutFile f = at(text, w, 720);
                assertNull(where + ": " + f.error, f.error);
                // The last width of the variant is the first at which the layout fits, for the widths between the two.
                if (f.variant == 0) assertNull(where, at(alone, w, 720).error);
                else assertFalse(where, at(alone, w - 1, 720).error == null);
                if (f.variant == 1) for (int h = 600; h <= 1600; h += 8) assertNull(where + ", " + h, at(text, w, h).error);
            }
        }
    }

    /**
     * No curated layout covers the car on the map, on any screen from 1024 to 2560 wide and with the menu on either side. It
     * is in the middle of what is free beside the cards from the top to the foot: of the whole screen in Solid, and of the
     * map's own card in Column.
     */
    @Test public void theCarOnTheMapIsInSight() throws IOException {
        for (String path : new String[] {SOLID, DOCK, COLUMN}) {
            String text = read(path);
            for (int h : new int[] {600, 672, 720, 900}) for (int w = 1024; w <= 2560; w++) {
                LayoutFile f = at(text, w, h);
                assertNull(path + " at " + w + "x" + h + ": " + f.error, f.error);
                for (boolean menuAtEnd : new boolean[] {false, true}) {
                    String where = path + " at " + w + "x" + h + (menuAtEnd ? ", menu at the end" : "");
                    float[] car = f.car(f.mirrored(menuAtEnd));
                    assertFalse(where + ": covered", covers(f, f.mirrored(menuAtEnd), car));
                    if (path.equals(SOLID)) near(where + ": in the middle", w / 2f, car[0]);
                    if (path.equals(COLUMN)) near(where + ": in the middle", f.mapCard().w / 2, car[0]);
                }
            }
        }
    }

    /** Whether something is over the car at {@code car}, in units from the map's start edge and top. */
    private static boolean covers(LayoutFile f, boolean mirror, float[] car) {
        LayoutFile.Card map = f.mapPlace();
        float r = MapRules.CAR_RADIUS, x = mirror ? map.x + map.w - car[0] : map.x + car[0], y = map.y + car[1];
        List<LayoutFile.Card> over = new ArrayList<LayoutFile.Card>(f.cards());
        over.add(f.shell);
        if (f.mapCard() == null) over.addAll(f.panels);
        for (LayoutFile.Card c : over) {
            if (x + r > c.x && x - r < c.x + c.w && y + r > c.y && y - r < c.y + c.h) return true;
        }
        return x - r < map.x || x + r > map.x + map.w || y - r < map.y || y + r > map.y + map.h;
    }

    /** The car goes to the widest free part, also between two cards, and stays where it is when nothing is free. */
    @Test public void theCarGoesToTheWidestFreePart() {
        String left = card("shortcuts", 1, 1, 3, 6), right = card("media", 7, 1, 6, 6);
        LayoutFile between = at(file(TOP, left + ", " + right, ""), 1280, 720);
        assertNull(between.error, between.error);
        LayoutFile.Card a = between.cards().get(0), b = between.cards().get(1);
        near("between the cards", (a.x + a.w + b.x) / 2, between.car(false)[0]);
        LayoutFile full = at(file(TOP, card("media", 1, 1, 12, 6), ""), 1280, 720);
        assertNull(full.error, full.error);
        assertNull("nothing is free", full.car(false));
    }

    /** Panels from the top to the foot make the map a card in the one part they leave, with a gap around it; others do not. */
    @Test public void theMapIsACardWherePanelsLeaveItOnePart() throws Exception {
        for (String shell : new String[] {TOP, shell("start")}) {
            float shellW = shell.equals(TOP) ? 0 : 104, column = (1280 - shellW - 16) / 12;
            mapCard(shell, panel(1, 6, 6), shellW + 6 * column + 16, 1280 - 16);
            mapCard(shell, panel(7, 6, 6), shellW + 16, shellW + 6 * column);
            mapCard(shell, panel(9, 4, 6) + ", " + panel(1, 3, 6), shellW + 3 * column + 16, shellW + 8 * column);
            for (String two : new String[] {panel(1, 3, 6) + ", " + panel(4, 3, 6),
                panel(4, 3, 6) + ", " + panel(1, 3, 6)}) {
                mapCard(shell, two, shellW + 6 * column + 16, 1280 - 16);
            }
            for (String two : new String[] {panel(7, 3, 6) + ", " + panel(10, 3, 6),
                panel(10, 3, 6) + ", " + panel(7, 3, 6)}) {
                mapCard(shell, two, shellW + 16, shellW + 6 * column);
            }
            for (String none : new String[] {"", panel(1, 12, 3), panel(5, 2, 6) + ", " + panel(1, 3, 6),
                panel(7, 6, 3) + ", " + panel(1, 6, 6), panel(5, 4, 6), panel(1, 12, 6)}) {
                LayoutFile f = withPanels(shell, none);
                assertNull(none, f.mapCard());
                LayoutFile.Card map = f.mapPlace();
                assertEquals("the map is the screen", "0.0 0.0 1280.0 720.0", map.x + " " + map.y + " " + map.w + " " + map.h);
            }
        }
        assertNull("no map", at(file(TOP, "", ", \"panels\": [" + panel(1, 6, 6) + "]"), 1280, 720).mapCard());
    }

    /** The same on screens whose size in units is no whole number, so that the edges of the panels are rounded. */
    @Test public void theMapStaysACardWhereTheUnitsAreRounded() throws Exception {
        String column = read(COLUMN), end = file(TOP, "", ", \"backdrop\": \"map\", \"panels\": [" + panel(7, 6, 6) + "]");
        for (int w = 1000; w <= 2560; w += 40) for (int h = 480; h <= 1600; h += 24) {
            float k = LayoutFile.scale(w, h, 1);
            String where = " at " + w + "x" + h;
            LayoutFile.Card beside = LayoutFile.read(column, w, h, k, LayoutFile.CARDS).mapCard();
            assertNotNull("Column" + where, beside);
            near("Column's end" + where, w / k - 16, beside.x + beside.w);
            near("Column's foot" + where, h / k - 16, beside.y + beside.h);
            LayoutFile.Card before = LayoutFile.read(end, w, h, k, LayoutFile.CARDS).mapCard();
            assertNotNull("a panel at the end" + where, before);
            near("the start before a panel" + where, 16, before.x);
            near("the foot before a panel" + where, h / k - 16, before.y + before.h);
        }
    }

    private static String panel(int col, int cols, int rows) {
        return "{\"col\": " + col + ", \"row\": 1, \"cols\": " + cols + ", \"rows\": " + rows + "}";
    }

    private static LayoutFile withPanels(String shell, String panels) {
        LayoutFile f = at(file(shell, "", ", \"backdrop\": \"map\", \"panels\": [" + panels + "]"), 1280, 720);
        assertNull(f.error, f.error);
        return f;
    }

    private static void mapCard(String shell, String panels, float from, float to) {
        LayoutFile f = withPanels(shell, panels);
        LayoutFile.Card map = f.mapCard();
        near(panels + " start", from, map.x);
        near(panels + " end", to, map.x + map.w);
        near(panels + " top", f.area.y + 16, map.y);
        near(panels + " foot", 720 - 16, map.y + map.h);
    }

    /**
     * A layout in Broady's layouts folder is picked by its file name there. A curated layout's pick is a bare name, so a
     * file of the same name is told apart from it, and no pick opens anything outside that folder.
     */
    @Test public void aPickNamesAPlainFileInTheLayoutsFolder() {
        for (String pick : new String[] {"layouts/errands.json", "layouts/solid.json", "layouts/My layout 2.json"}) {
            assertTrue(pick, LayoutFile.inFolder(pick));
        }
        for (String pick : new String[] {"solid", "dock", "column", "", "layout.json", "tiles.json", "layouts/",
            "layouts/.json", "layouts/errands.css", "layouts/errands", "layouts/../layout.json",
            "layouts/../../../other/files/x.json", "layouts/more/errands.json", "/layouts/errands.json",
            "/sdcard/errands.json", "layouts\\errands.json"}) {
            assertFalse(pick, LayoutFile.inFolder(pick));
        }
    }

    /**
     * docs/LAYOUTS.md: a tap on the file Home uses loads it again after a change, and Column stands in for a file that
     * is gone only until the driver picks another. A tap on a curated layout already picked and used builds nothing.
     */
    @Test public void onlyATapOnTheCuratedLayoutInUseChangesNothing() {
        assertTrue("Solid, picked and used", LayoutFile.settled("solid", "solid", "solid"));
        assertFalse("another layout", LayoutFile.settled("dock", "solid", "solid"));
        assertFalse("the file Home uses", LayoutFile.settled("layouts/errands.json", "layouts/errands.json", "layouts/errands.json"));
        assertFalse("Column, in place of a file that is gone", LayoutFile.settled("column", "layouts/errands.json", "column"));
        assertFalse("the pick, once it fits the screen again", LayoutFile.settled("solid", "solid", "column"));
    }

    /** A picked layout goes by its own name, or its file's when it gives none; a layout.json always by its file's. */
    @Test public void aLayoutWithNoNameGoesByItsFileName() {
        LayoutFile named = at(file(TOP, "", ""), 1280, 720);
        LayoutFile none = at("{\"format\": 2, \"shell\": " + TOP + "}", 1280, 720);
        LayoutFile blank = at("{\"format\": 2, \"name\": \" \", \"shell\": " + TOP + "}", 1280, 720);
        LayoutFile format1 = at("{\"format\": 1, \"default\": []}", 1280, 720);
        for (LayoutFile f : new LayoutFile[] {named, none, blank, format1}) assertNull(f.error);
        assertEquals("Test", named.title("layouts/errands.json"));
        assertEquals("Test", named.title("solid"));
        assertEquals("layout.json", named.title("layout.json"));
        for (LayoutFile f : new LayoutFile[] {none, blank, format1}) {
            assertEquals("errands.json", f.title("layouts/errands.json"));
        }
    }

    /**
     * Dock has favourites, the brightness, and a minus and a plus for the volume on either side of its level, each a
     * whole target, at 1024x600 too, where it has three favourites and not four.
     */
    @Test public void dockHasFavouritesAndAMinusAndAPlusForTheVolume() throws IOException {
        for (int[] size : new int[][] {{1280, 720}, {1280, 672}, {1024, 600}}) {
            LayoutFile d = at(read(DOCK), size[0], size[1]);
            assertNull(d.error);
            assertTrue(d.items.contains("brightness"));
            assertTrue(d.items.contains(size[0] == 1280 ? "favourites:4" : "favourites:3"));
            int minus = d.items.indexOf("volume-down");
            assertTrue("no minus", minus >= 0);
            assertEquals(Arrays.asList("volume-down", "volume", "volume-up"), d.items.subList(minus, minus + 3));
            for (String item : d.items) assertTrue(item, LayoutFile.length(item, true) >= 76);
        }
    }

    /**
     * Solid loads on a unit a little short or narrow, as it did before the shell changed: 1280x660 and 1200x675 give
     * its media card less than 400 by 260, so it is the compact card there.
     */
    @Test public void solidLoadsOnShorterAndNarrowerUnits() throws IOException {
        String solid = read(SOLID);
        for (int[] size : new int[][] {{1280, 660}, {1200, 675}}) {
            String where = " at " + size[0] + "x" + size[1];
            LayoutFile s = at(solid, size[0], size[1]);
            assertNull("Solid" + where, s.error);
            assertEquals(Arrays.asList("turn", "speed", "media", "shortcuts"), ids(s));
            LayoutFile.Card media = s.cards().get(2);
            assertTrue("media is under 400x260" + where, media.w < 400 || media.h < 260);
            assertTrue("media is at least 330x220" + where, media.w >= 330 && media.h >= 220);
        }
    }

    /**
     * The built-in fallback must load on every screen Broady supports: every screen, since {@link LayoutFile#scale}
     * never leaves less than 1024 by 600 units. Swept from there to 2560 by 1600 units, in steps of 4, plus the edges
     * of its variant.
     */
    @Test public void theFallbackLoadsOnEveryScreen() throws IOException {
        String column = read(COLUMN);
        int n = 0;
        for (int w = 1024; w <= 2560; w += 4) {
            for (int h = 600; h <= 1600; h += 4) {
                LayoutFile f = at(column, w, h);
                assertNull("Column at " + w + "x" + h + ": " + f.error, f.error);
                n++;
            }
        }
        for (int w : new int[] {1199, 1200}) assertNull(at(column, w, 600).error);
        assertEquals(385 * 251, n);
    }

    /** Every curated layout keeps to the blueprint whatever the screen: none of them ever loads with an overlap. */
    @Test public void noCuratedLayoutOverlapsAtAnySize() throws IOException {
        for (String path : new String[] {SOLID, DOCK, COLUMN}) {
            String text = read(path);
            for (int w = 1024; w <= 1920; w += 32) {
                for (int h = 600; h <= 1080; h += 24) {
                    LayoutFile f = at(text, w, h);
                    if (f.error != null) continue;
                    List<LayoutFile.Card> all = new ArrayList<LayoutFile.Card>(f.cards());
                    all.add(f.shell);
                    for (int i = 0; i < all.size(); i++) {
                        LayoutFile.Card a = all.get(i);
                        assertTrue(path + " " + a + " inside " + w + "x" + h,
                                a.x >= -0.01f && a.y >= -0.01f && a.x + a.w <= w + 0.01f && a.y + a.h <= h + 0.01f);
                        for (int j = i + 1; j < all.size(); j++) {
                            LayoutFile.Card b = all.get(j);
                            boolean overlap = a.x < b.x + b.w - 0.01f && b.x < a.x + a.w - 0.01f
                                    && a.y < b.y + b.h - 0.01f && b.y < a.y + a.h - 0.01f;
                            assertTrue(path + " " + a + " and " + b + " at " + w + "x" + h, !overlap);
                        }
                    }
                }
            }
        }
    }
}
