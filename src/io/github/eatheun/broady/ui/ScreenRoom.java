package io.github.eatheun.broady.ui;

/**
 * Where a screen beside the shell has its title, what is under that, and the mini player at its foot, in units of the window
 * and from the corner of what the shell leaves of it. A narrow or a low screen has less air, not smaller parts. Pure rules
 * with no Android, so they are unit-tested.
 */
public final class ScreenRoom {
    /** What is free at both sides, and between two things beside each other. */
    public static final float SIDE = LayoutFile.GAP;
    /** The height of the title row, which a button in it takes touches on, and of the mini player. */
    public static final float TITLE_H = 76, PLAYER_H = 88;
    /** How far the words of a title stand inside the edge of what is under them. */
    public static final float TITLE_IN = 8;
    private static final float NARROW = 1100, LOW = 560;

    /** How wide things are between the two sides. */
    public final float wide;
    public final boolean tight;
    /** The top of the title row, of what is under it, and of the mini player. */
    public final float title, content, player;

    /** @param w how wide the room beside the shell is, and {@code h} how high */
    public ScreenRoom(float w, float h) {
        wide = w - 2 * SIDE;
        tight = w <= NARROW || h < LOW;
        title = tight ? 8 : 16;
        content = title + TITLE_H + title;
        player = h - SIDE - PLAYER_H;
    }
}
