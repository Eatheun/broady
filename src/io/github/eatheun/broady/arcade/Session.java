package io.github.eatheun.broady.arcade;

/**
 * The one game that is open, from entering it to letting go of it. Pure, so that a game that is left always exits, and
 * exits once, is unit-tested.
 */
final class Session {
    private ArcadeGame game;

    /** The open game, or null. */
    ArcadeGame game() {
        return game;
    }

    /** Enter a game whose field is on screen. */
    void open(ArcadeGame g) {
        close();
        game = g;
        g.onEnter();
    }

    /**
     * Let go of the open game, if there is one: it saves, exits and is forgotten, also when it throws while it does.
     * Returns what it saved, or null.
     */
    String close() {
        ArcadeGame g = game;
        game = null;
        if (g == null) return null;
        String kept = null;
        try {
            kept = g.save();
        } catch (RuntimeException broken) {
            // There is nothing to carry on; it still has to exit.
        }
        try {
            g.onExit();
        } catch (RuntimeException broken) {
            // It is dropped all the same.
        }
        return kept;
    }
}
