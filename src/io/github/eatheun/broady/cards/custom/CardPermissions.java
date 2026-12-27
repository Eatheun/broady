package io.github.eatheun.broady.cards.custom;

import java.util.List;
import java.util.function.Function;

/**
 * The names a card may ask for in {@code card.json}, and what each one opens. A card lists what it needs and the
 * user approves it once; the bridge checks the name on every call, so a card can never reach further than the list
 * it was approved for. The plain-language name of each one lives in the string resources, not here.
 *
 * <p>There are ten. Reading is separate from controlling, so a card that only shows the speed does not get the
 * volume, and {@code system-commands} is separate from everything else: it needs its own approval and its own
 * warning, or developer mode, and it works only while USB debugging is on.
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

    /**
     * Whether the list lets a card read the speed, music, weather or navigation, which needs a warning in the approval
     * prompt: the site list holds what the page loads and fetches, but not every way a web page can connect - WebRTC
     * goes around it - so such a card could still send what it reads off the unit.
     */
    public static boolean readsDrivingData(List<String> permissions) {
        return has(permissions, SPEED) || has(permissions, MUSIC) || has(permissions, WEATHER) || has(permissions, NAVIGATION);
    }

    /**
     * The text of the approval prompt: the card's title, the plain name of each permission it needs ({@code name}
     * gives it), and the sites it may reach, under the {@code needs} and {@code internet} headings.
     */
    public static String approvalText(CardFile card, Function<String, String> name, String needs,
                                      String internet) {
        StringBuilder message = new StringBuilder(card.title).append("\n\n");
        if (!card.permissions.isEmpty()) {
            message.append(needs).append("\n");
            for (String perm : card.permissions) message.append("- ").append(name.apply(perm)).append("\n");
        }
        if (!card.internet.isEmpty()) {
            message.append("\n").append(internet).append("\n");
            for (String host : card.internet) message.append("- ").append(host).append("\n");
        }
        return message.toString();
    }
}
