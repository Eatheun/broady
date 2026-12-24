package io.github.eatheun.broady.core;

/**
 * Where the Advanced switch in Settings starts, as a pure rule with no Android imports. Behind it are custom cards,
 * the local ADB shell, the USB debugging row and developer mode. The one exception is making Broady the home screen and
 * restoring the previous one: the first run depends on it, so its local ADB commands run with the switch off too.
 *
 * <p>It is off by default. Only a unit that ran Broady before the switch existed, and already has a custom card, starts
 * with it on, so an update takes no card away. The rule runs once; after that the switch is the owner's.
 */
public final class Advanced {
    private Advanced() { }

    /**
     * Whether the switch starts on: Broady {@code ranBefore}, and there is a card folder or an approved card.
     */
    public static boolean startsOn(boolean ranBefore, boolean cardFolders, boolean approvals) {
        return ranBefore && (cardFolders || approvals);
    }
}
