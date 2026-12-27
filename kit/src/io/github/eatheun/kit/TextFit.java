package io.github.eatheun.kit;

import java.util.function.DoublePredicate;

/** How text fits its room. */
final class TextFit {
    private TextFit() { }

    /** The largest size, in steps of a pixel down from {@code large}, that {@code fits}; {@code least} if none does. */
    static float size(float least, float large, DoublePredicate fits) {
        float size = large;
        while (size > least && !fits.test(size)) size--;
        return Math.max(least, size);
    }
}
