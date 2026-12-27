package io.github.eatheun.broady.cards;

/**
 * Where things are on a player card of a size, in units. A wide card has the cover at its start, as high as the card, and
 * everything else beside it. Any other has the cover and the texts on top, then the progress, then the controls. A low one
 * leaves out the player's state and the times. A pure rule with no Android, so it is unit-tested.
 */
final class MediaBox {
    /** The free edge inside the card, the gap between things, and the least gap over and under the progress. */
    static final float EDGE = 16, GAP = 16, LEAST = 4;
    /** The icon of the player, and where its name starts beside it; and the height of the progress. */
    static final float ICON = 24, NAME = 32, LINE = 8;
    /** The height of a button, and its least width. */
    static final float KEY = 76;
    /** From this height a card shows everything, and from this one the cover has more room. */
    private static final float FULL_H = 260, HIGH = 300;
    /** Narrower than this, the like button stands beside the controls and not in the corner. */
    private static final float SLIM = 360;
    /** The height of a line of text at the normal text size. */
    private static final float TEXT_LINE = 29;

    /** Whether it shows the player's state and the times too, and how many lines of text that makes. */
    final boolean full;
    final int lines;
    /** The cover is a square, {@link #EDGE} from the start. */
    final float cover, coverY;
    /** The start and the top of the texts, and the height of a line. */
    final float textX, textY, line;
    /** The start, the width and the middle of the progress and its times, and the top of the controls. */
    final float barX, barW, barY, keysY;
    final float likeX, likeY;
    private final float w;
    private final boolean slim, side;

    MediaBox(float w, float h, float textScale) {
        this.w = w;
        full = h >= FULL_H;
        lines = full ? 4 : 3;
        slim = w < SLIM;
        // The cover leaves the controls their room.
        side = w > Math.max(2 * h, h + 2 * EDGE + 3 * KEY);
        keysY = h - EDGE - KEY;
        cover = side ? h - 2 * EDGE : h > HIGH ? Math.min(h - 172, 168) : full ? 88 : 84;
        textX = EDGE + cover + (side ? 24 : GAP);
        line = Math.min(TEXT_LINE * textScale, (keysY - EDGE - LINE - 2 * LEAST) / lines);
        float words = lines * line, top = side ? words : Math.max(cover, words);
        textY = EDGE + (top - words) / 2;
        coverY = side ? EDGE : EDGE + (top - cover) / 2;
        barX = side ? textX : EDGE;
        barW = w - EDGE - barX;
        barY = (EDGE + top + keysY) / 2;
        likeX = slim ? w - 8 - KEY : w - 4 - KEY;
        likeY = slim ? keysY : side ? 4 : 8;
    }

    /** The width of the texts, which end at the like button when that is in their corner. */
    float textW(boolean like) {
        return (like && !slim ? likeX : w - EDGE) - textX;
    }

    /** Where the controls start, and how wide they are: beside a like button that is in their line, they stand close. */
    float keysX(boolean like) {
        return like && slim ? 8 : barX + keysIn();
    }

    float keysW(boolean like) {
        return like && slim ? likeX - 8 : barW - 2 * keysIn();
    }

    private float keysIn() {
        return side ? 0 : w > 380 ? 40 : 20;
    }
}
