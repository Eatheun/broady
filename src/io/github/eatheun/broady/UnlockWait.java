package io.github.eatheun.broady;

/**
 * When Home may read its stored data: once, as soon as the user is unlocked. Android starts the home screen before that
 * when the unit boots, also on a unit with no screen lock, and until the unlock Broady's preferences and files cannot
 * be opened. Already unlocked, as at every start but the one at boot, it goes on at once and listens for nothing. Used
 * on the main thread only, and nothing here touches Android, so what a locked start does is a unit test.
 */
abstract class UnlockWait {
    private boolean listening, over;

    /** Whether the user is unlocked now. */
    abstract boolean unlocked();

    /** Have {@link #look} called at the unlock, until {@link #ignore}. */
    abstract void listen();

    abstract void ignore();

    /** The user is unlocked: load the start files and build Home. */
    abstract void go();

    /** Go on if the user is unlocked, or else wait for it: called as the activity is created, and at the unlock. */
    final void look() {
        if (over) return;
        if (!unlocked()) {
            if (listening) return;
            listening = true;
            listen();
            // An unlock between the first look and the listening is not told again.
            if (!unlocked()) return;
        }
        end();
        go();
    }

    /** Wait no more: Home goes on, or the activity went before the unlock. */
    final void end() {
        over = true;
        if (listening) ignore();
        listening = false;
    }
}
