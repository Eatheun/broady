package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * The theme file of a user. Three things matter: what it sets goes over the palette and nothing else changes, a file
 * from before the palettes still colours all of the app, and one with a mistake is left unread rather than half
 * applied.
 */
public class ThemeFileTest {
    private static ThemeFile parse(String text) throws Exception {
        return ThemeFile.parse(text, stone());
    }

    private static Palette stone() throws Exception {
        return PaletteTest.shipped().get("stone");
    }

    /** The last theme.css Broady had before the palettes, which a user's file is a changed copy of. */
    private static String old() throws Exception {
        return PaletteTest.read("test/old-theme.css");
    }

    private static ToIntFunction<String> look(ThemeFile t, boolean night, boolean contrast) throws Exception {
        return t.colours.over(stone()).look(night, contrast);
    }

    @Test public void whatAFileSetsGoesOverThePaletteAndTheRestStays() throws Exception {
        ThemeFile t = parse("day { accent: #1E7D4F; }");
        assertEquals(0xFF1E7D4F, look(t, false, false).applyAsInt("accent"));
        assertEquals(stone().look(true, false).applyAsInt("accent"), look(t, true, false).applyAsInt("accent"));
        assertEquals(stone().look(false, false).applyAsInt("card"), look(t, false, false).applyAsInt("card"));
    }

    @Test public void bothIsByDayAndByNightAndLaterRulesWin() throws Exception {
        ThemeFile t = parse("/* mine */ both { ink: #102030; }\nnight { ink : #FFF ; }");
        assertEquals(0xFF102030, look(t, false, false).applyAsInt("ink"));
        assertEquals(0xFFFFFFFF, look(t, true, false).applyAsInt("ink"));
    }

    @Test public void theFileThatSetsNothingLeavesThePalette() throws Exception {
        ThemeFile none = new ThemeFile();
        assertEquals(stone().look(false, false).applyAsInt("card"), look(none, false, false).applyAsInt("card"));
        assertEquals("All Apps and Settings start where Home's cards do", 0, none.contentEdge, 0);
        assertEquals("sans-serif-medium", none.medium);
    }

    /**
     * Every name an old file sets is read as what has its job now, so no part of the app is left in the palette's
     * colours.
     */
    @Test public void anOldFileColoursAllThatIsWrittenOrLiesUnderText() throws Exception {
        ThemeFile t = parse(old().replaceAll("#[0-9A-F]{6}", "#102030"));
        assertNotNull(t);
        for (boolean night : new boolean[] {false, true}) {
            for (String name : new String[] {"ground", "card", "card-2", "raised", "raised-2", "press", "well", "well-2",
                "ink", "ink-2", "off", "accent", "accent-1", "accent-2", "on-accent", "soft", "map", "piece-1", "piece-5"}) {
                assertEquals(name, 0xFF102030, look(t, night, false).applyAsInt(name));
            }
        }
        assertEquals("the line around every part", 0xFF102030, look(t, false, true).applyAsInt("line"));
    }

    @Test public void anOldFileKeepsItsOwnColoursByDayAndByNight() throws Exception {
        ThemeFile t = parse(old());
        String[] now = {"ink", "#14161A", "ink-2", "#4A5160", "card", "#FFFFFF", "ground", "#EEF0F3", "accent", "#1A6DEB",
            "accent-1", "#1A6DEB", "on-accent", "#FFFFFF", "well", "#F1F3F6", "raised", "#E8EBF0", "press", "#E8EBF0",
            "soft", "#E4EEFD", "map-ink", "#4A5160D9"};
        for (int i = 0; i < now.length; i += 2) {
            assertEquals(now[i], RuleFile.colour(now[i + 1]).intValue(), look(t, false, false).applyAsInt(now[i]));
        }
        assertEquals(0xFF7C82FF, look(t, true, false).applyAsInt("accent"));
        assertEquals("its own high contrast", 0xFF0A3480, look(t, false, true).applyAsInt("accent"));
    }

    @Test public void theNamesWithoutAPlaceAreNamedForTheLog() throws Exception {
        assertEquals(new TreeSet<>(Arrays.asList("accent-light", "button-bottom", "corner-card", "corner-inner",
                "over-bottom", "over-top", "ripple", "select-bottom", "select-fg", "select-top", "side-bottom", "side-top",
                "sidebar-width", "text-3", "track")), parse(old()).gone);
        assertTrue(parse("day { ink: #000000; }").gone.isEmpty());
    }

    /** Every name of the old theme.css has a place or is known to have none: none of them makes a file unreadable. */
    @Test public void everyOldNameStillReadsAlone() throws Exception {
        Matcher m = Pattern.compile("(?m)^  ([a-z0-9-]+): ([^;]+);")
                .matcher(old().replace("both {", "").split("day-contrast")[0]);
        int names = 0;
        for (; m.find(); names++) assertNotNull(m.group(1), parse("both { " + m.group() + " }"));
        assertTrue("found only " + names, names > 80);
    }

