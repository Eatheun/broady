package io.github.eatheun.broady.ui;

/**
 * The car-size defaults (F13): the smallest touch target and the smallest text Broady draws, in design units.
 * One unit is one density-independent pixel, so a target or a text that is 76 or 24 units is that many units on
 * every screen, whatever the density.
 *
 * <p>This class has no Android imports, so the rules are unit-tested on their own. {@link HomeSizeCheck} walks
 * Home's view tree and applies them to every clickable view and every text on Home.
 */
public final class CarSizes {
    /** The smallest touch target, in units, in either dimension. */
    public static final float MIN_TARGET = 76f;
    /** The smallest text, in units. */
    public static final float MIN_TEXT = 24f;

    private CarSizes() { }

    /** Whether a clickable view of this size in pixels, at {@code scale} pixels to the unit, reaches the target. */
    public static boolean targetOk(int widthPx, int heightPx, float scale) {
        return units(widthPx, scale) >= MIN_TARGET && units(heightPx, scale) >= MIN_TARGET;
    }

    /** Whether a text drawn at {@code textSizePx} pixels, at {@code scale} pixels to the unit, reaches the text size. */
    public static boolean textOk(float textSizePx, float scale) {
        return units(textSizePx, scale) >= MIN_TEXT;
    }

    /** A length in pixels in design units. */
    public static float units(float px, float scale) {
        return scale > 0f ? px / scale : px;
    }
}
