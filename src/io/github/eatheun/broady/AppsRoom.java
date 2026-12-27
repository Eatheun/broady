package io.github.eatheun.broady;

import io.github.eatheun.broady.ui.ScreenRoom;

/**
 * Where All Apps has its filter, the grid of apps and the marks of its pages, in units from the top of the screen. The filter
 * stands in the title row, or in a row of its own where that has no room for it. Pure rules, unit-tested without Android.
 */
final class AppsRoom {
    static final float MARKS_H = 12;
    /** What a row for the filter takes, and how far its top is over the grid: it is drawn lower than the finger needs. */
    private static final float FILTER_ROW = 72, FILTER_UP = 84;
    /** What is free between the grid and a keyboard's or a player's top, for the marks, and the least height of the grid. */
    private static final float FOOT = 44, TIGHT_FOOT = 28, TYPING_FOOT = 20, LEAST = 84;

    /** Where the filter is, the grid and how high that is, and the marks. */
    final float filter, grid, gridH, marks;
    private final ScreenRoom screen;

    private AppsRoom(ScreenRoom screen, float filter, float grid, float gridH, float marks) {
        this.screen = screen;
        this.filter = filter;
        this.grid = grid;
        this.gridH = gridH;
        this.marks = marks;
    }

    static AppsRoom of(ScreenRoom screen, boolean filterRow) {
        float grid = screen.content + (filterRow ? FILTER_ROW : 0), foot = screen.tight ? TIGHT_FOOT : FOOT;
        float filter = filterRow ? Math.max(screen.title + ScreenRoom.TITLE_H, grid - FILTER_UP) : screen.title;
        float end = screen.player - foot;
        return new AppsRoom(screen, filter, grid, end - grid, end + (screen.tight ? 4 : 8));
    }

    /** The same screen while a keyboard leaves only this much of it, from the top: the grid is right under the title row. */
    AppsRoom over(float seen) {
        float top = screen.title + ScreenRoom.TITLE_H + 4;
        float high = Math.max(LEAST, Math.min(seen - TYPING_FOOT - top, grid + gridH - top));
        return new AppsRoom(screen, filter, top, high, top + high + 4);
    }
}
