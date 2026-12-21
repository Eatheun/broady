package io.github.eatheun.broady.cards.custom;

import java.util.List;

/**
 * The names a card may ask for in {@code card.json}, and what each one opens. A card lists what it needs and the
 * user approves it once; the bridge checks the name on every call, so a card can never reach further than the list
 * it was approved for. The plain-language name of each one lives in the string resources, not here.
 *
 * <p>There are ten. Reading is separate from controlling, so a card that only shows the speed does not get the
 * volume, and {@code system-commands} is separate from everything else: it needs its own approval and its own
 * warning, and it works only while USB debugging is on.
 */
public final class CardPermissions {
    public static final String SPEED = "speed";
    public static final String MUSIC = "music";
    public static final String WEATHER = "weather";
    public static final String NAVIGATION = "navigation";
    public static final String THEME = "theme";
    public static final String OPEN_APPS = "open-apps";
    public static final String MUSIC_CONTROL = "music-control";
    public static final String VOLUME = "volume";
    public static final String BRIGHTNESS = "brightness";
    public static final String SYSTEM_COMMANDS = "system-commands";

    /** Every permission a card may ask for, in the order the approval prompt lists them. */
    public static final String[] ALL = {SPEED, MUSIC, WEATHER, NAVIGATION, THEME, OPEN_APPS, MUSIC_CONTROL, VOLUME,
            BRIGHTNESS, SYSTEM_COMMANDS};

    private CardPermissions() { }

    /** Whether {@code name} is one of the permissions above. An unknown name rejects the whole {@code card.json}. */
    public static boolean isKnown(String name) {
        for (String p : ALL) if (p.equals(name)) return true;
        return false;
    }

    /** Whether the list asks for system commands, which need a second approval with a plain warning. */
    public static boolean wantsSystemCommands(List<String> permissions) {
        return permissions != null && permissions.contains(SYSTEM_COMMANDS);
    }

    /** Whether {@code permissions} includes {@code name}. */
    public static boolean has(List<String> permissions, String name) {
        return permissions != null && permissions.contains(name);
    }
}
