package io.github.eatheun.broady.cards;

/**
 * The room, as a width and a height, of what the speed and drive cards say without a trip, for the tests of every
 * language's words.
 */
public final class RouteRoom {
    private RouteRoom() { }

    /** On a speed card, for whether there is a route. */
    public static float[] route(float w, float h, float textScale) {
        return idle(w, h, textScale)[0];
    }

    /** For the line under that. */
    public static float[] hint(float w, float h, float textScale) {
        return idle(w, h, textScale)[1];
    }

    private static float[][] idle(float w, float h, float textScale) {
        float[] texts = Dial.texts(w, h, textScale, true);
        return TurnBox.idle(texts[1], texts[2]);
    }

    /** At the foot of a drive card's map. */
    public static float[] foot(float w, float h) {
        float[] map = Dial.map(w, h, true);
        return new float[] {TurnBox.tripW(map[1]), TurnBox.tripH(map[2])};
    }
}
