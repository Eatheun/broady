package io.github.eatheun.broady.cards;

/** How large the apps on the grid are, when it turns its page, and where a key goes. Pure rules, unit-tested without Android. */
final class GridRules {
    static final int COLS = 6, ROWS = 2;
    /** Faster than this at the end of a drag, in pixels a second, is a fling. */
    private static final float FLING = 800;

    /** What is free over an app, between its icon and its name and under that, in a row high enough and in a lower one. */
    private static final int AIR = 14, LESS_AIR = 4;
    private static final float HIGH_ROW = 120;
    /** The largest icon and the smallest, the step between two sizes, and the least that is free between two rows. */
    private static final int LARGEST = 92, SMALLEST = 36, STEP = 4, BETWEEN = 5;

    private GridRules() { }

    /** How far apart the parts of an app are in a row {@code row} high, in units. */
    static int air(float row) {
        return row < HIGH_ROW ? LESS_AIR : AIR;
    }

    /** The size of the icons in a row {@code row} high over a name whose line is {@code line} high, in units. */
    static int icon(float row, float line) {
        int fits = (int) ((row - line - 2 * air(row) - BETWEEN) / STEP) * STEP;
        return Math.max(SMALLEST, Math.min(LARGEST, fits));
    }

    /** The height of an app in such a row: it has the same air over its icon and under its name as between them. */
    static float high(float row, float line) {
        return Math.min(row, icon(row, line) + line + 3 * air(row));
    }

    /**
     * The page a drag ends on: 1 for the next, -1 for the one before, 0 to stay. {@code dx} is how far the finger is
     * from where it came down and {@code vx} its speed, both below 0 towards the next page. A fling turns the page
     * only the way the page was dragged, so one that throws the page back stays; a slow drag turns it from a quarter
     * of {@code width}.
     */
    static int turn(float dx, float vx, float width) {
        if (Math.abs(vx) > FLING) return dx * vx > 0 ? (vx < 0 ? 1 : -1) : 0;
        return Math.abs(dx) > width / 4f ? (dx < 0 ? 1 : -1) : 0;
    }

    /**
     * The app one step before (-1) or after (1) app {@code i} of {@code n} in its row, with {@code per} apps to a page:
     * past the end of the row on the same row of the page beside it, or on that page's first when the row is empty
     * there; -1 when there is none.
     */
    static int beside(int i, int step, int n, int per) {
        int to = i + step, row = i % per / COLS, first = (i / per + step) * per;
        if (to >= 0 && to / COLS == i / COLS) return to < n ? to : -1;
        if (first < 0 || first >= n) return -1;
        if (step < 0) return first + row * COLS + COLS - 1;
        return first + row * COLS < n ? first + row * COLS : first;
    }
}
