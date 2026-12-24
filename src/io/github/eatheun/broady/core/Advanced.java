package io.github.eatheun.broady.core;

/**
 * Where the Advanced switch in Settings starts, as a pure rule with no Android imports. Behind it are custom cards,
 * the system commands they may run through the unit's own ADB, the USB debugging row and developer mode.
 *
 * <p>It is off by default. Only a unit that ran Broady before the switch existed, and already uses one of those, starts
 * with it on, so an update takes nothing away. The rule runs once; after that the switch is the owner's.
 */
public final class Advanced {
    private Advanced() { }

    /**
     * Whether the switch starts on: Broady {@code ranBefore}, and there is a card folder, an approved card, recovery
     * mode to switch back from, or USB debugging on.
     */
    public static boolean startsOn(boolean ranBefore, boolean cardFolders, boolean approvals, boolean recovery,
                                   boolean debugging) {
        return ranBefore && (cardFolders || approvals || recovery || debugging);
    }
}
