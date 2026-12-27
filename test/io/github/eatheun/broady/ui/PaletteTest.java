package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/** The colours of the kit's parts: all of those the kit asks for are there, and what is written on them can be read. */
public class PaletteTest {
    private static String read(String file) throws Exception {
        return new String(Files.readAllBytes(Paths.get(file)), StandardCharsets.UTF_8);
    }

    /** The colours by day or by night, in normal or in high contrast, of the palette in the app. */
    private static ToIntFunction<String> colours(boolean night, boolean contrast) throws Exception {
        Palette p = Palette.parse(read("res/raw/stone.css"), contrast);
        assertNotNull("stone.css does not read", p);
        return p.colours(night);
    }

    @Test public void thePaletteHasEveryColourTheKitAsksFor() throws Exception {
        Matcher m = Pattern.compile("applyAsInt\\(\"([a-z0-9-]+)\"\\)").matcher(read("kit/src/io/github/eatheun/kit/Style.java"));
        Set<String> asked = new TreeSet<>();
        while (m.find()) asked.add(m.group(1));
        assertTrue("found only " + asked, asked.size() > 15);
        assertTrue("the line is asked for in high contrast only", asked.remove("line"));
        for (boolean night : new boolean[] {false, true}) {
            for (boolean contrast : new boolean[] {false, true}) {
                for (String name : asked) colours(night, contrast).applyAsInt(name);
            }
            colours(night, true).applyAsInt("line");
        }
    }

    /** Text at 4.5 to 1 or more on everything it stands on, and at 7 to 1 in high contrast; icons and lines at 3 to 1. */
    @Test public void whatIsWrittenCanBeRead() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            for (boolean contrast : new boolean[] {false, true}) {
                ToIntFunction<String> c = colours(night, contrast);
                String where = (night ? "night" : "day") + (contrast ? " in high contrast: " : ": ");
                float text = contrast ? 7 : 4.5f;
                for (String on : new String[] {"ground", "card", "card-2", "raised", "raised-2", "press", "soft", "well-2"}) {
                    least(where, c, "ink", on, text);
                }
                for (String on : new String[] {"ground", "card", "card-2", "well", "well-2"}) least(where, c, "ink-2", on, text);
                for (String on : new String[] {"accent-1", "accent-2"}) least(where, c, "on-accent", on, text);
                for (String on : new String[] {"card", "soft", "well-2"}) least(where, c, "accent", on, 3);
                least(where, c, "off", "card", 3);
            }
        }
    }

    private static void least(String where, ToIntFunction<String> c, String ink, String on, float ratio) {
        double a = light(c.applyAsInt(ink)), b = light(c.applyAsInt(on));
        double is = (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
        assertTrue(String.format("%s%s on %s is %.2f to 1", where, ink, on, is), is >= ratio);
    }

    /** How light a colour is, as the web's rules for contrast say. */
    private static double light(int colour) {
        double sum = 0;
        double[] share = {.0722, .7152, .2126};
        for (int i = 0; i < 3; i++) {
            double v = (colour >> 8 * i & 255) / 255.;
            sum += share[i] * (v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4));
        }
        return sum;
    }

    @Test public void theContrastBlocksChangeOnlyWhatTheyName() {
        String text = "day { ink: #111111; card: #222222; } day-contrast { ink: #000000; }";
        assertEquals(0xFF111111, Palette.parse(text, false).colours(false).applyAsInt("ink"));
        assertEquals(0xFF000000, Palette.parse(text, true).colours(false).applyAsInt("ink"));
        assertEquals(0xFF222222, Palette.parse(text, true).colours(false).applyAsInt("card"));
    }

    @Test public void aDamagedPaletteIsNone() {
        for (String text : new String[] {null, "", "day { ink: red; }", "dusk { ink: #000000; }", "day { ink: #000000;"}) {
            assertNull(text, Palette.parse(text, false));
        }
    }
}
