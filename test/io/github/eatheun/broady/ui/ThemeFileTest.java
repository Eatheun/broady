package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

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
     * on-accent came with the flat look; until then what is written on the accent fill was always white. A theme.css
     * without it reads too: it keeps white on a fill of its own, and takes the built-in on-accent on the built-in fill.
     * A file that sets on-accent keeps its own. The contrast blocks came with on-accent, so no older file has white to
     * keep there: a contrast block without it takes the built-in contrast value, whatever fill the block sets.
     */
    @Test public void aUserThemeWrittenBeforeOnAccentKeepsWhiteOnItsOwnFill() {
        ThemeFile builtIn = ThemeFile.parse(complete() + "day { on-accent: #FFFFFF; }\nnight { on-accent: #0D0F13; }\n"
                + "night-contrast { fill-top: #C3C6FF; fill-bottom: #C3C6FF; on-accent: #000000; }\n");
        String older = drop(drop(complete(), "  on-accent: #102030;\n"), "  on-accent: #102030;\n");
        ThemeFile same = ThemeFile.parse(older, builtIn);
        assertNotNull(same);
        assertEquals(Integer.valueOf(0xFFFFFFFF), same.day.get("on-accent"));
        assertEquals(Integer.valueOf(0xFF0D0F13), same.night.get("on-accent"));
        assertEquals(Integer.valueOf(0xFF000000), same.nightContrast.get("on-accent"));
        for (String fill : new String[] {"fill-top", "fill-bottom"}) {
            String own = older + "both { " + fill + ": #8B0000; }\n";
            ThemeFile t = ThemeFile.parse(own, builtIn);
            assertEquals(fill, Integer.valueOf(0xFFFFFFFF), t.day.get("on-accent"));
            assertEquals(fill, Integer.valueOf(0xFFFFFFFF), t.night.get("on-accent"));
            assertEquals("the built-in contrast fill", Integer.valueOf(0xFF000000), t.nightContrast.get("on-accent"));
            for (String file : new String[] {older, own, complete()}) {
                t = ThemeFile.parse(file + "night-contrast { " + fill + ": #7CF0B5; }\n", builtIn);
                assertEquals(fill, Integer.valueOf(0xFF7CF0B5), t.nightContrast.get(fill));
                assertEquals(fill, Integer.valueOf(0xFF000000), t.nightContrast.get("on-accent"));
            }
            t = ThemeFile.parse(own + "night { on-accent: #FFEEDD; }\n", builtIn);
            assertEquals(fill, Integer.valueOf(0xFFFFEEDD), t.night.get("on-accent"));
        }
        assertNull(ThemeFile.parse(older));
    }

    /** The pieces came with the arcade, so a theme.css written before it reads too and takes the built-in ones. */
    @Test public void aUserThemeWrittenBeforeTheArcadeTakesTheBuiltInPieces() {
        ThemeFile builtIn = ThemeFile.parse(complete() + "day { piece-3: #2FA373; }\nnight { piece-3: #7FE8B0; }\n");
        String older = complete();
        for (int i = 1; i <= 5; i++) {
            older = drop(drop(older, "  piece-" + i + ": #102030;\n"), "  piece-" + i + ": #102030;\n");
        }
        ThemeFile t = ThemeFile.parse(older, builtIn);
        assertNotNull(t);
        assertEquals(Integer.valueOf(0xFF2FA373), t.day.get("piece-3"));
        assertEquals(Integer.valueOf(0xFF7FE8B0), t.night.get("piece-3"));
        assertNull(ThemeFile.parse(older));
    }

    /** The games draw their pieces on a card, and every one must stand out from it. */
    @Test public void theShippedPiecesStandOutFromACard() throws IOException {
        ThemeFile t = ThemeFile.parse(new String(Files.readAllBytes(Paths.get("res/raw/theme.css")), StandardCharsets.UTF_8));
        for (int i = 1; i <= 5; i++) {
            assertTrue("day " + i, contrast(t.day.get("piece-" + i), t.day.get("card-top")) >= 3);
            assertTrue("night " + i, contrast(t.night.get("piece-" + i), t.night.get("card-top")) >= 3);
            assertTrue("high contrast " + i, contrast(t.night.get("piece-" + i), t.nightContrast.get("card-top")) >= 3);
        }
    }

    /**
     * The contrast blocks hold only what high contrast changes. A user's file may set some of it, any of the colours, or
     * leave the blocks out, as every file written before them does, and takes the rest from the built-in look.
     */
    @Test public void theContrastBlocksGoOnTopOfTheBuiltInOnes() {
        ThemeFile builtIn = ThemeFile.parse(complete() + "day-contrast { text: #000; window: #FFF; }\n"
                + "night-contrast { text: #FFF; }\n");
        assertEquals(2, builtIn.dayContrast.size());
        assertEquals(Integer.valueOf(0xFFFFFFFF), builtIn.nightContrast.get("text"));
        assertEquals("the look itself does not change", Integer.valueOf(0xFF102030), builtIn.day.get("text"));

        ThemeFile t = ThemeFile.parse(complete() + "day-contrast { text: #111; chip: #222; }\n", builtIn);
        assertEquals(Integer.valueOf(0xFF111111), t.dayContrast.get("text"));
        assertEquals(Integer.valueOf(0xFF222222), t.dayContrast.get("chip"));
        assertEquals(Integer.valueOf(0xFFFFFFFF), t.dayContrast.get("window"));
        assertEquals(builtIn.nightContrast, t.nightContrast);
        assertNull(ThemeFile.parse(complete() + "day-contrast { corner-card: 4; }\n"));
        assertNull(ThemeFile.parse(complete() + "day-contrast { nope: #111; }\n"));
    }

    /**
     * High contrast goes on top of whatever a user's theme sets, so what it writes must be readable over any colours.
     * Each theme here has one colour for everything, so any surface or text high contrast left to it would show.
     */
    @Test public void highContrastCanBeReadOverAnyUserTheme() throws IOException {
        ThemeFile builtIn = ThemeFile.parse(shipped());
        for (String colour : new String[] {"#000000", "#102030", "#F2C200", "#FFFFFF"}) {
            ThemeFile t = ThemeFile.parse(complete().replace("#102030", colour), builtIn);
            for (boolean night : new boolean[] {false, true}) {
                Map<String, Integer> c = new HashMap<String, Integer>(night ? t.night : t.day);
                c.putAll(night ? t.nightContrast : t.dayContrast);
                String where = " over " + colour + (night ? " by night" : " by day");
                for (String s : new String[] {"card-top", "card-bottom", "inner-top", "inner-bottom", "field-top",
                    "field-bottom", "over-top", "over-bottom", "button-top", "button-bottom", "side-top", "side-bottom",
                    "chip", "window"}) {
                    for (String text : new String[] {"text", "text-2", "text-3", "accent"}) {
                        assertTrue(text + " on " + s + where, contrast(c.get(text), c.get(s)) >= 4.5);
                    }
                }
                for (String end : new String[] {"-top", "-bottom"}) {
                    assertTrue("on-accent" + where, contrast(c.get("on-accent"), c.get("fill" + end)) >= 4.5);
                    assertTrue("select-fg" + where, contrast(c.get("select-fg"), c.get("select" + end)) >= 4.5);
                }
            }
        }
    }

    private static String shipped() throws IOException {
        return new String(Files.readAllBytes(Paths.get("res/raw/theme.css")), StandardCharsets.UTF_8);
    }

    /**
     * The theme.css shipped in the app is the built-in look, so it must read. It is flat and solid: every surface is one
     * opaque colour, by day and by night and with high contrast, so nothing under a card is drawn through it. And what
     * is written on the accent and in the three text colours can be read, at 4.5 to 1 or more, and the icons and dots of
     * what is off can be seen on the bar and the cards, at 3 to 1.
     */
    @Test public void theShippedThemeIsFlatSolidAndReadable() throws IOException {
        ThemeFile t = ThemeFile.parse(shipped());
        assertNotNull(t);
        for (int look = 0; look < 4; look++) {
            Map<String, Integer> c = new HashMap<String, Integer>(look % 2 == 0 ? t.day : t.night);
            if (look > 1) c.putAll(look == 2 ? t.dayContrast : t.nightContrast);
            for (String s : new String[] {"fill", "card", "inner", "field", "over", "button", "side", "select"}) {
                assertEquals(s + " is flat in look " + look, c.get(s + "-top"), c.get(s + "-bottom"));
                assertEquals(s + " is solid in look " + look, 0xFF, c.get(s + "-top") >>> 24);
                if ("fill".equals(s)) continue;
                assertTrue("text on " + s + " in look " + look, contrast(c.get("text"), c.get(s + "-top")) >= 4.5);
                assertTrue("text-2 on " + s + " in look " + look, contrast(c.get("text-2"), c.get(s + "-top")) >= 4.5);
                assertTrue("text-3 on " + s + " in look " + look, contrast(c.get("text-3"), c.get(s + "-top")) >= 4.5);
            }
            for (String s : new String[] {"window", "chip"}) {
                assertTrue("text-3 on " + s + " in look " + look, contrast(c.get("text-3"), c.get(s)) >= 4.5);
            }
            for (String s : new String[] {"window", "side-top", "card-top"}) {
                assertTrue("off on " + s + " in look " + look, contrast(c.get("off"), c.get(s)) >= 3);
            }
            assertEquals(0xFF, c.get("window") >>> 24);
            assertEquals(0xFF, c.get("map") >>> 24);
            assertTrue("on-accent in look " + look, contrast(c.get("on-accent"), c.get("fill-top")) >= 4.5);
        }
        assertEquals(Integer.valueOf(0xFF1A6DEB), t.day.get("accent"));
        assertEquals("the white an older file keeps on its own fill", Integer.valueOf(0xFFFFFFFF), t.day.get("on-accent"));
        assertEquals(Float.valueOf(108f), t.numbers.get("sidebar-width"));
        assertEquals("All Apps and Settings start where Home's cards do", Float.valueOf(0f), t.numbers.get("content-edge"));
    }

    /** The WCAG contrast ratio of two opaque colours. */
    private static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    private static double luminance(int c) {
        double[] part = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = (c >> (16 - 8 * i) & 0xFF) / 255.0;
            part[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * part[0] + 0.7152 * part[1] + 0.0722 * part[2];
    }

    /**
     * A number no screen can show, such as a content edge past the far side, would leave Settings empty. The rest of
     * the file is fine, so only that number is the built-in one, and it is named for the log.
     */
    @Test public void aNumberOutOfItsRangeKeepsTheBuiltInValue() {
        ThemeFile builtIn = ThemeFile.parse(complete());
        String[][] bad = {{"content-edge", "99999"}, {"content-edge", "161"}, {"content-edge", "-1"},
                {"corner-card", "-12"}, {"corner-inner", "-0.5"}};
        for (String[] b : bad) {
            String text = complete() + "both { " + b[0] + ": " + b[1] + "; }\nday { text: #FFFFFF; }\n";
            ThemeFile t = ThemeFile.parse(text, builtIn);
            assertNotNull(b[0] + " " + b[1], t);
            assertEquals(b[0] + " " + b[1], Float.valueOf(20f), t.numbers.get(b[0]));
            assertEquals(Integer.valueOf(0xFFFFFFFF), t.day.get("text"));
            assertEquals("[" + b[0] + "]", t.outOfRange.toString());
            assertNull("the built-in file has nothing to fall back to", ThemeFile.parse(text));
        }
        String[][] good = {{"content-edge", "0"}, {"content-edge", "160"}, {"corner-card", "0"}, {"corner-card", "-1"},
                {"corner-inner", "360"}, {"sidebar-width", "5000"}};
        for (String[] g : good) {
            ThemeFile t = ThemeFile.parse(complete() + "both { " + g[0] + ": " + g[1] + "; }\n", builtIn);
            assertEquals(Float.valueOf(g[1]), t.numbers.get(g[0]));
            assertTrue(t.outOfRange.isEmpty());
        }
    }

    /** A large corner is a common way to ask for fully round ends, so it stays as round as it gets: 360 in THEMING.md. */
    @Test public void aCornerAboveItsRangeIsHeldAtTheMost() {
        ThemeFile builtIn = ThemeFile.parse(complete());
        for (String corner : new String[] {"corner-card", "corner-inner"}) {
            for (String value : new String[] {"361", "999", "1e20"}) {
                ThemeFile t = ThemeFile.parse(complete() + "both { " + corner + ": " + value + "; }\n", builtIn);
                assertEquals(corner + " " + value, Float.valueOf(360f), t.numbers.get(corner));
                assertTrue(t.outOfRange.isEmpty());
            }
        }
    }
}
