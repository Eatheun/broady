package io.github.eatheun.kit;

/** How a line of text fits its room at a larger text size. */
final class TextFit {
    private TextFit() { }

    /**
     * The size for a line that is {@code wide} pixels at {@code large}, the size asked for: held back as far as it needs
     * to fit in {@code room}, and never under {@code normal}, whether that fits or not.
     */
    static float size(float normal, float large, float wide, float room) {
        return wide <= room ? large : Math.max(normal, Math.min(large, large * room / wide));
    }
}
