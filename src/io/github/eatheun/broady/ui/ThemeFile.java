package io.github.eatheun.broady.ui;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Reads the {@code theme.css} of a user: colours that go over those of the palette picked, the fonts, and where All
 * Apps and Settings start. It sets what it likes; {@link #ThemeFile()} is the theme that sets nothing.
 *
 * <p><b>This is not CSS.</b> It is a small set of rules in a CSS-like shape ({@link RuleFile}), and only these are
 * read: a block named {@code day}, {@code night}, {@code both}, {@code day-contrast} or {@code night-contrast}, and
 * inside it lines of {@code name: value;}. A file with anything else in it, or with a name this app does not know, is
 * rejected whole: {@link #parse} returns null and the caller keeps the built-in look. Nothing here throws.
 *
 * <p>The names of the colours are those of the palettes. Until 0.3 a theme had names of its own, and every file set all
 * of them: such a file still reads, each old name as the one that has its job now ({@link #NOW}), so all that is drawn
 * takes its colours. A name whose job is gone ({@link #GONE}) changes nothing, and {@link #gone} says so for the log.
 */
public final class ThemeFile {
    private static final String BOTH = "both";
    /**
     * The names colours had before, and what they are called now. The tint of what is chosen is the old play button's:
     * a text could always be read on it, while the old mark in the shell had a colour of its own for its icon.
     */
    private static final Map<String, String> NOW = new HashMap<>();
    static {
        String[] names = {"text", "ink", "text-2", "ink-2", "fill-top", "accent-1", "fill-bottom", "accent-2",
            "stroke", "line", "card-top", "card", "card-bottom", "card-2", "inner-top", "well", "inner-bottom", "well-2",
            "field-top", "raised", "field-bottom", "raised-2", "chip", "press", "button-top", "soft", "window", "ground"};
        for (int i = 0; i < names.length; i += 2) NOW.put(names[i], names[i + 1]);
    }
    /** The old names that have no place any more. */
    private static final Set<String> GONE = new HashSet<>(Arrays.asList("text-3", "accent-light", "track", "ripple",
            "over-top", "over-bottom", "button-bottom", "side-top", "side-bottom", "select-top", "select-bottom", "select-fg",
            "corner-card", "corner-inner", "sidebar-width"));
    /** The most {@code content-edge} may be. Further in, the rows of Settings are too narrow for their titles. */
    private static final float MOST_EDGE = 160;

    /** The colours the file sets. */
    public final Palette colours = new Palette();
    /** The font families. */
    public String regular = "sans-serif", medium = "sans-serif-medium", bold = "sans-serif";
    /** Where All Apps and Settings start beside a start shell, in units, when that is further in than Home's cards. */
    public float contentEdge;
    /** Whether the file sets a {@link #contentEdge} no screen has room for, which is then left as it was. */
    public boolean edgeOutOfRange;
    /** The names in the file that have no place any more. */
    public final Set<String> gone = new TreeSet<>();

    ThemeFile() { }

    /**
     * The theme this text describes, or null when it is damaged or has a name unknown to {@code palette}, one of the
     * app's own. What is written on the accent was always white before {@code on-accent} came, so a day or a night
     * with an accent of its own and no on-accent has the palette's of the day, which is as good as white. The shadows of the
     * day, which also lie over the screen behind a dialog, came with the palettes and have their tint: a file with a text
     * and a ground of its own and no shadow gets the darker of the two.
     */
    static ThemeFile parse(String text, Palette palette) {
        ThemeFile t = new ThemeFile();
        if (!RuleFile.read(text, t.new Reader(palette))) return null;
        for (String look : new String[] {Palette.DAY, Palette.NIGHT}) {
            boolean own = t.colours.get(look, "accent-1") != null || t.colours.get(look, "accent-2") != null;
            if (own && t.colours.get(look, "on-accent") == null) {
                t.colours.set(look, "on-accent", palette.get(Palette.DAY, "on-accent"));
            }
        }
        Integer ink = t.colours.get(Palette.DAY, "ink"), ground = t.colours.get(Palette.DAY, "ground");
        if (ink != null && ground != null && t.colours.get(Palette.DAY, "shadow") == null) {
            t.colours.set(Palette.DAY, "shadow", light(ink) < light(ground) ? ink : ground);
        }
        return t;
    }

    private static int light(int colour) {
        return (colour >> 16 & 255) + (colour >> 8 & 255) + (colour & 255);
    }

    /** Puts the rules of a file away. */
    private final class Reader implements RuleFile.Rules {
        private final Palette known;

        Reader(Palette known) {
            this.known = known;
        }

        @Override public boolean block(String name) {
            return BOTH.equals(name) || Palette.isLook(name);
        }

        /** False when the rule is unknown, does not read, or is one for {@code both} in another block. */
        @Override public boolean set(String block, String rule, String value) {
            if (GONE.contains(rule)) {
                gone.add(rule);
                return true;
            }
            boolean both = BOTH.equals(block);
            String name = NOW.getOrDefault(rule, rule);
            if (!known.has(name)) return both && other(rule, value);
            Integer colour = RuleFile.colour(value);
            if (colour == null) return false;
            if (!both) colours.set(block, name, colour);
            else for (String look : new String[] {Palette.DAY, Palette.NIGHT}) colours.set(look, name, colour);
            return true;
        }

        /** A rule that is no colour: a font or the edge. */
        private boolean other(String rule, String value) {
            if (rule.equals("content-edge")) return edge(value);
            String family = font(value);
            if (rule.equals("font-regular")) regular = family;
            else if (rule.equals("font-medium")) medium = family;
            else if (rule.equals("font-bold")) bold = family;
            else return false;
            return family != null;
        }
    }

    /** Take where All Apps and Settings start; false when it is no number. */
    private boolean edge(String value) {
        float edge;
        try {
            edge = Float.parseFloat(value);
        } catch (NumberFormatException e) {
            return false;
        }
        edgeOutOfRange = !(edge >= 0 && edge <= MOST_EDGE);
        if (!edgeOutOfRange) contentEdge = edge;
        return true;
    }

    /** A font family, written with or without quotes, or null for none. */
    private static String font(String value) {
        boolean quoted = value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"");
        String family = quoted ? value.substring(1, value.length() - 1) : value;
        return family.isEmpty() ? null : family;
    }
}
