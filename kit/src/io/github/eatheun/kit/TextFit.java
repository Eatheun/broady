package io.github.eatheun.kit;

import java.util.function.DoublePredicate;

/** How text fits its room. */
final class TextFit {
    private TextFit() { }

    /**
     * The size for a line that is {@code wide} pixels at {@code large}, the size asked for: held back as far as it needs
     * to fit in {@code room}, and never under {@code normal}, whether that fits or not.
     */
    static float size(float normal, float large, float wide, float room) {
        return wide <= room ? large : Math.max(normal, Math.min(large, large * room / wide));
    }

    /** The largest size, in steps of a pixel down from {@code large}, that {@code fits}; {@code least} if none does. */
    static float size(float least, float large, DoublePredicate fits) {
        float size = large;
        while (size > least && !fits.test(size)) size--;
        return Math.max(least, size);
    }
}
