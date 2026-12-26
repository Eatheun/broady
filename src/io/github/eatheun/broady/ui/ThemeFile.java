package io.github.eatheun.broady.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads a Broady theme file: the colours, corners, spacing and fonts of the day and the night look.
 *
 * <p><b>This is not CSS.</b> It is a small set of rules in a CSS-like shape, and only these are read: a block named
 * {@code day}, {@code night}, {@code both}, {@code day-contrast} or {@code night-contrast}, and inside it lines of
 * {@code name: value;}. Comments are {@code /* ... * /}. A file with anything else in it, a rule this app does not know, or a rule it must have and cannot find, is
 * rejected whole: {@link #parse} returns null and the caller keeps the built-in look. Nothing here throws.
 *
 * <p>Colours are written the way CSS writes them, {@code #RGB}, {@code #RRGGBB} or {@code #RRGGBBAA}, and are turned
 * into the Android {@code #AARRGGBB} integers the views use. Corners and spacing are units, not pixels. Later rules
 * win, so {@code both} comes first and {@code day} or {@code night} can change one colour. The two contrast blocks hold
 * the colours that change while high contrast is on, on top of the day or the night ones.
 */
public final class ThemeFile {
    /** The blocks a theme file may use. */
    public static final String DAY = "day", NIGHT = "night", BOTH = "both", DAY_CONTRAST = "day-contrast",
            NIGHT_CONTRAST = "night-contrast";

    /** The colour rules, by the name they have in the file. Every one must be set, except one in {@link #ADDED}. */
    static final String[] COLOURS = {
        "text", "text-2", "text-3", "accent", "accent-light",
        "fill-top", "fill-bottom", "track", "off", "line", "stroke", "ripple",
        "card-top", "card-bottom", "inner-top", "inner-bottom",
        "field-top", "field-bottom", "over-top", "over-bottom",
        "button-top", "button-bottom", "side-top", "side-bottom",
        "select-top", "select-bottom", "select-fg", "chip", "window", "map", "map-ink", "on-accent",
        "piece-1", "piece-2", "piece-3", "piece-4", "piece-5",
    };
    /**
     * The colour rules added after theme files were first written. A user's file may leave one out and then takes it
     * from the built-in look, so a file written before the rule came still reads; an {@code on-accent} left out beside a
     * night fill of the file's own is white ({@link #whiteOnOwnFill}). The built-in file must set them all.
     */
    static final String[] ADDED = {"map", "map-ink", "on-accent", "piece-1", "piece-2", "piece-3", "piece-4",
        "piece-5"};
    /**
     * The corner and spacing rules, in the {@code both} block. Every one must be set. These are the values the app
     * shares rather than every radius it draws: a card, a panel inside a card, and the edge the content of All Apps
     * and Settings starts at beside a start shell. {@code sidebar-width}, the old menu bar's width, is no longer used
     * but still read, so a file written for it still loads. A later change can widen the set.
     */
    static final String[] NUMBERS = {
        "corner-card", "corner-inner", "sidebar-width", "content-edge",
    };
    /**
     * The least and the most of each of {@link #NUMBERS}, but {@code sidebar-width}, which nothing uses. Past them a
     * screen could come up empty or its rows too narrow for their titles. A corner may also be -1, a circle, and one
     * past the most is held at the most, where a shape is as round as it gets.
     */
    private static final float[][] RANGES = {{0, 360}, {0, 360}, null, {0, 160}};
    /** The font rules, in the {@code both} block. Every one must be set. */
    static final String[] FONTS = {"font-regular", "font-medium", "font-bold"};

    /** The colours of the day look and of the night look, by rule name. */
    public final Map<String, Integer> day = new HashMap<String, Integer>();
    public final Map<String, Integer> night = new HashMap<String, Integer>();
    /** The colours high contrast changes, by day and by night. A user's file takes those it leaves out from the app's. */
    public final Map<String, Integer> dayContrast = new HashMap<String, Integer>();
    public final Map<String, Integer> nightContrast = new HashMap<String, Integer>();
    /** The corners, spacing and fonts, which do not change with the theme. */
    public final Map<String, Float> numbers = new HashMap<String, Float>();
    public final Map<String, String> fonts = new HashMap<String, String>();

    /** The numbers a user's file set out of their range, which are the built-in ones instead. */
    public final List<String> outOfRange = new ArrayList<String>();

    private ThemeFile() { }

    /** The theme this text describes, or null when it is damaged, unknown, missing a rule or has one out of range. */
    public static ThemeFile parse(String text) {
        return parse(text, null);
    }

    /**
     * A user's theme in this text, or null when it is damaged, unknown or missing a rule. A rule in {@link #ADDED} that
     * the text leaves out is taken from {@code builtIn}, the built-in look, but for an {@code on-accent} on a night
     * fill of the text's own ({@link #whiteOnOwnFill}). So is a number out of its range ({@link #RANGES}), but
     * for a corner above it.
     */
    public static ThemeFile parse(String text, ThemeFile builtIn) {
        ThemeFile t = new ThemeFile();
        if (!RuleFile.read(text, t.new Reader())) return null;
        if (builtIn != null) whiteOnOwnFill(t.night, builtIn);
        for (String rule : COLOURS) {
            if (builtIn != null && has(ADDED, rule)) {
                if (!t.day.containsKey(rule)) t.day.put(rule, builtIn.day.get(rule));
                if (!t.night.containsKey(rule)) t.night.put(rule, builtIn.night.get(rule));
            }
            if (!t.day.containsKey(rule) || !t.night.containsKey(rule)) return null;
        }
        if (builtIn != null) {
            addMissing(t.dayContrast, builtIn.dayContrast);
            addMissing(t.nightContrast, builtIn.nightContrast);
        }
        for (int k = 0; k < NUMBERS.length; k++) {
            String rule = NUMBERS[k];
            Float f = t.numbers.get(rule);
            if (f == null) return null;
            if (isCorner(rule) && f > RANGES[k][1]) t.numbers.put(rule, f = RANGES[k][1]);
            if (inRange(k, f)) continue;
            if (builtIn == null) return null;
            t.numbers.put(rule, builtIn.numbers.get(rule));
            t.outOfRange.add(rule);
        }
        for (String rule : FONTS) if (!t.fonts.containsKey(rule)) return null;
        return t;
    }

    /** Whether the k-th of {@link #NUMBERS} may be {@code f}. */
    private static boolean inRange(int k, float f) {
        float[] range = RANGES[k];
        return range == null || f >= range[0] && f <= range[1] || f == -1 && isCorner(NUMBERS[k]);
    }

    private static boolean isCorner(String rule) {
        return rule.startsWith("corner-");
    }

    /** Puts the rules of a file away. */
    private final class Reader implements RuleFile.Rules {
        @Override public boolean block(String name) {
            return BOTH.equals(name) || colours(name) != null;
        }

        /** False when the rule is unknown, or a corner or font rule outside {@code both}. */
        @Override public boolean set(String block, String rule, String value) {
            if (isColour(rule)) {
                Integer c = RuleFile.colour(value);
                if (c == null) return false;
                if (!BOTH.equals(block)) {
                    colours(block).put(rule, c);
                } else {
                    day.put(rule, c);
                    night.put(rule, c);
                }
                return true;
            }
            if (!BOTH.equals(block)) return false;
            if (isNumber(rule)) {
                Float f = number(value);
                if (f == null) return false;
                numbers.put(rule, f);
                return true;
            }
            if (isFont(rule)) {
                String family = font(value);
                if (family == null) return false;
                fonts.put(rule, family);
                return true;
            }
            return false;
        }
    }

    /** The colours a block other than {@code both} sets, or null when no block has that name. */
    private Map<String, Integer> colours(String block) {
        return DAY.equals(block) ? day : NIGHT.equals(block) ? night : DAY_CONTRAST.equals(block) ? dayContrast
                : NIGHT_CONTRAST.equals(block) ? nightContrast : null;
    }

    /**
     * What is written on the accent fill was always white before {@code on-accent} came, so a night block that sets a
     * fill of its own and no on-accent keeps white, which is the built-in look's on-accent by day. By day a missing
     * on-accent is white either way.
     */
    private static void whiteOnOwnFill(Map<String, Integer> night, ThemeFile builtIn) {
        if (night.containsKey("on-accent")) return;
        for (String fill : new String[] {"fill-top", "fill-bottom"}) {
            if (night.containsKey(fill) && !night.get(fill).equals(builtIn.night.get(fill))) {
                night.put("on-accent", builtIn.day.get("on-accent"));
            }
        }
    }

    private static void addMissing(Map<String, Integer> to, Map<String, Integer> from) {
        for (Map.Entry<String, Integer> e : from.entrySet()) {
            if (!to.containsKey(e.getKey())) to.put(e.getKey(), e.getValue());
        }
    }

    private static boolean isColour(String rule) {
        return has(COLOURS, rule);
    }

    private static boolean isNumber(String rule) {
        return has(NUMBERS, rule);
    }

    private static boolean isFont(String rule) {
        return has(FONTS, rule);
    }

    private static boolean has(String[] rules, String rule) {
        for (String r : rules) if (r.equals(rule)) return true;
        return false;
    }

    /** A design-unit number. Negative is allowed, because a radius of -1 means a circle. */
    static Float number(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.length() == 0) return null;
        try {
            float f = Float.parseFloat(v);
            return Float.isNaN(f) || Float.isInfinite(f) ? null : Float.valueOf(f);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** A font family, written with or without quotes. */
    static String font(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.length() >= 2 && v.charAt(0) == '"' && v.charAt(v.length() - 1) == '"') {
            v = v.substring(1, v.length() - 1);
        }
        return v.length() == 0 ? null : v;
    }
}