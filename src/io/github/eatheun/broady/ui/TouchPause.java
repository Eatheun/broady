package io.github.eatheun.broady.ui;

/**
 * Which touches Broady's windows, the activity's and its dialogs', take no notice of: for a moment after something else
 * came under the finger, so the second tap of a double tap does not land on it, and while a dialog is open over the
 * window. A touch is ignored or taken whole, by how it started. Nothing here touches Android, so it is a unit test.
 */
final class TouchPause {
    /** How long, in milliseconds: as long as Android waits for the second tap of a double tap. */
    static final int MS = 300;
    private long until;

    /** Something else came under the finger at {@code now}, in uptime. */
    void start(long now) {
        until = now + MS;
    }

    /** The touches of one window. */
    final class Touches {
        private boolean ignoring;

        /** Whether to ignore this event at {@code at}, in uptime; {@code down} when it starts a touch. */
        boolean ignores(boolean down, long at, boolean covered) {
            if (down) ignoring = covered || at < until;
            return ignoring;
        }
    }
}
