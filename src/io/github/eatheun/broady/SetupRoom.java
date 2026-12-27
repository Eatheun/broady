package io.github.eatheun.broady;

import io.github.eatheun.broady.ui.ScreenRoom;

/** Where the parts of the first start's setup screen are, on a window this wide and high, in units. */
final class SetupRoom {
    /** How many layouts are in sight, what is between two things, and what the card has over and under its rows. */
    static final int TILES = 3, GAP = 16, CARD_IN = 8;
    /** What is free at both sides, and how wide what is between is. */
    final float side, wide;
    final float title, card, row, cardH;
    /** The layouts, and the button beside them, which ends where they do. */
    final float tiles, tileW, tileH, done;

    /** @param rows how many permissions the card has */
    SetupRoom(float w, float h, int rows) {
        boolean tight = new ScreenRoom(w, h).tight;
        side = tight ? 32 : 64;
        wide = w - 2 * side;
        title = tight ? 12 : 28;
        card = tight ? 92 : 120;
        row = tight ? 76 : 84;
        cardH = rows * row + 2 * CARD_IN;
        tiles = card + cardH + GAP;
        done = tight ? 176 : 208;
        tileW = (float) Math.floor((wide - done - TILES * GAP) / TILES);
        tileH = h - (tight ? 20 : 40) - tiles;
    }
}
