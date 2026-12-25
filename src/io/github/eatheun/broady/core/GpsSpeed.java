package io.github.eatheun.broady.core;

/**
 * Speed from a GPS fix. Pure rules with no Android so they can be tested; {@link Loc} reads the real fix.
 */
public final class GpsSpeed {
    /** A fix older than this counts as stale. */
    public static final long MAX_AGE_MS = 4000L;

    /** What {@link #kmh} gives when the speed is not known, which must not look like standing still. */
    public static final int UNKNOWN = -1;

    private GpsSpeed() { }

    /** Rounded speed in km/h; {@link #UNKNOWN} when the fix has no speed, is not from GPS, or is stale. */
    public static int kmh(boolean hasSpeed, boolean gps, long ageMs, float metresPerSecond) {
        if (!hasSpeed || !gps || ageMs > MAX_AGE_MS) return UNKNOWN;
        float kmh = metresPerSecond * 3.6f;
        return kmh < 2f ? 0 : Math.round(kmh);
    }

    /**
     * Whether the car is known to stand still: a recent GPS fix with a speed, and that speed reads 0. With no such fix the
     * speed is unknown, as in a tunnel, and the car counts as moving.
     */
    public static boolean parked(boolean hasSpeed, boolean gps, long ageMs, float metresPerSecond) {
        return kmh(hasSpeed, gps, ageMs, metresPerSecond) == 0;
    }
}
