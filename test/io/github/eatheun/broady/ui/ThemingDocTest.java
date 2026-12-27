package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * docs/THEMING.md has every colour with its value in Stone, says what became of every old name, and its examples
 * read.
 */
public class ThemingDocTest {
    private static String doc() throws Exception {
        return PaletteTest.read("docs/THEMING.md");
    }

    private static Palette stone() throws Exception {
        return PaletteTest.shipped().get("stone");
    }

    /** The rows of the document's tables that start with a name and two colours. */
    private static Matcher rows() throws Exception {
        return Pattern.compile("(?m)^\\| `([a-z0-9-]+)` \\| `(#\\w+)` \\| `(#\\w+)` \\|(.*)").matcher(doc());
    }

    @Test public void everyColourIsThereWithItsValues() throws Exception {
        int normal = 0, contrast = 0;
        for (Matcher m = rows(); m.find();) {
            boolean high = m.group(4).isEmpty();
            for (int night = 0; night < 2; night++) {
                assertEquals(m.group(), RuleFile.colour(m.group(2 + night)).intValue(),
                        stone().look(night == 1, high).applyAsInt(m.group(1)));
            }
            if (high) contrast++;
            else normal++;
        }
        assertEquals(count("stone day", "day"), normal);
        assertEquals(count("stone day-contrast"), contrast);
    }

    /** How many colours these blocks of the file have. */
    private static int count(String... blocks) throws Exception {
        int n = 0;
        for (String block : blocks) {
            Matcher m = Pattern.compile("(?m)^" + block + " \\{([^}]*)}").matcher(PaletteTest.read("res/raw/palettes.css"));
            assertTrue(block, m.find());
            n += m.group(1).split(";").length - 1;
        }
        return n;
    }

    /** Every name of the last old theme.css is in the document, and one that has a new name is there with that. */
    @Test public void everyOldNameHasItsPlace() throws Exception {
        String doc = doc();
        ThemeFile old = ThemeFile.parse(PaletteTest.read("test/old-theme.css"), stone());
        for (String gone : old.gone) assertTrue(gone, doc.contains("`" + gone + "`"));
        int renamed = 0;
        for (Matcher m = Pattern.compile("(?m)^\\| `([a-z0-9-]+)` \\| `([a-z0-9-]+)` \\|$").matcher(doc);
                m.find(); renamed++) {
            ThemeFile t = ThemeFile.parse("day { " + m.group(1) + ": #102030; }", stone());
            assertNotNull(m.group(), t);
            assertEquals(m.group(), Integer.valueOf(0xFF102030), t.colours.get(Palette.DAY, m.group(2)));
        }
        assertEquals(14, renamed);
    }

    @Test public void theFontsAndTheSpacingAreThereWithTheirValues() throws Exception {
        ThemeFile none = new ThemeFile();
        String[] rows = {"font-regular", none.regular, "font-medium", none.medium, "font-bold", none.bold,
            "content-edge", String.valueOf(Math.round(none.contentEdge))};
        for (int i = 0; i < rows.length; i += 2) {
            assertTrue(rows[i], doc().contains("\n| `" + rows[i] + "` | `" + rows[i + 1] + "` | "));
        }
    }

    @Test public void everyExampleReadsAloneAndAfterAnOldFile() throws Exception {
        String old = PaletteTest.read("test/old-theme.css");
        int examples = 0;
        for (Matcher m = Pattern.compile("(?ms)^```css theme\\n(.*?)^```$").matcher(doc()); m.find(); examples++) {
            for (String before : new String[] {"", old}) {
                assertNotNull("does not read: " + m.group(1), ThemeFile.parse(before + m.group(1), stone()));
            }
        }
        assertEquals(3, examples);
    }

    /**
     * The window's first colours, before a palette is read, are those of the first one by day, so the start does not
     * flash.
     */
    @Test public void theStartWindowIsTheGroundOfTheFirstPalette() throws Exception {
        Palette first = PaletteTest.shipped().values().iterator().next();
        Document styles = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File("res/values/styles.xml"));
        NodeList colours = styles.getElementsByTagName("color"), items = styles.getElementsByTagName("item");
        assertEquals(1, colours.getLength());
        assertEquals("bg", ((Element) colours.item(0)).getAttribute("name"));
        assertEquals(first.look(false, false).applyAsInt("ground"),
                (int) Long.parseLong(colours.item(0).getTextContent().substring(1), 16));
        List<String> accents = new ArrayList<>();
        for (int i = 0; i < items.getLength(); i++) {
            Element item = (Element) items.item(i);
            if (item.getAttribute("name").equals("android:colorAccent")) accents.add(item.getTextContent());
        }
        assertEquals(Arrays.asList(String.format("#%08X", first.look(false, false).applyAsInt("accent"))), accents);
    }
}
