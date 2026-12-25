package io.github.eatheun.broady.arcade;

/**
 * The one game that is open, from opening it to letting go of it: the numbers it has reached, and what becomes of its
 * record and of the game that was kept. Pure, so that a game that is left always exits, and exits once, and that
 * nothing a player wants to keep is lost, is unit-tested.
 */
final class Session {
    /** What outlives a game, under the id of the game. */
    interface Store {
        int record(String id);

        void record(String id, int n);

        /** The text of the game that was left half way, or null. */
        String kept(String id);

        /** Keep a game to carry on with and the number it showed, or none when {@code text} is null. */
        void keep(String id, String text, int value);
    }

    private final Store store;
    private String id;
    private ArcadeGame game;
    private int value, record;
    /** This is a new game without a first move, so what is kept stays: it may be for a field of another size. */
    private boolean untouched;

    Session(Store store) {
        this.store = store;
    }

    /** Whether a game is kept that {@code g} can carry on with on a field {@code w} by {@code h} units. */
    static boolean waits(Store store, String id, ArcadeGame g, float w, float h) {
        String kept = store.kept(id);
        return kept != null && g.reads(w, h, kept);
    }

    /** The open game, or null. */
    ArcadeGame game() {
        return game;
    }

    /** Open a game on a field {@code w} by {@code h} units, before it builds its field. */
    void open(String id, ArcadeGame g, float w, float h) {
        close();
        this.id = id;
        game = g;
        value = 0;
        record = store.record(id);
        untouched = !waits(store, id, g, w, h);
    }

    /** The game shows this number; the first one above 0 is a first move. */
    void value(int n) {
        value = n;
        if (n > 0) untouched = false;
    }

    /** The record, with what the open game has reached. */
    int record() {
        return record;
    }

    /** Whether {@code n} is a new record. It is only written when the game is let go or started again. */
    boolean record(int n) {
        if (n <= record) return false;
        record = n;
        return true;
    }

    private void writeRecord() {
        if (record > store.record(id)) store.record(id, record);
    }

    /** Start the open game again. */
    void newGame() {
        writeRecord();
        game.newGame();
    }

    /** Let go of the open game, if there is one: it saves, exits and is forgotten, also when it throws while it does. */
    void close() {
        ArcadeGame g = game;
        game = null;
        if (g == null) return;
        String text = null;
        try {
            text = g.save();
        } catch (RuntimeException broken) {
            // There is nothing to carry on; it still has to exit.
        }
        try {
            g.onExit();
        } catch (RuntimeException broken) {
            // It is dropped all the same.
        }
        writeRecord();
        if (text != null || !untouched) store.keep(id, text, value);
    }
}
