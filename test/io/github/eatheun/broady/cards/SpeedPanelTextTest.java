package io.github.eatheun.broady.cards;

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

/**
 * The speed panel on Home gives its own status texts a box 96 design units wide and 58 tall, in 15-unit
 * sans-serif-medium, beside the speedometer. Each of those texts must fit the box in full at the normal text size,
 * in every language the app ships; a longer one would end in an ellipsis.
 *
 * <p>The widths are the advance widths of Roboto Medium, the font Android 10 draws sans-serif-medium with, from the
 * hmtx table of Roboto-Medium.ttf in AOSP platform/external/roboto-fonts (android10-release): 2048 units to the em,
 * ascender 1900, descender -500. Kerning is left out; in Roboto it only narrows text. Lines break at spaces, with as
 * many words on a line as fit.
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

    /** The panel's text box with the speedometer shown: from 158 to 254 across and from 28 to 86 down. */
    private static final float SIZE = 15, WIDTH = 254 - 158, HEIGHT = 86 - 28;

    /** The texts the panel shows when the navigation app has not written one. */
    private static final String[] KEYS = {"nav_active_footer", "nav_off_short", "nav_need_notif_short"};

    @Test public void everyPanelTextFitsItsLinesInEveryLanguage() throws Exception {
        int lines = (int) (HEIGHT / ((ASCENDER - DESCENDER) / UPEM * SIZE));
        File[] dirs = new File("res").listFiles((d, name) -> name.equals("values") || name.startsWith("values-"));
        assertNotNull("run from the project folder", dirs);
        int languages = 0;
        for (File dir : dirs) {
            File file = new File(dir, "strings.xml");
            if (!file.isFile()) continue;
            languages++;
            Map<String, String> strings = read(file);
            for (String key : KEYS) {
                String text = strings.get(key);
                assertNotNull(file + " has no " + key, text);
                List<String> wrapped = wrap(text);
                assertTrue(file + " " + key + " needs " + wrapped.size() + " lines, the panel has " + lines + ": "
                        + wrapped, wrapped.size() <= lines);
            }
        }
        assertTrue("both shipped languages are checked", languages >= 2);
    }

    /** The lines a text breaks into at spaces. A word wider than the box fails the test. */
    private static List<String> wrap(String text) {
        List<String> lines = new ArrayList<String>();
        String line = "";
        for (String word : text.split(" ")) {
            assertTrue("\"" + word + "\" is wider than the panel", width(word) <= WIDTH);
            String longer = line.isEmpty() ? word : line + " " + word;
            if (width(longer) <= WIDTH) {
                line = longer;
            } else {
                lines.add(line);
                line = word;
            }
        }
        lines.add(line);
        return lines;
    }

    /** The width of a text in design units. */
    private static float width(String s) {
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
