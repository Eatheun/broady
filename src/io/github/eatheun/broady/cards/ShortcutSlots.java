package io.github.eatheun.broady.cards;

/**
 * Which of the saved shortcuts the Shortcuts card shows, and the size of its cells. Pure rules with no Android, so
 * they are unit-tested.
 */
public final class ShortcutSlots {
    /** The card's columns, and how many shortcuts it shows: fewer than are saved, so that each has room for its name. */
    public static final int COLS = 2, SHOWN = 4;
    /** The space beside the cells, the least width of a cell, and its height, in units. */
    public static final float EDGE = 6, MIN_CELL_W = 126, CELL_H = 84;

    /** What a slot holds, the first to be shown first: a saved pick that is on the unit, the default app of a slot
     *  never set, or no app. */
    public static final int SAVED = 0, DEFAULT = 1, EMPTY = 2;

    private ShortcutSlots() { }

    /** The width of a cell on a card {@code w} units wide. */
    public static float cellW(float w) {
        return Math.max(MIN_CELL_W, (w - 2 * EDGE) / COLS);
    }

    /** The room for the name in a cell on a card {@code w} units wide. */
    public static float labelW(float w) {
        return cellW(w) - 8;
    }

    /**
     * The slots to show, given what each one holds: as many as fit, saved picks before defaults before empty ones,
     * always in the order of the slots.
     */
    public static int[] shown(int[] holds) {
        boolean[] in = new boolean[holds.length];
        int n = 0;
        for (int kind = SAVED; kind <= EMPTY; kind++) {
            for (int i = 0; i < holds.length && n < SHOWN; i++) {
                if (holds[i] != kind) continue;
                in[i] = true;
                n++;
            }
        }
        int[] out = new int[n];
        for (int i = 0, k = 0; k < n; i++) if (in[i]) out[k++] = i;
        return out;
    }
}
