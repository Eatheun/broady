package io.github.eatheun.broady.cards;

import java.util.Arrays;

/**
 * Which of the saved shortcuts the Shortcuts card and the shell's favourites show, and the size of the card's cells.
 * Pure rules with no Android, so they are unit-tested.
 */
public final class ShortcutSlots {
    /** The card's columns, and how many shortcuts it shows: fewer than are saved, so that each has room for its name. */
    public static final int COLS = 2, SHOWN = 4;
    /** The space beside the cells, and the least width of a cell, in units. */
    public static final float EDGE = 6, MIN_CELL_W = 126;
    /** From this height a card has more room around its title bar and larger icons. */
    private static final float HIGH = 260, LIFT = 8;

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

    /** What is free over the title bar, and so under it when the card is folded, on a card {@code h} units high. */
    public static float headY(float h) {
        return h > HIGH ? 4 : 0;
    }

    /** The top of the cells, right under the title bar. */
    public static float gridY(float h) {
        return headY(h) + 76;
    }

    /** The height of a cell: they share what is under the title bar. */
    public static float cellH(float h) {
        return (h - gridY(h) - (h > HIGH ? 8 : 0)) / 2;
    }

    /** The size of an app's icon: what the name under it, {@code nameH} high, leaves of the cell, and no more than 60. */
    public static float icon(float h, float nameH) {
        return Math.min(60, cellH(h) - nameH - 4);
    }

    /**
     * Where the icon is in its cell, with the name under it in the middle together. On a low card the cells end at its
     * edge, so what is in them is a little higher.
     */
    public static float iconY(float h, float nameH) {
        return (cellH(h) - (h > HIGH ? 0 : LIFT) - icon(h, nameH) - gap(h, nameH) - nameH) / 2;
    }

    /** Where the name is in its cell. */
    public static float nameY(float h, float nameH) {
        return iconY(h, nameH) + icon(h, nameH) + gap(h, nameH);
    }

    private static float gap(float h, float nameH) {
        return Math.min(4, (cellH(h) - icon(h, nameH) - nameH) / 3);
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
        int[] card = shown(holds), out = new int[Math.min(n, holds.length)];
        for (int i = 0, k = 0; k < out.length; i++) {
            int slot = i % holds.length;
            int turn = holds[slot] == EMPTY ? 2 : Arrays.binarySearch(card, slot) < 0 ? 1 : 0;
            if (turn == i / holds.length) out[k++] = slot;
        }
        return out;
    }
}
