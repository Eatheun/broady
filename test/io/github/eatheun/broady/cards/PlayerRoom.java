package io.github.eatheun.broady.cards;

/** The room of the texts on a player card, for the tests of every language's words. */
public final class PlayerRoom {
    private PlayerRoom() { }

    /** For a line of its texts, beside the like button where that is in the way. */
    public static float text(float w, float h, float textScale) {
        return new MediaBox(w, h, textScale).textW(true);
    }

    /** For the name of the player, which has its icon before it. */
    public static float name(float w, float h, float textScale) {
        return text(w, h, textScale) - MediaBox.NAME;
    }
}
