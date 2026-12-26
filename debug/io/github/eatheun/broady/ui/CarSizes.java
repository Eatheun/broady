package io.github.eatheun.broady.ui;

/**
 * The car-size defaults (F13): the smallest touch target and the smallest text Broady draws, in design units.
 * One unit is {@code scale} pixels: the display's density, so one density-independent pixel, unless that would
 * leave the screen less than 1024x600 units, when the unit is smaller ({@link LayoutFile#scale}).
 *
 * <p>A size is judged at the pixels Broady draws it with, not by dividing the pixels back into units: a length of
 * {@code u} units is laid out as {@code Math.round(u * scale)} pixels ({@code Env.px}) and a text size of {@code u}
 * units is set as {@code u * scale} pixels ({@code Ui.pxf}). So a target laid out at 76 units passes on every scale,
 * even one where 76 units rounds down to fewer pixels than 76 times the scale.
 *
 * <p>This class has no Android imports, so the rules are unit-tested on their own. {@link HomeSizeCheck} walks
 * Home's view tree and applies them to every clickable view and every text on Home.
 */
public final class CarSizes {
    /** The smallest touch target, in units, in either dimension. */
    public static final float MIN_TARGET = 76f;
    /** The smallest text, in units. */
    public static final float MIN_TEXT = 24f;
    /** The smallest text that is read while driving, in units: the next turn, the trip and the speed. */
    public static final float MIN_DRIVING = 32f;

    private CarSizes() { }

    /** The fewest pixels a clickable view needs in each dimension at {@code scale} pixels to the unit. */
    public static int minTargetPx(float scale) {
        return Math.round(MIN_TARGET * scale);
    }

    /** The smallest text size in pixels at {@code scale} pixels to the unit. */
    public static float minTextPx(float scale) {
        return MIN_TEXT * scale;
    }

    /** Whether a clickable view of this size in pixels, at {@code scale} pixels to the unit, reaches the target. */
    public static boolean targetOk(int widthPx, int heightPx, float scale) {
        int min = minTargetPx(scale);
        return widthPx >= min && heightPx >= min;
    }

    /** Whether a text drawn at {@code textSizePx} pixels, at {@code scale} pixels to the unit, reaches the text size. */
    public static boolean textOk(float textSizePx, float scale) {
        return textSizePx >= minTextPx(scale);
    }
}
