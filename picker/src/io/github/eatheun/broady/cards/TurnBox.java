package io.github.eatheun.broady.cards;

/**
 * Where the turn instruction sits on a drive card {@code cardH} units high, in units. Two lines of instruction fit on
 * every height the layout check accepts. A pure rule with no Android, so it is unit-tested.
 */
final class TurnBox {
    /** The top of the box on the card's map, and the height of the distance in it. */
    static final float Y = 12, TITLE_H = 36;
    /** The height of the box, the tops of the distance and the instruction in it, and the instruction's height. */
    final float h, titleY, textY, textH;

    TurnBox(float cardH) {
        h = Math.min(128, cardH - 90);
        textY = Math.min(54, Math.max(48, h - 62));
        titleY = textY - 40;
        textH = Math.min(58, h - textY);
    }
}
