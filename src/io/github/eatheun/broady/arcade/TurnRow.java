package io.github.eatheun.broady.arcade;

/**
 * Where the next turn stands in its box beside a game, {@code room} units wide: the arrow and the words after it, from
 * the start edge. On a thin panel the words are the distance alone, which must show with its unit. A pure rule with no
 * Android, so it is unit-tested.
 */
final class TurnRow {
    /** The start and the size of the arrow, the start and the width of the words, and the text size of the distance. */
    final float arrowX, arrow, wordsX, words, size;

    TurnRow(boolean thin, float room) {
        arrowX = thin ? 8 : 14;
        arrow = thin ? 48 : 52;
        wordsX = thin ? 62 : 82;
        words = room - wordsX - (thin ? 8 : 12);
        size = thin ? 34 : 36;
    }
}
