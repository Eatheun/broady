package io.github.eatheun.broady.cards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import io.github.eatheun.broady.core.NotifText;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.TextFit;

/**
 * The texts Broady shows of its own on the speed card, in the drive card's footer and in the shell are 24 units and must
 * fit their boxes in full at the normal text size, in every language the app ships; a longer one would end in an
 * ellipsis. Each box is the smallest its card draws it, with the speedometer shown. What is read while driving, the next
 * turn and the trip, is 32 units in every curated layout on every screen, and shows whole: a common instruction in its two
 * lines, and of the trip as many parts as fit, always with the arrival time. At the large text size, 1.2 times the
 * normal one, a text is held back only as far as its box needs.
 *
 * <p>The widths are the advance widths of Roboto Medium, the font Android 10 draws sans-serif-medium with, from the
 * hmtx table of Roboto-Medium.ttf in AOSP platform/external/roboto-fonts (android10-release): 2048 units to the em,
 * ascender 1900, descender -500. The hint and the conditions are in Roboto Regular, which is no wider, so they are
 * measured the same way. Kerning is left out; in Roboto it only narrows text. Lines break at spaces, with as many
 * words on a line as fit.
 */
public class SpeedPanelTextTest {
    private static final float UPEM = 2048, ASCENDER = 1900, DESCENDER = -500;
    /** The height of a line of size 1. */
    private static final float LINE = (ASCENDER - DESCENDER) / UPEM;
    private static final String CHARS =
            " %',-.0123456789:ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz\u00b7";
    private static final int[] ADVANCE = {
        510, 1504, 346, 451, 673, 572,
        1164, 1164, 1164, 1164, 1164, 1164, 1164, 1164, 1164, 1164, 543,
        1363, 1293, 1337, 1338, 1158, 1126, 1395, 1456, 578, 1137, 1291, 1109, 1793,
        1455, 1414, 1310, 1414, 1279, 1237, 1244, 1336, 1326, 1803, 1296, 1248, 1234,
        1109, 1153, 1073, 1157, 1099, 726, 1161, 1137, 524, 513, 1069, 524, 1783,
        1139, 1166, 1153, 1163, 720, 1058, 682, 1138, 1014, 1522, 1031, 997, 1031, 578,
    };

    static final float SIZE = 24, LARGE = 1.2f;

    /** The texts the speed card and the drive card show when the navigation app has not written one. */
    private static final String[] NAV = {"nav_active_short", "nav_off_short", "nav_need_notif_short"};
    private static final String[] CONDITIONS = {"weather_allow_location", "weather_clear", "weather_cloudy",
        "weather_drizzle", "weather_fog", "weather_none", "weather_partly", "weather_rain", "weather_rain_heavy", "weather_rain_light",
        "weather_rain_moderate", "weather_snow", "weather_thunder", "weather_waiting_gps"};

    private static final String TURN = "Turn right onto Example Street", TRIP = "12 min \u00b7 8.4 km \u00b7 ETA 09:12";
    private static final float TEXT = TurnBox.DRIVING;
    /** Every card a curated layout puts on these screens, and what is left of a drive card's map. */
    private static final int[][] SCREENS = {{1280, 720}, {1280, 672}, {1024, 600}, {1920, 1080}, {1920, 720}};

    @Test public void theSpeedCardDestinationFitsTwoLines() throws Exception {
        fits(NAV, speedText(264, 140) - 26, 58);
    }

    @Test public void theSpeedCardHintFitsOneLine() throws Exception {
        fits(new String[] {"nav_hint"}, speedText(264, 140), 48);
    }

    @Test public void theDriveCardFooterFitsOneLine() throws Exception {
        fits(NAV, mapW(518) - 80, TurnBox.TRIP_H);
    }

    @Test public void theSpeedCardShowsTheTripInDrivingSize() throws Exception {
        for (LayoutFile.Card c : curated("speed")) {
            float w = speedText(c.w, c.h);
            assertEquals(c.w + "x" + c.h, "12 min\n8.4 km\nETA 09:12", NotifText.tripLines(TRIP, t -> onLines(t, w, c.h - 24)));
            for (String part : TRIP.split(" \u00b7 ")) assertTrue(part + " in " + w, width(part, TEXT) <= w);
        }
    }

    @Test public void theDriveCardShowsTheArrivalTime() throws Exception {
        for (LayoutFile.Card c : curated("drive")) {
            float w = mapW(c.w) - 80;
            String shown = NotifText.trip(TRIP, t -> onLines(t, w, TurnBox.TRIP_H));
            assertTrue(c.w + ": " + shown, shown.startsWith("12 min") && shown.endsWith("ETA 09:12"));
        }
        assertEquals("the least card", "ETA 09:12",
                NotifText.trip(TRIP, t -> onLines(t, mapW(518) - 80, TurnBox.TRIP_H)));
    }

