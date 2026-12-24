package io.github.eatheun.broady.arcade;

/** What a game can say to the arcade: the numbers in the panel beside its field, and the record that is kept. */
public interface Table {
    /** The number in the panel: the score, or what the game counts. */
    void value(int n);

    /** The record kept for the game. */
    int record();

    /** Keep {@code n} as the record if it is higher. */
    void record(int n);

    /** Show that {@code n} of {@code all} balls, or lives, are left. */
    void left(int n, int all);

    /** Whether the game's own button does anything now. */
    void action(boolean on);
}
