package io.github.eatheun.broady.ui;

import java.util.function.Predicate;

/** How a text and its box fit each other at a larger text size. Pure rules with no Android, so they are unit-tested. */
public final class TextFit {
    private TextFit() { }

    /**
     * The size for a text of size {@code normal} at a text size setting of {@code scale}: the larger size, held back
     * only as far as needed to be one that {@code fits}, and never under {@code normal}, whether that fits or not.
     */
    public static float size(float normal, float scale, Predicate<Float> fits) {
        float size = normal * scale;
        if (size <= normal || fits.test(size)) return size;
        // Of the quarter steps down to normal, the first that fits, looked for by halves: each test measures the text.
        int over = 0, held = (int) Math.ceil((size - normal) * 4);
        while (held - over > 1) {
            int step = (over + held) / 2;
            if (fits.test(size - step / 4f)) held = step;
            else over = step;
        }
        return Math.max(normal, size - held / 4f);
    }

    /**
     * The box of a text placed {@code h} high once it has room for {@code lines} lines at a text size setting of
     * {@code scale}: {how far its top goes up, its height}. It grows upwards, so the last baseline stays where the
     * layout put it. The ascent, which is negative, and the descent are the font's at the larger size.
     */
    public static float[] grow(float h, float ascent, float descent, int lines, float scale) {
        float need = (descent - ascent) * lines + 1;
        if (need <= h) return new float[] {0, h};
        float lift = (need - descent) * (1 - 1 / scale);
        return new float[] {lift, Math.max(h + lift, need)};
    }
}