    /**
     * What is written on the accent was always white until on-accent came. A file from before it, with an accent of
     * its own, keeps it so by night too, where the palettes have a dark one. A contrast block came later and never had
     * white.
     */
    @Test public void aFileWithAnAccentOfItsOwnAndNoOnAccentKeepsWhiteOnIt() throws Exception {
        int white = stone().look(false, false).applyAsInt("on-accent");
        int dark = stone().look(true, false).applyAsInt("on-accent");
        for (String fill : new String[] {"fill-top", "fill-bottom", "accent-1"}) {
            ThemeFile t = parse("night { " + fill + ": #8B0000; } night-contrast { " + fill + ": #FFC0C0; }");
            assertEquals(fill, white, look(t, true, false).applyAsInt("on-accent"));
            assertEquals(fill, 0xFF000000, look(t, true, true).applyAsInt("on-accent"));
        }
        assertEquals(0xFFFFEEDD,
                look(parse("night { fill-top: #8B0000; on-accent: #FFEEDD; }"), true, false).applyAsInt("on-accent"));
        assertEquals(dark, look(parse("night { ink: #FFFFFF; }"), true, false).applyAsInt("on-accent"));
        for (Map.Entry<String, Palette> p : PaletteTest.shipped().entrySet()) {
            int c = p.getValue().look(false, false).applyAsInt("on-accent");
            assertTrue(p.getKey() + " has no white on its accent by day", (c >> 16 & c >> 8 & c & 0xFF) >= 0xFC);
        }
    }

    /** What dims the screen behind a dialog by day has a tint: a file with colours of its own does not get the palette's. */
    @Test public void aFileWithATextAndAGroundOfItsOwnCastsItsOwnShadow() throws Exception {
        int stone = stone().look(false, false).applyAsInt("shadow");
        assertEquals("the text", 0xFF14161A,
                look(parse("day { text: #14161A; window: #D8E6D0; }"), false, false).applyAsInt("shadow"));
        assertEquals("a dark ground", 0xFF101820,
                look(parse("day { ink: #FFFFFF; ground: #101820; }"), false, false).applyAsInt("shadow"));
        assertEquals("its own", 0xFF203040,
                look(parse("day { ink: #14161A; ground: #D8E6D0; shadow: #203040; }"), false, false).applyAsInt("shadow"));
        assertEquals("one colour alone", stone, look(parse("day { ink: #14161A; }"), false, false).applyAsInt("shadow"));
        assertEquals("the night has none", stone().look(true, false).applyAsInt("shadow"),
                look(parse("night { ink: #F2F3F6; ground: #0D0F13; }"), true, false).applyAsInt("shadow"));
    }

    /**
     * High contrast goes over whatever a user's file sets for the day or the night, with every text and everything a
     * text stands on, so it can be read over any theme. ci/check_colours.py checks that every palette's block has them
     * all.
     */
    @Test public void highContrastIsThePalettesOwnOverAnyFile() throws Exception {
        for (String text : new String[] {old().replaceAll("(?s)/\\* What high contrast.*", ""),
            "both { ink: #F2C200; card: #F2C200; well-2: #F2C200; }"}) {
            for (boolean night : new boolean[] {false, true}) {
                for (String name : new String[] {"ground", "card", "well-2", "ink", "ink-2", "accent", "accent-1",
                    "on-accent", "soft"}) {
                    assertEquals(name, stone().look(night, true).applyAsInt(name),
                            look(parse(text), night, true).applyAsInt(name));
                }
            }
        }
        assertEquals("but for what its contrast block sets", 0xFF111111,
                look(parse("day-contrast { text: #111; }"), false, true).applyAsInt("ink"));
    }

    @Test public void readsTheFontsWithOrWithoutQuotes() throws Exception {
        ThemeFile t = parse("both { font-regular: serif; font-medium: \"My Font\"; }");
        assertEquals("serif", t.regular);
        assertEquals("My Font", t.medium);
        assertEquals("left as it is", "sans-serif", t.bold);
    }

    /**
     * An edge no screen has room for would leave Settings empty. The rest of the file is fine, so only that is left
     * out.
     */
    @Test public void anEdgeOutOfItsRangeIsNotUsed() throws Exception {
        for (String wrong : new String[] {"99999", "161", "-1", "NaN"}) {
            ThemeFile t = parse("both { content-edge: " + wrong + "; ink: #FFFFFF; }");
            assertTrue(wrong, t.edgeOutOfRange);
            assertEquals(wrong, 0, t.contentEdge, 0);
            assertEquals(0xFFFFFFFF, look(t, false, false).applyAsInt("ink"));
        }
        for (String good : new String[] {"0", "160", "24.5"}) {
            ThemeFile t = parse("both { content-edge: " + good + "; }");
            assertFalse(good, t.edgeOutOfRange);
            assertEquals(good, Float.parseFloat(good), t.contentEdge, 0);
        }
    }

    @Test public void aFileWithAMistakeIsNotRead() throws Exception {
        String fine = "both { ink: #102030; }\n";
        assertNotNull(parse(fine));
        for (String mistake : new String[] {"unknown { ink: #102030; }", "stone day { ink: #102030; }",
            "day { nope: #102030; }",
            "both { nope: 20; }", "day { ink: ; }", "day { ink: #10203; }", "day { ink #102030; }",
            "both { content-edge: wide; }",
            "both { font-regular: ; }", "day { content-edge: 20; }", "night { font-bold: sans-serif; }", "both {", "both }",
            "day { ink: #102030", "} ", "day", "/* never closed"}) {
            assertNull("must be rejected: " + mistake, parse(fine + mistake + "\n"));
            assertNull("must be rejected before the rest: " + mistake, parse(mistake + "\n" + fine));
        }
        for (String empty : new String[] {null, "", "   ", "/* only a comment */"}) assertNull(empty, parse(empty));
        assertEquals(Collections.emptySet(), parse(fine).gone);
    }
}
