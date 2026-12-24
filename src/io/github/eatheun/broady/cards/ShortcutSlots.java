package io.github.eatheun.broady.cards;

import java.util.Arrays;

/**
 * Which of the saved shortcuts the Shortcuts card and the shell's favourites show, and the size of the card's cells.
 * Pure rules with no Android, so they are unit-tested.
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

    /**
     * The slots of the shell's first {@code n} favourites: those with an app that the card shows, in the card's
     * order, then the others with an app, then the empty ones, which leave their room at the end blank.
     */
    public static int[] favourites(int[] holds, int n) {
        int[] card = shown(holds), order = new int[holds.length];
        int k = 0;
        for (int i : card) if (holds[i] != EMPTY) order[k++] = i;
        for (int i = 0; i < holds.length; i++) {
            if (holds[i] != EMPTY && Arrays.binarySearch(card, i) < 0) order[k++] = i;
        }
        for (int i = 0; i < holds.length; i++) if (holds[i] == EMPTY) order[k++] = i;
        return Arrays.copyOf(order, Math.min(n, order.length));
    }
}
