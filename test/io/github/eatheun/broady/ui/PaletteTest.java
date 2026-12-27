package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

import org.junit.Test;

import io.github.eatheun.kit.Colours;

/** The palettes in the app have every colour that is asked for. That they can be read ci/check_colours.py checks. */
public class PaletteTest {
    static String read(String file) throws Exception {
        return new String(Files.readAllBytes(Paths.get(file)), StandardCharsets.UTF_8);
    }

    static Map<String, Palette> shipped() throws Exception {
        return Palette.all(read("res/raw/palettes.css"));
    }

    @Test public void thePalettesAreInTheirOrderAndStoneIsTheFirst() throws Exception {
        assertEquals(Arrays.asList("stone", "clay", "honey", "fern", "lake", "dusk", "wattle"),
                new ArrayList<>(shipped().keySet()));
    }

    @Test public void everyPaletteHasEveryColourTheKitAndTheScreensAskFor() throws Exception {
        List<String> asked = new ArrayList<>(Arrays.asList(Palette.MAP, Palette.MAP_INK));
        for (int i = 1; i <= 5; i++) asked.add(Palette.PIECE + i);
        for (Field name : Colours.class.getFields()) asked.add((String) name.get(null));
        assertTrue("the line is asked for in high contrast only", asked.remove(Colours.LINE));
        for (Palette p : shipped().values()) {
            for (boolean night : new boolean[] {false, true}) {
                for (boolean contrast : new boolean[] {false, true}) {
                    for (String name : asked) p.look(night, contrast).applyAsInt(name);
                }
                p.look(night, true).applyAsInt(Colours.LINE);
            }
        }
    }

    @Test public void theContrastBlocksChangeOnlyWhatTheyName() {
        Palette p = Palette.all("a day { ink: #111111; card: #222222; } a day-contrast { ink: #000000; }").get("a");
        assertEquals(0xFF111111, p.look(false, false).applyAsInt("ink"));
        assertEquals(0xFF000000, p.look(false, true).applyAsInt("ink"));
        assertEquals(0xFF222222, p.look(false, true).applyAsInt("card"));
    }

    /** Wherever it stands in the file, and only where a palette has no colour of its own. */
    @Test public void aBlockWithoutAPaletteIsInAllOfThem() {
        Map<String, Palette> all = Palette.all("a day { ink: #111111; } b day { card: #222222; }"
                + " day { ink: #333333; card: #444444; }");
        ToIntFunction<String> a = all.get("a").look(false, false), b = all.get("b").look(false, false);
        assertEquals(0xFF111111, a.applyAsInt("ink"));
        assertEquals(0xFF444444, a.applyAsInt("card"));
        assertEquals(0xFF333333, b.applyAsInt("ink"));
        assertEquals(0xFF222222, b.applyAsInt("card"));
    }

    /** What lies on top wins look by look: high contrast of the one below still goes over the day of the one on top. */
    @Test public void aPaletteGoesOverAnotherLookByLook() {
        Palette under = Palette.all("a day { ink: #111111; card: #222222; } a day-contrast { ink: #000000; }").get("a");
        Palette both = Palette.all("a day { ink: #555555; }").get("a").over(under);
        assertEquals(0xFF555555, both.look(false, false).applyAsInt("ink"));
        assertEquals(0xFF000000, both.look(false, true).applyAsInt("ink"));
        assertEquals(0xFF222222, both.look(false, false).applyAsInt("card"));
    }

    @Test public void aDamagedFileHasNoPalettes() {
        for (String text : new String[] {null, "", "a day { ink: red; }", "a dusk { ink: #000000; }",
            "a day { ink: #000000;"}) {
            assertNull(text, Palette.all(text));
        }
    }

    @Test public void readsColoursAsAndroidIntegers() {
        assertEquals(Integer.valueOf(0xFF16161A), RuleFile.colour("#16161A"));
        assertEquals(Integer.valueOf(0xFF16161A), RuleFile.colour("#16161a"));
        assertEquals(Integer.valueOf(0xFF112233), RuleFile.colour("#123"));
        assertEquals(Integer.valueOf(0x8A16161A), RuleFile.colour("#16161A8A"));
        for (String wrong : new String[] {"#16161", "16161A", "#16161G", "", null}) assertNull(wrong, RuleFile.colour(wrong));
    }
}
