package io.github.eatheun.kit;

/** How the grid of a {@link Picker} fits its window. In units; pure rules with no Android, so they can be tested. */
final class GridFit {
    /** Three rows and a part of the next, which shows that the grid goes on. */
    static final float ROWS = 3.33f;
    /** The most a row is high, and the least width of a picture with its name. */
    private static final int ROW = 150, COLUMN = 170;

    private GridFit() { }

    /** How high a row is when the grid has this much room. */
    static float row(float room) {
        return Math.min(ROW, room / ROWS);
    }

    static int columns(float wide) {
        return Math.max(1, (int) (wide / COLUMN));
    }
}
