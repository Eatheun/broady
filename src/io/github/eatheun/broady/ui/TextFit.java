package io.github.eatheun.broady.ui;

import java.util.function.Predicate;

/** How large a text is shown in a box of a fixed size. A pure rule with no Android, so it is unit-tested. */
public final class TextFit {
    private TextFit() { }

    /**
     * The size for a text of size {@code normal} at a text size setting of {@code scale}: the larger size, held back
     * only as far as needed to be one that {@code fits}, and never under {@code normal}, whether that fits or not.
     */
    public static float size(float normal, float scale, Predicate<Float> fits) {
        float size = normal * scale;
        // A text does not shrink exactly with its size, so it is measured again after every step.
        while (size > normal && !fits.test(size)) size = Math.max(normal, size - 0.25f);
        return size;
    }
}
