package io.github.eatheun.broady.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import io.github.eatheun.broady.cards.custom.CardCheck;
import io.github.eatheun.broady.cards.custom.CardFile;
import io.github.eatheun.broady.ui.LayoutFile;

/**
 * docs/LAYOUTS.md and the custom card in docs/THEMING.md say what the app does: every shell item and card is documented
 * with its size, and every worked example reads. The colours in docs/THEMING.md are checked by ui/ThemingDocTest.
 */
public class DocsTest {
    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    private static String theming() throws IOException {
        return read("docs/THEMING.md");
    }

    private static String layouts() throws IOException {
        return read("docs/LAYOUTS.md");
    }

    /** The fenced blocks of a document that open with {@code info}. */
    private static List<String> blocks(String doc, String info) {
        List<String> out = new ArrayList<String>();
        Matcher m = Pattern.compile("(?ms)^```" + info + "\\n(.*?)^```$").matcher(doc);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    private static void has(String doc, String row) {
        assertTrue("not documented: " + row, doc.contains("\n" + row));
    }

    /** Whether a table has a row that starts with {@code name} and ends in {@code end}. */
    private static boolean row(String doc, String name, String end) {
        return Pattern.compile("(?m)^\\| `" + name + "` \\| .*" + Pattern.quote(end) + "$").matcher(doc).find();
    }

    @Test public void theExampleCardIsQuotedAsItIsAndPassesTheCheck() throws IOException {
        String doc = theming(), dir = "examples/cards/clock/";
        for (String name : new String[] {"card.json", "index.html", "style.css", "app.js"}) {
            String text = read(dir + name);
            assertTrue("THEMING.md must quote " + dir + name, doc.contains("\n" + text + "```\n"));
        }
        CardFile card = CardFile.parse(read(dir + "card.json"));
        assertNotNull(card);
        assertEquals("clock", card.id);
        for (String name : new String[] {"index.html", "style.css", "app.js"}) {
            assertEquals("the first line with a problem in " + name, 0, CardCheck.checkFile(name, read(dir + name)));
        }
    }

    @Test public void everyItemCardAndMinimumIsDocumented() throws IOException {
        String doc = layouts();
        for (String item : LayoutFile.ITEMS) {
            String each = "favourites".equals(item) ? " each" : "";
            int n = Math.max(1, LayoutFile.favourites(item));
            String sizes = " | " + Math.round(LayoutFile.length(item, true) / n) + each + " | "
                    + Math.round(LayoutFile.length(item, false) / n) + each + " |";
            assertTrue("not documented: " + item + sizes, row(doc, item, sizes));
        }
        int cards = 0;
        for (String card : LayoutFile.CARDS) {
            float[] min = LayoutFile.min(card);
            if (min == null) continue;
            cards++;
            String size = " | " + Math.round(min[0]) + "x" + Math.round(min[1]) + " | "
                    + (LayoutFile.fills(card) ? "Fills it" : "Centred") + " |";
            assertTrue("not documented: " + card + size, row(doc, card, size));
        }
        assertEquals("every format 1 card but the map is a format 2 card", LayoutFile.CARDS.length - 1, cards);
        for (String edge : new String[] {LayoutFile.TOP, LayoutFile.BOTTOM, LayoutFile.START}) {
            has(doc, "| `" + edge + "` | ");
        }
    }

    /** Every layout example loads at 1280x720, and one with a variant for a small screen at 1024x600 too. */
    @Test public void everyLayoutExampleLoads() throws IOException {
        List<String> examples = blocks(layouts(), "json layout");
        assertEquals(5, examples.size());
        for (String e : examples) {
            assertNull(e, LayoutFile.read(e, 1280, 720, 1, LayoutFile.CARDS).error);
            if (!e.contains("\"variants\"")) continue;
            LayoutFile small = LayoutFile.read(e, 1024, 600, 1, LayoutFile.CARDS);
            assertNull(e, small.error);
            assertEquals(1, small.variant);
        }
    }
}
