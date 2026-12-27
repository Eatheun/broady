package io.github.eatheun.broady.core;

/**
 * When the first-run card is up, as pure rules with no Android imports. Each grant the card asks for is one bit.
 *
 * <p>The card is up until it is first closed with Done, and again whenever a grant Broady had is gone, because Android
 * or the user took it back outside Broady. Broady has a grant once it has seen it while the card is down, or when Done
 * is tapped, and no longer has one the driver gives up in Broady itself ({@link #givenUp}). A grant that was never
 * given does not bring the card back: closing it without that grant is a choice.
 */
public final class FirstRun {
    /** Broady is the home screen, it may read the location, and it has notification access. */
    public static final int HOME = 1, LOCATION = 2, NOTIFICATIONS = 4;
    /** It may change the brightness of the screen. Only Settings asks for this one, so the card never comes back for it. */
    public static final int BRIGHTNESS = 8;

    private FirstRun() { }

    /** Whether the card should be up: it was never closed, or a grant in {@code had} is missing from {@code now}. */
    public static boolean show(boolean done, int had, int now) {
        return !done || (had & ~now) != 0;
    }

    /** Whether the language is asked for first: only at the first start of all, and until one is chosen. */
    public static boolean asksLanguage(boolean done, boolean chosen) {
        return !done && !chosen;
    }

    /**
     * The grants Broady had, once the driver gives up {@code grant} in Broady: the home screen, location or
     * notification access from their rows in Settings.
     */
    public static int givenUp(int had, int grant) {
        return had & ~grant;
    }
}
