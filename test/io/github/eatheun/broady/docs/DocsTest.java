package io.github.eatheun.broady.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

import io.github.eatheun.broady.cards.custom.CardCheck;
import io.github.eatheun.broady.cards.custom.CardFile;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.ThemeFile;

/**
 * docs/THEMING.md and docs/LAYOUTS.md say what the app does: every rule of the shipped theme.css is documented with its
 * value, every shell item and card with its size, and every worked example reads. And the look stays in theme.css: no
 * colour is written in the code.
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

    /** A colour as theme.css writes it, or "-" for none. */
    private static String cell(Integer c) {
        if (c == null) return "-";
        String rgb = String.format("%06X", c & 0xFFFFFF);
        return "`#" + rgb + (c >>> 24 == 0xFF ? "" : String.format("%02X", c >>> 24)) + "`";
    }

    private static void has(String doc, String row) {
        assertTrue("not documented: " + row, doc.contains("\n" + row));
    }

    /** Whether a table has a row that starts with {@code name} and ends in {@code end}. */
    private static boolean row(String doc, String name, String end) {
        return Pattern.compile("(?m)^\\| `" + name + "` \\| .*" + Pattern.quote(end) + "$").matcher(doc).find();
    }

    @Test public void everyRuleOfTheShippedThemeIsDocumentedWithItsValue() throws IOException {
        String doc = theming();
        ThemeFile t = ThemeFile.parse(read("res/raw/theme.css"));
        assertNotNull(t);
        for (String rule : t.day.keySet()) {
            has(doc, "| `" + rule + "` | " + cell(t.day.get(rule)) + " | " + cell(t.night.get(rule)) + " | ");
        }
        for (Map.Entry<String, Float> e : t.numbers.entrySet()) {
            has(doc, "| `" + e.getKey() + "` | `" + Math.round(e.getValue()) + "` | ");
        }
        for (Map.Entry<String, String> e : t.fonts.entrySet()) {
            has(doc, "| `" + e.getKey() + "` | `" + e.getValue() + "` | ");
        }
        TreeSet<String> contrast = new TreeSet<String>(t.dayContrast.keySet());
        contrast.addAll(t.nightContrast.keySet());
        assertFalse(contrast.isEmpty());
        for (String rule : contrast) {
            has(doc, "| `" + rule + "` | " + cell(t.dayContrast.get(rule)) + " | " + cell(t.nightContrast.get(rule))
                    + " |\n");
        }
    }

    /** Each theme example is written to go at the end of a copy of theme.css, so it is read there. */
    @Test public void everyThemeExampleReads() throws IOException {
        String shipped = read("res/raw/theme.css");
        List<String> examples = blocks(theming(), "css theme");
        assertEquals(3, examples.size());
        for (String e : examples) assertNotNull("does not read: " + e, ThemeFile.parse(shipped + "\n" + e));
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
        assertEquals(CardCheck.checkFile("index.html", read("examples/cards/hello/index.html")),
                CardCheck.checkFile("index.html", read(dir + "index.html")));
        for (String name : new String[] {"style.css", "app.js"}) {
            assertEquals(name, CardCheck.checkFile(name, read("examples/cards/hello/" + name)),
                    CardCheck.checkFile(name, read(dir + name)));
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

    /**
     * Every colour the app draws comes from theme.css. Two files may hold eight-digit numbers: the reader that turns
     * the theme's colours into Android's, and the ADB protocol, whose numbers are not colours.
     */
    @Test public void noColourIsWrittenInTheCode() throws IOException {
        Pattern colour = Pattern.compile("0x[0-9A-Fa-f]{8}\\b|\\bColor\\.|\"#[0-9A-Fa-f]{3,8}\"");
        List<Path> files;
        try (Stream<Path> all = Files.walk(Paths.get("src"))) {
            files = all.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
        }
        assertFalse(files.isEmpty());
        for (Path p : files) {
            if (p.endsWith("ThemeFile.java") || p.endsWith("LocalAdb.java")) continue;
            Matcher m = colour.matcher(read(p.toString()));
            assertFalse(p + " writes a colour", m.find());
        }
    }

    /** The window's first colour, before the theme is read, is the built-in day look's, so the start does not flash. */
    @Test public void theStartWindowIsTheDayWindow() throws IOException {
        Integer window = ThemeFile.parse(read("res/raw/theme.css")).day.get("window");
        assertTrue(read("res/values/styles.xml").contains("<color name=\"bg\">#" + String.format("%08X", window)));
    }
}
