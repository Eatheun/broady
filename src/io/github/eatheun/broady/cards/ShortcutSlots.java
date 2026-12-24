package io.github.eatheun.broady.cards;

/**
 * Which of the saved shortcuts the Shortcuts card shows, and the size of its cells. Pure rules with no Android, so
 * they are unit-tested.
 */
public final class ShortcutSlots {
    /** The card's columns, and how many shortcuts it shows: fewer than are saved, so that each has room for its name. */
    public static final int COLS = 2, SHOWN = 4;
    /** A cell, and the room for the name in it, in units. */
    public static final float CELL_W = 126, CELL_H = 84, LABEL_W = CELL_W - 8;

    /** What a slot holds, the first to be shown first: a saved pick, the default app of a slot never set, nothing, or
     *  a saved pick whose app is not on the unit now. */
    public static final int SAVED = 0, DEFAULT = 1, EMPTY = 2, MISSING = 3;

    private ShortcutSlots() { }

    /**
     * The slots to show, given what each one holds: as many as fit, saved picks before defaults before empty ones, and
     * a pick whose app is missing last, so that a new pick does not replace it while another slot is free. The ones
     * chosen that have an app come first, and each group keeps the order of its slots.
     */
    public static int[] shown(int[] holds) {
        boolean[] in = new boolean[holds.length];
        int n = 0, max = Math.min(SHOWN, holds.length);
        for (int kind = SAVED; kind <= MISSING; kind++) {
            for (int i = 0; i < holds.length && n < max; i++) {
                if (holds[i] != kind) continue;
                in[i] = true;
                n++;
            }
        }
        int[] out = new int[n];
        int k = 0;
        for (int i = 0; i < holds.length; i++) if (in[i] && holds[i] <= DEFAULT) out[k++] = i;
        for (int i = 0; i < holds.length; i++) if (in[i] && holds[i] > DEFAULT) out[k++] = i;
        return out;
    }
}
