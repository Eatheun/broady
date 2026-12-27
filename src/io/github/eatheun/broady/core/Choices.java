package io.github.eatheun.broady.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;

/**
 * What the driver chose in Settings, but for the language, which is in {@link Env}, and the layout, in {@code Look}.
 */
public final class Choices {
    private Choices() { }

    /** The launcher's own settings, so the file name is not repeated around the code. */
    public static SharedPreferences prefs(Context c) {
        return Prefs.get(c, "ui");
    }

    private static void save(Context c, String key, String choice) {
        prefs(c).edit().putString(key, choice).apply();
    }

    private static void save(Context c, String key, boolean on) {
        prefs(c).edit().putBoolean(key, on).apply();
    }

    /** One of the three of {@link DayNight}. */
    public static String theme(Context c) {
        return Env.saved(c, "theme", DayNight.LIGHT);
    }

    public static void setTheme(Context c, String t) {
        save(c, "theme", t);
    }

    /** The name of the palette in {@code res/raw/palettes.css}, or "" before one is picked. */
    public static String palette(Context c) {
        return Env.saved(c, "palette", "");
    }

    public static void setPalette(Context c, String name) {
        save(c, "palette", name);
    }

    /** A start shell on the right of the screen (for cars whose head unit is closer to the driver's right hand). */
    public static boolean sidebarRight(Context c) {
        return Env.saved(c, "sidebarRight", false);
    }

    public static void setSidebarRight(Context c, boolean right) {
        save(c, "sidebarRight", right);
    }

    /** The speedometer in the speed panel; when hidden, the destination takes its place. */
    public static boolean showSpeed(Context c) {
        return Env.saved(c, "showSpeed", true);
    }

    public static void setShowSpeed(Context c, boolean show) {
        save(c, "showSpeed", show);
    }

    /**
     * True when the speedometer should read in km/h. Before a choice it follows the region of the unit's own system
     * locale, never the interface language: the few regions that read road speed in miles per hour.
     */
    public static boolean speedKmh(Context c) {
        String unit = Env.saved(c, "speedUnit", "");
        if (unit.equals("kmh") || unit.equals("mph")) return unit.equals("kmh");
        return !Arrays.asList("US", "GB", "LR", "MM").contains(Env.unitLocale().getCountry());
    }

    public static void setSpeedKmh(Context c, boolean kmh) {
        save(c, "speedUnit", kmh ? "kmh" : "mph");
    }

    /** High-contrast theme: stronger text, accent, card fill and edges, so it reads in bright sunlight. */
    public static boolean highContrast(Context c) {
        return Env.saved(c, "highContrast", false);
    }

    public static void setHighContrast(Context c, boolean on) {
        save(c, "highContrast", on);
    }

    /**
     * The Advanced switch in Settings: custom cards, and the rows for them, developer mode and USB debugging. Off until
     * it is switched on; {@code CustomCards.startup} settles where it starts.
     */
    public static boolean advanced(Context c) {
        return Env.saved(c, "advanced", false);
    }

    public static void setAdvanced(Context c, boolean on) {
        save(c, "advanced", on);
    }

    /** The arcade, which is off until it is switched on in Settings, and only there while Advanced is on. */
    public static boolean arcade(Context c) {
        return advanced(c) && Env.saved(c, "arcade", false);
    }

    public static void setArcade(Context c, boolean on) {
        save(c, "arcade", on);
    }

    /** Reduced motion: no ripple or page animation. */
    public static boolean reducedMotion(Context c) {
        return Env.saved(c, "reducedMotion", false);
    }

    public static void setReducedMotion(Context c, boolean on) {
        save(c, "reducedMotion", on);
    }

    /** The multiplier for the chosen text size: the car-size base, or larger. There is no smaller size. */
    public static float textScale(Context c) {
        return "large".equals(textSize(c)) ? 1.2f : 1f;
    }

    /** The text size choice: "normal" (the default) or "large" only. An unknown one, including the old "small",
     *  is normal. */
    public static String textSize(Context c) {
        return "large".equals(Env.saved(c, "textSize", "normal")) ? "large" : "normal";
    }

    public static void setTextSize(Context c, String size) {
        save(c, "textSize", size);
    }
}
