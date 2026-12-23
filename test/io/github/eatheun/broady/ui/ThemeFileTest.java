package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/**
 * The theme file reader. Two things matter here: that a well-formed file gives the colours the views use, and that
 * anything a user could get wrong comes back as null so the built-in look stays instead of a half-applied theme.
 */
public class ThemeFileTest {
    /** A file with every rule the app needs, so the other tests can change one line at a time. */
    private static String complete() {
        StringBuilder b = new StringBuilder("both {\n");
        for (String r : ThemeFile.NUMBERS) b.append("  ").append(r).append(": 20;\n");
        for (String r : ThemeFile.FONTS) b.append("  ").append(r).append(": sans-serif;\n");
        b.append("}\n");
        for (String block : new String[] {ThemeFile.DAY, ThemeFile.NIGHT}) {
            b.append(block).append(" {\n");
            for (String r : ThemeFile.COLOURS) b.append("  ").append(r).append(": #102030;\n");
            b.append("}\n");
        }
        return b.toString();
    }

    @Test public void readsEveryRule() {
        ThemeFile t = ThemeFile.parse(complete());
        assertEquals(Integer.valueOf(0xFF102030), t.day.get("text"));
        assertEquals(Integer.valueOf(0xFF102030), t.night.get("text"));
        assertEquals(Float.valueOf(20f), t.numbers.get("corner-card"));
        assertEquals("sans-serif", t.fonts.get("font-bold"));
    }

    @Test public void readsColoursAsAndroidIntegers() {
        assertEquals(Integer.valueOf(0xFF16161A), ThemeFile.colour("#16161A"));
        assertEquals(Integer.valueOf(0xFF16161A), ThemeFile.colour("#16161a"));
        assertEquals(Integer.valueOf(0xFF112233), ThemeFile.colour("#123"));
        assertEquals(Integer.valueOf(0x8A16161A), ThemeFile.colour("#16161A8A"));
        assertNull(ThemeFile.colour("#16161"));
        assertNull(ThemeFile.colour("16161A"));
        assertNull(ThemeFile.colour("#16161G"));
        assertNull(ThemeFile.colour(""));
        assertNull(ThemeFile.colour(null));
    }

    @Test public void laterRulesWinSoBothCanBeChanged() {
        String text = complete() + "day { text: #FFFFFF; }\n";
        ThemeFile t = ThemeFile.parse(text);
        assertEquals(Integer.valueOf(0xFFFFFFFF), t.day.get("text"));
        assertEquals(Integer.valueOf(0xFF102030), t.night.get("text"));
    }

    @Test public void ignoresCommentsAndLooseSpacing() {
        String text = "/* a comment */\n\n" + complete().replace("corner-card: 20;", "corner-card : -1 ;");
        ThemeFile t = ThemeFile.parse(text);
        assertEquals(Float.valueOf(-1f), t.numbers.get("corner-card"));
    }

    @Test public void rejectsAnUnterminatedComment() {
        assertNull(ThemeFile.parse("/* never closed\n" + complete()));
    }

    @Test public void readsAFontWithQuotes() {
        ThemeFile t = ThemeFile.parse(complete().replace("font-bold: sans-serif;", "font-bold: \"My Font\";"));
        assertEquals("My Font", t.fonts.get("font-bold"));
    }

    /** A file with nothing in it is not a theme. */
    @Test public void rejectsAnEmptyFile() {
        for (String text : new String[] {null, "", "   ", "/* only a comment */"}) {
            assertNull("must be rejected: " + text, ThemeFile.parse(text));
        }
    }

    /**
     * Each of these is the complete file with one mistake a user could make, so each one fails on that mistake alone.
     * theme.css and the ThemeFile class comment say a block other than day, night or both, a rule the app does not
     * know, a value that does not read, a corner, spacing or font outside both, or any stray text rejects the file.
     */
    @Test public void rejectsACompleteFileWithOneMistake() {
        String[] mistakes = {
            "unknown { text: #102030; }",
            "day { nope: #102030; }",
            "both { nope: 20; }",
            "day { text: ; }",
            "day { text: #10203; }",
            "day { text #102030; }",
            "both { corner-card: wide; }",
            "both { font-regular: ; }",
            "day { corner-card: 20; }",
            "night { font-bold: sans-serif; }",
            "both {",
            "both }",
            "day { text: #102030",
            "} ",
            "day",
        };
        assertNotNull(ThemeFile.parse(complete()));
        for (String m : mistakes) {
            assertNull("must be rejected: " + m, ThemeFile.parse(complete() + m + "\n"));
            assertNull("must be rejected before the rest: " + m, ThemeFile.parse(m + "\n" + complete()));
        }
    }

