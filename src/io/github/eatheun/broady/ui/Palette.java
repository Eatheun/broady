package io.github.eatheun.broady.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * The colours of the kit's parts, by day and by night, from a file such as {@code res/raw/stone.css}. Its blocks are those
 * of a theme file but for {@code both}, and the names in them are those {@code Style} of the kit asks for.
 */
public final class Palette {
    private final Map<String, Integer> day = new HashMap<>(), night = new HashMap<>();

    private Palette() { }

    /**
     * The palette this text describes, for normal or for high contrast; null when it is damaged. A colour it lacks is
     * told apart only when a style asks for it.
     */
    static Palette parse(String text, boolean contrast) {
        Palette p = new Palette();
        // The contrast blocks come last in the file, so their colours go over the others.
        boolean reads = RuleFile.read(text, new RuleFile.Rules() {
            @Override public boolean block(String name) {
                return colours(name) != null;
            }

            @Override public boolean set(String block, String rule, String value) {
                Integer c = RuleFile.colour(value);
                if (c != null && (contrast || !block.endsWith("-contrast"))) colours(block).put(rule, c);
                return c != null;
            }

            private Map<String, Integer> colours(String block) {
                switch (block) {
                    case ThemeFile.DAY: case ThemeFile.DAY_CONTRAST: return p.day;
                    case ThemeFile.NIGHT: case ThemeFile.NIGHT_CONTRAST: return p.night;
                    default: return null;
                }
            }
        });
        return reads ? p : null;
    }

    /** The colour of each name. Asked for a name it lacks, it throws: the palettes ship in the app, and a test reads them. */
    ToIntFunction<String> colours(boolean atNight) {
        return (atNight ? night : day)::get;
    }
}
