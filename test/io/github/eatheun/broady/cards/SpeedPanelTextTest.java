package io.github.eatheun.broady.cards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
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
 * The drive status texts on Home are 24 units and must fit their boxes in full at the normal text size, in every
 * language the app ships; a longer one would end in an ellipsis. Each box is the smallest its card draws it, with the
 * speedometer shown: the speed card's destination, 106 wide and 58 tall beside the pin, and its hint, 132 by 48 under
 * it; the drive card's footer, 244 by 42 at the card's least width of 518; and the conditions in a top or bottom
 * shell, 134 by 32. While the navigation app says something about the trip, the speed card's hint makes room for it,
 * 106 by 106, and what does not fit a card is left out, but never the arrival time. At the large text size, 1.2 times
 * the normal one, a box of two lines grows, and a text in it is held back only when it still does not fit: the turn
 * card's instruction, 178 by 58, the drive card's, 196 by 58, and the speed card's destination. The distance over the
 * turn card's instruction, 178 wide, is held back the same way.
 *
 * <p>The widths are the advance widths of Roboto Medium, the font Android 10 draws sans-serif-medium with, from the
 * hmtx table of Roboto-Medium.ttf in AOSP platform/external/roboto-fonts (android10-release): 2048 units to the em,
 * ascender 1900, descender -500. The hint and the conditions are in Roboto Regular, which is no wider, so they are
 * measured the same way. Kerning is left out; in Roboto it only narrows text. Lines break at spaces, with as many
 * words on a line as fit.
 */
public class SpeedPanelTextTest {
    private static final float UPEM = 2048, ASCENDER = 1900, DESCENDER = -500;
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

    @Test public void theSpeedCardDestinationFitsTwoLines() throws Exception {
        fits(NAV, 254 - 148, 86 - 28);
    }

    @Test public void theSpeedCardHintFitsOneLine() throws Exception {
        fits(new String[] {"nav_hint"}, 254 - 122, 48);
    }

    @Test public void theDriveCardFooterFitsOneLine() throws Exception {
        fits(NAV, 518 - 184 - 10 - 80, 42);
    }

    @Test public void theSpeedCardShowsTheArrivalTime() {
        assertEquals("12 min \u00b7 ETA 09:12", trip("12 min \u00b7 8.4 km \u00b7 ETA 09:12", 254 - 148, 134 - 28));
        assertEquals("10:42 AM ETA", trip("1 hr 25 min \u00b7 108 km \u00b7 10:42 AM ETA", 254 - 148, 134 - 28));
    }

    @Test public void theDriveCardShowsTheArrivalTime() {
        float width = 518 - 184 - 10 - 80;
        assertEquals("12 min \u00b7 ETA 09:12", trip("12 min \u00b7 8.4 km \u00b7 ETA 09:12", width, 42));
        assertEquals("10:42 AM ETA", trip("1 hr 25 min \u00b7 108 km \u00b7 10:42 AM ETA", width, 42));
    }

    @Test public void theTurnCardShowsTheWholeInstructionAtTheLargeSize() {
        String text = "Turn right onto Example Street";
        float box = grown(58);
        assertTrue("it is cut at the full large size", linesAt(SIZE * LARGE, text, 178) > linesIn(SIZE * LARGE, box));
        float size = sizeIn(text, 178, box);
        assertTrue("whole at " + size, linesAt(size, text, 178) <= linesIn(size, box));
        assertTrue("larger than normal, at " + size, size > SIZE);
    }

    @Test public void aTextOfTwoLinesKeepsTheFullLargeSize() {
        assertEquals("turn card", SIZE * LARGE, sizeIn("Turn left onto Elm Street", 178, grown(58)), 0);
        float drive = new TurnBox(LayoutFile.min("drive")[1]).textH;
        assertEquals("drive card", SIZE * LARGE, sizeIn("Turn left onto Elm Street", 196, grown(drive)), 0);
        assertEquals("speed card", SIZE * LARGE, sizeIn("Allow access", 254 - 148, grown(86 - 28)), 0);
    }

    @Test public void theLowestDriveCardShowsTheWholeInstruction() {
        float card = LayoutFile.min("drive")[1];
        TurnBox box = new TurnBox(card);
        assertTrue("two lines in " + box.textH,
                linesAt(SIZE, "Turn right onto Example Street", 196) <= linesIn(SIZE, box.textH));
        assertTrue("the instruction ends in the box", box.textY + box.textH <= box.h);
        assertTrue("the distance starts in the box, at " + box.titleY, box.titleY >= 0);
        assertTrue("the instruction is under the distance", box.titleY + TurnBox.TITLE_H <= box.textY);
        assertTrue("the box ends over the footer", TurnBox.Y + box.h <= card - 74);
    }

    @Test public void theTurnCardTitleIsHeldBackOnlyWhenItIsTooWide() {
        assertEquals(SIZE * LARGE, TextFit.size(SIZE, LARGE, s -> linesAt(s, "300 m", 178) == 1), 0);
        float size = TextFit.size(SIZE, LARGE, s -> linesAt(s, "Example Street", 178) == 1);
        assertTrue("held back to " + size, size > SIZE && size < SIZE * LARGE);
        assertEquals("never under normal", SIZE,
                TextFit.size(SIZE, LARGE, s -> linesAt(s, "Turn right onto Example Street", 178) == 1), 0);
    }

    @Test public void theShellConditionsFitOneLine() throws Exception {
        fits(CONDITIONS, 200 - 66, 32);
    }

    /** The Location row in Settings, on a screen 1024 units wide with the shell down its side, at the large text size. */
    @Test public void theLocationRowFitsOneLineAtTheLargeSize() throws Exception {
        float row = 1024 - 24 - 128;
        fits(new String[] {"settings_location_desc"}, (row - 2 * 28 - 200 - 24) / LARGE, 32);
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

    /** What a card shows of a trip text in a box of this size. */
    private static String trip(String text, float width, float height) {
        return NotifText.trip(text, t -> wrap(t, width).size() <= lines(height));
    }

    /** The height of a box of two lines placed this high, once it has grown for the large text size. */
    private static float grown(float height) {
        float size = SIZE * LARGE;
        return TextFit.grow(height, -ASCENDER / UPEM * size, -DESCENDER / UPEM * size, 2, LARGE)[1];
    }

    /** The size a text is shown at in a box of this size, with the large text size chosen. */
    private static float sizeIn(String text, float width, float height) {
        return TextFit.size(SIZE, LARGE, s -> linesAt(s, text, width) <= linesIn(s, height));
    }

    /** How many lines a text of this size takes in a box of this width. */
    private static int linesAt(float size, String text, float width) {
        return wrap(text, width * SIZE / size).size();
    }

    /** How many lines of text of this size a box of this height holds. */
    private static int linesIn(float size, float height) {
        return lines(height * SIZE / size);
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