    /** A file that leaves out a rule the app needs is not a theme, so the built-in look stays. */
    @Test public void rejectsAThemeMissingARule() {
        assertNull(ThemeFile.parse(drop(complete(), "  text: #102030;\n")));
        assertNull(ThemeFile.parse(drop(complete(), "  corner-card: 20;\n")));
        assertNull(ThemeFile.parse(drop(complete(), "  font-bold: sans-serif;\n")));
    }

    /**
     * map came after the first theme files were written, so the theme.css a user copied before it has no map line.
     * That file must still read, keep its own colours and take the map colour from the built-in look; a file that
     * sets map keeps its own. Only an added rule may be left out: a user's file without text is still not a theme, and
     * the built-in file, read with nothing under it, must set map itself.
     */
    @Test public void aUserThemeWrittenBeforeMapTakesTheBuiltInMap() {
        ThemeFile builtIn = ThemeFile.parse(complete() + "day { map: #F2EFE9; }\nnight { map: #262A33; }\n");
        assertNotNull(builtIn);
        String older = drop(drop(complete(), "  map: #102030;\n"), "  map: #102030;\n");

        ThemeFile t = ThemeFile.parse(older, builtIn);
        assertNotNull(t);
        assertEquals(Integer.valueOf(0xFFF2EFE9), t.day.get("map"));
        assertEquals(Integer.valueOf(0xFF262A33), t.night.get("map"));
        assertEquals(Integer.valueOf(0xFF102030), t.day.get("text"));

        assertEquals(Integer.valueOf(0xFF102030), ThemeFile.parse(complete(), builtIn).night.get("map"));
        assertNull(ThemeFile.parse(drop(complete(), "  text: #102030;\n"), builtIn));
        assertNull(ThemeFile.parse(older));
    }

    /**
     * map-ink came with the map's tile sources, after map, so a theme.css written before it reads too and takes the
     * built-in ink; one that sets it keeps its own.
     */
    @Test public void aUserThemeWrittenBeforeMapInkTakesTheBuiltInInk() {
        ThemeFile builtIn = ThemeFile.parse(complete() + "day { map-ink: #5E5850D9; }\nnight { map-ink: #A7ACB8E6; }\n");
        String older = drop(drop(complete(), "  map-ink: #102030;\n"), "  map-ink: #102030;\n");
        ThemeFile t = ThemeFile.parse(older, builtIn);
        assertNotNull(t);
        assertEquals(Integer.valueOf(0xD95E5850), t.day.get("map-ink"));
        assertEquals(Integer.valueOf(0xE6A7ACB8), t.night.get("map-ink"));
        assertEquals(Integer.valueOf(0xFF102030), t.day.get("map"));
        assertNull(ThemeFile.parse(older));
    }

    /** The text with its first copy of {@code line} taken out, as a user deleting one line would leave it. */
    private static String drop(String text, String line) {
        int at = text.indexOf(line);
        assertTrue("the test file must contain: " + line, at >= 0);
        return text.substring(0, at) + text.substring(at + line.length());
    }

    /**
     * The theme.css shipped in the app is the built-in look, so it must read, and it must keep the screens where they
     * were drawn before the look moved into a file: the window colours of the light and dark themes, the 108-unit menu
     * bar and the content starting at 128.
     */
    @Test public void theShippedThemeIsTheBuiltInLook() throws IOException {
        String text = new String(Files.readAllBytes(Paths.get("res/raw/theme.css")), StandardCharsets.UTF_8);
        ThemeFile t = ThemeFile.parse(text);
        assertNotNull(t);
        assertEquals(Integer.valueOf(0xFFE9DCCB), t.day.get("window"));
        assertEquals(Integer.valueOf(0xFF15151F), t.night.get("window"));
        assertEquals(Integer.valueOf(0xFFF2EFE9), t.day.get("map"));
        assertEquals(Integer.valueOf(0xFF262A33), t.night.get("map"));
        assertEquals(Integer.valueOf(0xD95E5850), t.day.get("map-ink"));
        assertEquals(Integer.valueOf(0xE6A7ACB8), t.night.get("map-ink"));
        assertEquals(Integer.valueOf(0xFF16161A), t.day.get("text"));
        assertEquals(Integer.valueOf(0xFFF1F0F8), t.night.get("text"));
        assertEquals(Float.valueOf(108f), t.numbers.get("sidebar-width"));
        assertEquals(Float.valueOf(128f), t.numbers.get("content-edge"));
    }
}
