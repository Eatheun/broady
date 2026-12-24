package io.github.eatheun.broady.arcade;

/** What a game can say to the arcade: the numbers in the panel beside its field, and the record that is kept. */
public interface Table {
    /** The number in the panel: the score, or what the game counts, which is 0 until the first move. */
    void value(int n);

    /** The record of the game, with what was reached since it was opened. */
    int record();

    /** Show {@code n} as the record if it is higher. It is kept when the game is let go or started again. */
    void record(int n);

    /** Show that {@code n} of {@code all} balls, or lives, are left. */
    void left(int n, int all);

    /** Whether the game's own button does anything now. */
    void action(boolean on);

    /** Start again, as the New game button does: for a tap on a game that has ended. */
    void newGame();
}
