package io.github.eatheun.broady.cards;

/**
 * How a tap or a drag on a level bar moves the level: volume and brightness, on the Home slider and in the level
 * dialog. Steps only. A tap moves the level by at most one step, toward the tapped end of the bar, and never jumps
 * to the tapped position; a drag starts from the current level and then follows the finger's movement from where
 * it went down, so pressing the bar never jumps the level either. The minus and plus of the shell, and those a
 * screen reader uses, are the same step ({@link #step}). Pure rules with no Android, so they can be tested; the bars
 * run their effects.
 */
public final class LevelSteps {

    /** One step, before it is made whole levels of the unit: a twentieth of the level, like the Android slider. */
    public static final float STEP = 0.05f;

    private LevelSteps() {
    }

    /**
     * One step on a unit with this many levels above silent or dark: {@link #STEP} in whole levels, and at least one,
     * so that a step always moves the unit and the step back undoes it.
     */
    public static float step(int levels) {
        return Math.max(1, Math.round(STEP * levels)) / (float) levels;
    }

    /** The level held inside 0..1. */
    public static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    /**
     * Whether a press has become a drag: the finger has moved more than {@code slopPx} along the bar from where it
     * went down. Within the slop the press is still a tap, so the small wobble of a tapping finger is not a drag.
     */
    public static boolean isDrag(float downPx, float nowPx, float slopPx) {
        return Math.abs(nowPx - downPx) > slopPx;
    }

    /**
     * The level after a tap at {@code fraction} of the bar, from {@code current}: one {@code step} toward the tapped
     * end when the tap is past the current level, and no change when the tap is on the current level. Never jumps.
     * The fraction is in level terms: 0 at the low end of the bar, 1 at the high end.
     */
    public static float tap(float current, float fraction, float step) {
        float c = clamp(current), f = clamp(fraction);
        if (f > c) return clamp(c + step);
        if (f < c) return clamp(c - step);
        return c;
    }

    /**
     * The level after a tap on a vertical track, from {@code current}: {@code yFraction} is measured down from the
     * top of the track, 0 at the top (the high end) and 1 at the bottom (the low end). One {@code step} toward the
     * tapped end, and never a jump.
     */
    public static float tapVertical(float current, float yFraction, float step) {
        return tap(current, 1f - clamp(yFraction), step);
    }

    /**
     * The level while dragging: the drag started with the level at {@code startLevel}, the finger went down at
     * {@code startFraction} and is now at {@code fraction}. The level follows the finger's movement from where it
     * went down, not the finger's absolute position, so the press itself never moves the level. Fractions are in
     * level terms.
     */
    public static float drag(float startLevel, float startFraction, float fraction) {
        return clamp(clamp(startLevel) + (clamp(fraction) - clamp(startFraction)));
    }

    /**
     * The level while dragging on a vertical track: like {@link #drag}, but the fractions are measured down from
     * the top of the track, 0 at the top (the high end) and 1 at the bottom (the low end).
     */
    public static float dragVertical(float startLevel, float startYFraction, float yFraction) {
        return drag(startLevel, 1f - clamp(startYFraction), 1f - clamp(yFraction));
    }
}
