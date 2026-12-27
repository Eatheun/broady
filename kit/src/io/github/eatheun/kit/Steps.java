package io.github.eatheun.kit;

/**
 * How a tap or a drag on a level bar moves the level. A tap moves it by one step at most, toward the tapped end, and
 * never jumps to the tapped place; a drag starts from the level at the press and follows how far the finger moved, so
 * pressing the bar never jumps the level either. A plus, a minus and a screen reader move it by the same step. Pure rules
 * with no Android, so they can be tested.
 */
public final class Steps {
    /** One step, before it is made whole levels of what is moved: a twentieth, as on Android's own slider. */
    public static final float STEP = 0.05f;

    private Steps() { }

    /**
     * One step of something with this many levels above none: {@link #STEP} in whole levels, and at least one, so that a
     * step always moves it and the step back undoes it.
     */
    public static float step(int levels) {
        return Math.max(1, Math.round(STEP * levels)) / (float) levels;
    }

    /** The level held inside 0 to 1. */
    public static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    /**
     * Where on a bar a finger is, 0 at the low end and 1 at the high end. The ends are where the middle of the thumb
     * stops, so a dragged thumb stays under the finger; outside them this goes on below 0 and above 1.
     *
     * @param along how far the finger is from the low end of the bar, {@code length}, in pixels
     * @param thumb what the thumb takes of that length
     */
    public static float place(float along, float length, float thumb) {
        return (along - thumb / 2) / Math.max(1f, length - thumb);
    }

    /**
     * How much of a bar is filled at a level, from its low end, in pixels. The thumb stands inside the end of the fill, so
     * the fill is never shorter than {@code least}: what the thumb takes now, which can be more than it takes at rest.
     *
     * @param thumb what the thumb takes of the {@code length} at rest
     */
    static int filled(float level, int length, int thumb, int least) {
        return Math.max(least, thumb + Math.round((length - thumb) * level));
    }

    /**
     * Whether a press has become a drag: the finger moved more than {@code slop} along the bar from where it went down.
     * Within that it is still a tap, so the small wobble of a tapping finger is not a drag.
     */
    public static boolean isDrag(float down, float now, float slop) {
        return Math.abs(now - down) > slop;
    }

    /** The level after a tap at {@code place}: one {@code step} toward it, and no change right on the level. */
    public static float tap(float level, float place, float step) {
        float from = clamp(level), at = clamp(place);
        return at == from ? from : clamp(at > from ? from + step : from - step);
    }

    /** The level while dragging, from what it was when the finger was at {@code from} to where the finger is now. */
    public static float drag(float level, float from, float now) {
        return clamp(clamp(level) + now - from);
    }
}
