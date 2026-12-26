package io.github.eatheun.broady.cards;

/** When the app grid turns its page, and where a key goes from an app on it. Pure rules, unit-tested without Android. */
final class GridRules {
    static final int COLS = 6, ROWS = 2;
    /** Faster than this at the end of a drag, in pixels a second, is a fling. */
    private static final float FLING = 800;

    private GridRules() { }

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
