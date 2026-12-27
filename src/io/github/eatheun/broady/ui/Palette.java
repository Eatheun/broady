package io.github.eatheun.broady.ui;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Colours by name, for the four looks a screen can have: by day and by night, and what high contrast changes of each.
 * The palettes in {@code res/raw/palettes.css} have all of the names; a user's theme file is one that sets some, and
 * goes {@link #over} them. Pure rules with no Android, so they can be tested.
 */
public final class Palette {
    /** The looks, as the blocks of a file name them. */
    static final String DAY = "day", NIGHT = "night", CONTRAST = "-contrast";
    private static final List<String> LOOKS = Arrays.asList(DAY, NIGHT, DAY + CONTRAST, NIGHT + CONTRAST);

    /** The colours a palette has beside those of the kit: the map, and what goes before the number of a game's piece. */
    static final String MAP = "map", MAP_INK = "map-ink", PIECE = "piece-";

    private final Map<String, Map<String, Integer>> looks = new HashMap<>();

    Palette() {
        for (String look : LOOKS) looks.put(look, new HashMap<>());
    }

    /**
     * The palettes this text describes, by name in its order, or null when it is damaged. A block is named after its
     * palette and its look, "stone day"; one with only a look holds what is the same in all of them.
     */
    static Map<String, Palette> all(String text) {
        Map<String, Palette> all = new LinkedHashMap<>();
        Palette shared = new Palette();
        boolean reads = RuleFile.read(text, new RuleFile.Rules() {
            @Override public boolean block(String name) {
                return LOOKS.contains(look(name));
            }

            @Override public boolean set(String block, String rule, String value) {
                Integer colour = RuleFile.colour(value);
                if (colour == null) return false;
                String look = look(block);
                Palette p = look.equals(block) ? shared
                        : all.computeIfAbsent(block.substring(0, block.lastIndexOf(' ')), k -> new Palette());
                p.set(look, rule, colour);
                return true;
            }

            private String look(String block) {
                return block.substring(block.lastIndexOf(' ') + 1);
            }
        });
        if (!reads) return null;
        all.replaceAll((name, p) -> p.over(shared));
        return all;
    }

    static boolean isLook(String block) {
        return LOOKS.contains(block);
    }

    void set(String look, String name, int colour) {
        looks.get(look).put(name, colour);
    }

    /** The colour a look sets for a name itself, or null. */
    Integer get(String look, String name) {
        return looks.get(look).get(name);
    }

    /** Whether any look sets this name. */
    boolean has(String name) {
        for (Map<String, Integer> colours : looks.values()) if (colours.containsKey(name)) return true;
        return false;
    }

    /** These colours, look by look, on top of those of {@code under}. */
    Palette over(Palette under) {
        Palette p = new Palette();
        for (String look : LOOKS) {
            p.looks.get(look).putAll(under.looks.get(look));
            p.looks.get(look).putAll(looks.get(look));
        }
        return p;
    }

    /** The colour of each name for a screen that looks so. Asked for a name it lacks, it throws. */
    public ToIntFunction<String> look(boolean night, boolean contrast) {
        String look = night ? NIGHT : DAY;
        Map<String, Integer> colours = new HashMap<>(looks.get(look));
        if (contrast) colours.putAll(looks.get(look + CONTRAST));
        return colours::get;
    }
}
