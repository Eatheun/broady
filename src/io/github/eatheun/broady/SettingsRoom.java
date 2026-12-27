package io.github.eatheun.broady;

/**
 * How Settings shares out the room the shell leaves it, in units, as pure rules: the title row, which stays where it is,
 * the cards under it, and how high the rows in them are. Every page has its title in the same place.
 */
public final class SettingsRoom {
    /** Between two cards, and around them. */
    public static final int GAP = 16;
    /** The least height of a row, which is as high as a finger needs. The title row is as high. */
    static final int ROW = 76;
    /** The most a row is stretched to. */
    static final int HIGH_ROW = 92;
    /** What scrolls under the title row starts this far over the cards. */
    static final int OVER = 8;
    /** What a card has above its first row and under its last one, together. */
    private static final int CARD = 16;
    /** The gap where there is no room for a whole one. */
    private static final int LESS = 8;
    /** What the first page needs under the air over its title: that row, and two cards with six rows under each other. */
    private static final int FIRST_PAGE = ROW + LESS + 6 * ROW + 2 * CARD + 2 * GAP;

    /** In cards less wide than this the faint buttons have less air, so that the lines beside them need no second one. */
    private static final int NARROW = 1134;

    final float w, h;
    /** The air over the title row, and under it. */
    final int air;

    /** Cards {@code w} units wide, on a screen that is {@code h} high beside its shell. */
    public SettingsRoom(float w, float h) {
        this.w = w;
        this.h = h;
        air = h >= GAP + FIRST_PAGE ? GAP : LESS;
    }

    /** Where the cards of the first page start. It has the most rows, so it is always closer to the title. */
    int firstTop() {
        return air + ROW + LESS;
    }

    /** Where the cards of every other page start. */
    int pageTop() {
        return air + ROW + air;
    }

    /** How high each row is when a page is one card with this many: as high as fits, within limits. */
    int row(int rows) {
        return Math.max(ROW, Math.min(HIGH_ROW, (int) (h - pageTop() - CARD - GAP) / rows));
    }

    /** What is left for something that fills a page. */
    float rest() {
        return h - pageTop() - GAP;
    }

    /** Whether two cards of at least this width stand side by side. */
    public boolean two(int wide) {
        return w >= 2 * wide + GAP;
    }

    /** Whether the faint buttons at the end of a row have less air. */
    public boolean tight() {
        return w < NARROW;
    }

    /**
     * The air under a page that is {@code high} without it, where {@code seen} of it is in sight: less than {@code whole}
     * when it would scroll only for that air. All in the same measure.
     */
    static int foot(int high, int seen, int whole) {
        return high > seen ? whole : Math.min(whole, seen - high);
    }
}
