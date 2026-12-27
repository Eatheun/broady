package io.github.eatheun.broady;

/** Where the parts of the first start's language step are, on a window this wide and high, in units. Pure rules. */
final class LanguageStepRoom {
    static final int COLUMNS = 3;
    /** The least height of what a finger taps. */
    private static final int TOUCH = 76;
    /** The button that goes on. */
    static final int NEXT_W = 120, NEXT_H = TOUCH;
    /** How far the words beside it reach past it, at the top and at the foot. */
    static final int WORDS_OVER = 8;
    /** How many rows are in sight without a part of another one. */
    private static final int ROWS = 4;
    /** How many are when there are more: the part of the next one shows that it goes on. */
    private static final float MORE_ROWS = 4.45f;
    /** Up to here a screen is narrow or low, and has less air. */
    private static final float NARROW = 1100, LOW = 560;

    /** What is free at both sides, over the tiles and under the button, and between two tiles. */
    final float side, top, gap;
    final float tileW, tileH;
    /** How high all rows are, what of that is in sight, and the air under it, which has their shadow. */
    final float all, seen, foot;
    /** The top of the button. */
    final float next;

    LanguageStepRoom(float w, float h, int languages) {
        boolean tight = w <= NARROW || h < LOW;
        side = tight ? 32 : 64;
        top = tight ? 28 : 48;
        gap = tight ? 12 : 16;
        next = h - top - NEXT_H;
        foot = tight ? 20 : 24;
        float room = next - foot - top;
        int rows = (languages + COLUMNS - 1) / COLUMNS;
        boolean fits = rows <= ROWS && (room - (ROWS - 1) * gap) / ROWS >= TOUCH;
        tileW = (w - 2 * side - (COLUMNS - 1) * gap) / COLUMNS;
        float high = fits ? (room - (ROWS - 1) * gap) / ROWS : (room - ROWS * gap) / MORE_ROWS;
        tileH = Math.max(TOUCH, (float) Math.floor(high));
        all = rows * (tileH + gap) - gap;
        seen = Math.min(all, room);
    }

    float x(int i) {
        return side + i % COLUMNS * (tileW + gap);
    }

    /** From the top of the first row. */
    float y(int i) {
        return i / COLUMNS * (tileH + gap);
    }

    /** How wide what there is to say beside the button may be. Its two lines may be a little higher than the button. */
    float words(float w) {
        return w - 2 * side - NEXT_W - 2 * gap;
    }
}