    @Test public void theNextTurnIsInDrivingSizeAndWholeInEveryCuratedLayout() throws Exception {
        for (LayoutFile.Card c : curated("turn")) turnIsWhole(c.w, c.h);
        for (LayoutFile.Card c : curated("drive")) {
            turnIsWhole(TurnBox.width(mapW(c.w)), TurnBox.height(c.h - 20));
        }
    }

    private static void turnIsWhole(float w, float h) {
        String where = w + "x" + h;
        TurnBox b = new TurnBox(w, h);
        assertEquals(where, TurnBox.DRIVING, b.size, 0);
        for (String far : new String[] {"300 m", "1.5 km", "in 300 m"}) {
            assertTrue(where + " " + far, width(far, TEXT) <= b.bigW);
        }
        assertTrue(where, onLines(TURN, b.textW, b.textH));
        assertTrue(where + " with no distance", onLines(TURN, b.bigW, b.allH));
        assertInside(where, b, w, h);
    }

    private static void assertInside(String where, TurnBox b, float w, float h) {
        assertTrue(where, b.y >= 0 && b.textY >= b.y + b.arrow && b.textY + b.textH <= h && b.y + b.allH <= h);
        assertTrue(where, b.arrow >= TEXT * LINE && b.bigX + b.bigW <= w && b.textX + b.textW <= w);
    }

    /** A card at its least size keeps the whole instruction, in smaller text. */
    @Test public void theLeastCardsShowTheWholeInstruction() {
        float[][] boxes = {{264, 100}, {TurnBox.width(mapW(518)), TurnBox.height(200 - 20)}};
        for (float[] box : boxes) {
            TurnBox b = new TurnBox(box[0], box[1]);
            assertTrue(box[0] + "x" + box[1], wrap(TURN, b.textW * SIZE / b.size).size() * b.size * LINE <= b.textH);
            assertInside(box[0] + "x" + box[1], b, box[0], box[1]);
        }
    }

    /**
     * A line of size 1 in Noto Sans CJK, Android's font for Chinese, by the font's own metrics: ascender 1160 and
     * descender -288, 1000 to the em. Each letter is one em wide.
     */
    private static final float TALL = 1.448f;

    /** Whatever the height of the box, a distance in tall letters is whole and leaves a whole line under it. */
    @Test public void aDistanceInTallLettersIsWholeOverTheInstruction() {
        for (float h = 100; h <= TurnBox.H; h++) {
            TurnBox b = new TurnBox(264, h);
            float[] big = b.big(TEXT * TALL);
            float foot = big[0] + big[1], end = b.textY + b.textH;
            assertTrue(h + ": the distance is cut", big[0] >= 0 && big[1] >= TEXT * TALL);
            assertTrue(h + ": the instruction is cut", foot >= b.textY && end - foot >= b.size * TALL && end <= h);
            assertEquals(h + ": the top of a Latin distance", b.y, b.big(TEXT * LINE)[0], 0);
            assertEquals(h + ": the height of a Latin distance", b.arrow, b.big(TEXT * LINE)[1], 0);
        }
    }

    /** Dock at 1024x600: a street of seven letters is too wide to stand beside the arrow, and whole under it. */
    @Test public void aStreetInTallLettersIsWholeUnderItsDistanceInDock() {
        TurnBox b = new TurnBox(300, 128);
        float[] big = b.big(TEXT * TALL);
        assertTrue("beside the arrow", 7 * TEXT > b.bigW && 3 * TEXT <= b.bigW);
        assertTrue("under it", 7 * TEXT <= b.textW && TEXT * TALL <= b.textH);
        assertEquals("the instruction stays where it is", b.textY, big[0] + big[1], 0);
    }

    /** The trip's box is as high as its line, on the map and over nothing; for Latin text it is as it was. */
    @Test public void theTripBoxHoldsALineOfTallLetters() {
        for (float scale : new float[] {1, LARGE}) {
            assertEquals("Latin at " + scale, 48, TurnBox.tripH(TEXT * scale * LINE), 0);
            assertTrue("tall at " + scale, TurnBox.tripH(TEXT * scale * TALL) >= TEXT * scale * TALL);
        }
        assertTrue("it ends on the map", TurnBox.tripH(200) <= TurnBox.TRIP_UP);
    }

    @Test public void theCarIsClearOfTheTurnAndTheTripOnTheCardsMap() throws Exception {
        List<LayoutFile.Card> cards = curated("drive");
        for (LayoutFile.Card c : cards) carIsClear(mapW(c.w), c.h - 20);
        carIsClear(mapW(518), 200 - 20);
        carIsClear(518 - 20, 200 - 20);
    }

    private static void carIsClear(float w, float h) {
        float[] car = TurnBox.car(w, h);
        float r = TurnBox.CAR / 2, right = TurnBox.AT + TurnBox.width(w), bottom = TurnBox.AT + TurnBox.height(h);
        String where = w + "x" + h + ": " + car[0] + ", " + car[1];
        assertTrue(where, car[0] - r >= right || car[1] - r >= bottom);
        assertTrue(where, car[0] - r >= 0 && car[0] + r <= w && car[1] - r >= 0 && car[1] + r <= h - TurnBox.TRIP_UP);
    }

    @Test public void aTurnIsHeldBackAtTheLargeSizeOnlyAsFarAsNeeded() {
        TurnBox b = new TurnBox(320, 147);
        assertEquals("a distance", TEXT * LARGE, TextFit.size(TEXT, LARGE, s -> onLines("300 m", s, b.bigW, b.arrow)), 0);
        float size = TextFit.size(TEXT, LARGE, s -> onLines(TURN, s, b.textW, b.textH));
        assertTrue("held back to " + size, size > TEXT && size < TEXT * LARGE);
        assertEquals("never under normal", TEXT,
                TextFit.size(TEXT, LARGE, s -> onLines(TURN + " " + TURN, s, b.textW, b.textH)), 0);
    }

    /**
     * In Dock at 1024x600 the distance has 42 units of height, which hold a line of 35.84 units: of the quarter steps
     * down from 38.4, that is 35.65. Each new distance is measured to find it, but not at every size on the way.
     */
    @Test public void aNewDistanceIsNotMeasuredSizeBySize() {
        TurnBox b = new TurnBox(300, 128);
        assertEquals(42, b.arrow, 0);
        for (String far : new String[] {"300 m", "250 m", "1.5 km", "in 300 m"}) {
            int[] measured = {0};
            assertEquals(far, 35.65f, TextFit.size(TEXT, LARGE, s -> {
                measured[0]++;
                return onLines(far, s, b.bigW, b.arrow);
            }), 0.001f);
            assertTrue(far + " was measured " + measured[0] + " times", measured[0] <= 6);
        }
    }

    /** Solid at 1280x720: at the large text size this title is held back, and the artist, which would fit, with it. */
    @Test public void anArtistIsNeverLargerThanTheTitleOverIt() {
        String title = "Long Drive Home", artist = "The Example Band";
        float w = 191;
        for (String[] track : new String[][] {{title, "Short"}, {"Short", title + artist}, {title, artist}, {"A", "B"}}) {
            float[] size = TextFit.titled(SIZE, LARGE, s -> width(track[0], s) <= w, s -> width(track[1], s) <= w);
            assertTrue(track[0] + " at " + size[0] + " over " + track[1] + " at " + size[1], size[0] >= size[1]);
            assertTrue("under normal", size[1] >= SIZE);
        }
        float[] both = TextFit.titled(SIZE, LARGE, s -> width(title, s) <= w, s -> true);
        assertTrue("the title is held back to " + both[0], both[0] < SIZE * LARGE);
        assertEquals("the artist is as large as the title", both[0], both[1], 0);
        assertEquals("a short title is not held back by the artist", SIZE * LARGE,
                TextFit.titled(SIZE, LARGE, s -> true, s -> false)[0], 0);
    }

    /** Whatever the room, the size is the largest quarter step that fits, or the normal one. */
    @Test public void theLargeSizeIsHeldBackToTheFirstStepThatFits() {
        for (float room = 30; room <= 40; room += 0.1f) {
            float most = room;
            float size = TextFit.size(TEXT, LARGE, s -> s <= most);
            String where = size + " in " + room;
            assertEquals(where + ": a step", 0, size == TEXT ? 0 : (TEXT * LARGE - size) % 0.25f, 0);
            assertTrue(where + ": fits", size <= most || size == TEXT);
            assertTrue(where + ": the next step fits too", size == TEXT * LARGE || size + 0.25f > most);
        }
    }

    /** The cards of this name in the curated layouts, on every screen. */
    private static List<LayoutFile.Card> curated(String id) throws Exception {
        List<LayoutFile.Card> out = new ArrayList<LayoutFile.Card>();
        for (String layout : new String[] {"solid", "dock", "column"}) {
            String text = new String(Files.readAllBytes(Paths.get("res/raw/" + layout + ".json")), StandardCharsets.UTF_8);
            for (int[] s : SCREENS) {
                for (LayoutFile.Card c : LayoutFile.read(text, s[0], s[1], 1, LayoutFile.CARDS).cards()) {
                    if (id.equals(c.id)) out.add(c);
                }
            }
        }
        assertTrue("no curated layout has " + id, out.size() >= SCREENS.length);
        return out;
    }

    /** The width of the texts on a speed card, and of the map on a drive card, with the speedometer shown. */
    private static float speedText(float w, float h) {
        return w - (10 + Dial.box(w, h) + 12) - 10;
    }

    private static float mapW(float w) {
        return w - 10 - 184;
    }

    @Test public void theShellConditionsFitOneLine() throws Exception {
        fits(CONDITIONS, 200 - 66, 32);
    }

    /** The Location row in Settings, on a screen 1024 units wide with the shell down its side, at the large text size. */
    @Test public void theLocationRowFitsOneLineAtTheLargeSize() throws Exception {
        float row = 1024 - 24 - 128;
        fits(new String[] {"settings_location_desc"}, (row - 2 * 28 - 200 - 24) / LARGE, 32);
    }

    /** The Custom cards row on the 1280-unit stage, which is scaled by 0.8 at 1024x600, with Column's shell down its side. */
    @Test public void theCustomCardsRowFitsOneLineInColumn() throws Exception {
        float row = (1024 - 104 - 2 * LayoutFile.GAP) / 0.8f;
        fits(new String[] {"settings_custom_cards_desc"}, row - 2 * 28 - (2 * 120 + 8) - 24, 32);
    }

    /** Each of {@code keys}, in every strings.xml, wrapped at {@code width} fits the lines {@code height} holds. */
    private static void fits(String[] keys, float width, float height) throws Exception {
        int lines = lines(height);
        File[] dirs = new File("res").listFiles((d, name) -> name.equals("values") || name.startsWith("values-"));
        assertNotNull("run from the project folder", dirs);
        int languages = 0;
        for (File dir : dirs) {
            File file = new File(dir, "strings.xml");
            if (!file.isFile()) continue;
            languages++;
            Map<String, String> strings = read(file);
            for (String key : keys) {
                String text = strings.get(key);
                assertNotNull(file + " has no " + key, text);
                List<String> wrapped = wrap(text, width);
                assertTrue(file + " " + key + " needs " + wrapped.size() + " lines, the box has " + lines + ": "
                        + wrapped, wrapped.size() <= lines);
            }
        }
        assertTrue("both shipped languages are checked", languages >= 2);
    }

    /** Whether a text of driving size, its own line breaks kept, fits a box of this size. */
    private static boolean onLines(String text, float width, float height) {
        return onLines(text, TEXT, width, height);
    }

    private static boolean onLines(String text, float size, float width, float height) {
        int n = 0;
        for (String line : text.split("\n")) n += wrap(line, width * SIZE / size).size();
        return n * size * LINE <= height;
    }

    /** How many lines of text a box of this height holds. */
    private static int lines(float height) {
        return (int) (height / ((ASCENDER - DESCENDER) / UPEM * SIZE));
    }

    /** The lines a text breaks into at spaces. A word wider than the box fails the test. */
    private static List<String> wrap(String text, float width) {
        List<String> lines = new ArrayList<String>();
        String line = "";
        for (String word : text.split(" ")) {
            assertTrue("\"" + word + "\" is wider than the box", width(word) <= width);
            String longer = line.isEmpty() ? word : line + " " + word;
            if (width(longer) <= width) {
                line = longer;
            } else {
                lines.add(line);
                line = word;
            }
        }
        lines.add(line);
        return lines;
    }

    private static float width(String s, float size) {
        return width(s) * size / SIZE;
    }

    /** The width of a text of 24 units in Roboto Medium, in design units. */
    static float width(String s) {
        float units = 0;
        for (char ch : s.toCharArray()) {
            int i = CHARS.indexOf(ch);
            if (i < 0) fail("no Roboto Medium width for '" + ch + "'; add it from the font's hmtx table");
            units += ADVANCE[i];
        }
        return units / UPEM * SIZE;
    }

    /** The strings of one strings.xml, as Android reads them: escapes undone and spaces folded. */
    private static Map<String, String> read(File file) throws Exception {
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
                .getElementsByTagName("string");
        Map<String, String> out = new HashMap<String, String>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            String text = e.getTextContent().trim().replaceAll("\\s+", " ").replace("\\'", "'").replace("\\\"", "\"");
            out.put(e.getAttribute("name"), text);
        }
        return out;
    }
}
