package io.github.eatheun.broady.core;

/**
 * Sunrise and sunset at a place and date, computed offline from the equations of NOAA's solar calculator (after Jean
 * Meeus, Astronomical Algorithms). They agree with the published times to a minute or two outside the polar regions.
 * Sunrise and sunset are when the top of the sun meets the horizon: its centre is then 0.833 degrees below it, for
 * refraction and the sun's radius. The Auto theme follows them at the last fix. Pure: no Android imports, so the rule
 * is tested without a device.
 *
 * Times are milliseconds since 1970 UTC. "The day" of a time is the solar day whose noon at that longitude is nearest
 * to it, so sunrise comes before that noon and sunset after it, whatever the time zone.
 */
public final class Sun {
    /** No sunrise or sunset that day: the sun stays up all day (midnight sun) or stays down (polar night). */
    public static final long NONE = Long.MIN_VALUE;

    private static final long MINUTE = 60_000L, DAY = 86_400_000L;
    /** Where the sun's centre is at sunrise and sunset, in degrees above the horizon. */
    private static final double HORIZON = -0.833;
    /** Rounds of correcting sunrise or sunset for how the sun moved since noon; three settle well under a minute. */
    private static final int ROUNDS = 3;

    private Sun() { }

    /** Sunrise on the day of {@code t} at that latitude and longitude in degrees, or {@link #NONE}. */
    public static long rise(double lat, double lon, long t) {
        return event(lat, lon, t, -1);
    }

    /** Sunset on the day of {@code t} at that latitude and longitude in degrees, or {@link #NONE}. */
    public static long set(double lat, double lon, long t) {
        return event(lat, lon, t, 1);
    }

    /** Whether the sun is up at {@code t}: from sunrise to sunset, all day in a midnight sun, never in a polar night. */
    public static boolean up(double lat, double lon, long t) {
        long rise = rise(lat, lon, t);
        if (rise == NONE) return cosHourAngle(lat, declination(century(meanNoon(lon, t)))) < 0;
        return t >= rise && t < set(lat, lon, t);
    }

    /**
     * The Auto theme: dark whenever the unit's night mode is on ({@code night}), which some head units set from the
     * headlights. Otherwise dark while the sun is down at the last fix, and with no fix yet, the clock rule: dark from
     * 18:00 to 06:00 by the unit's clock, given as {@code hour}, 0 to 23.
     */
    public static boolean autoDark(boolean night, boolean fix, double lat, double lon, long now, int hour) {
        if (night) return true;
        if (fix) return !up(lat, lon, now);
        return hour >= 18 || hour < 6;
    }

    /** Sunrise ({@code side} -1) or sunset (+1): the hour angle at the horizon before or after the true noon. */
    private static long event(double lat, double lon, long t, int side) {
        long mean = meanNoon(lon, t);
        double atNoon = cosHourAngle(lat, declination(century(mean)));
        if (atNoon >= 1 || atNoon <= -1) return NONE;
        long at = mean;
        for (int i = 0; i < ROUNDS; i++) {
            double c = century(at);
            double cos = Math.max(-1, Math.min(1, cosHourAngle(lat, declination(c))));
            double hourAngle = Math.toDegrees(Math.acos(cos));
            // The sun turns a degree every four minutes; the equation of time moves the true noon off the mean one.
            at = mean + Math.round((side * 4 * hourAngle - equationOfTime(c)) * MINUTE);
        }
        return at;
    }

    /** The mean noon at that longitude on the solar day nearest {@code t}: 12:00 UTC at Greenwich, 4 minutes a degree. */
    private static long meanNoon(double lon, long t) {
        long offset = Math.round((720 - 4 * lon) * MINUTE);
        long day = Math.floorDiv(t - offset + DAY / 2, DAY);
        return day * DAY + offset;
    }

    /** The cosine of the sun's hour angle when its centre is at {@link #HORIZON}; outside -1..1 it never gets there. */
    private static double cosHourAngle(double lat, double declination) {
        // The poles themselves would divide by zero; a hair away from them the answer is the same.
        double phi = Math.toRadians(Math.max(-89.99, Math.min(89.99, lat)));
        return (Math.sin(Math.toRadians(HORIZON)) - Math.sin(phi) * Math.sin(declination))
                / (Math.cos(phi) * Math.cos(declination));
    }

    /** Julian centuries since 1 January 2000 at 12:00 TT, the clock the equations below run on. */
    private static double century(long t) {
        return (t / (double) DAY + 2440587.5 - 2451545.0) / 36525.0;
    }

    /** The sun's geometric mean longitude, in degrees. */
    private static double meanLongitude(double c) {
        return (280.46646 + c * (36000.76983 + c * 0.0003032)) % 360;
    }

    /** The sun's mean anomaly, in degrees. */
    private static double meanAnomaly(double c) {
        return 357.52911 + c * (35999.05029 - 0.0001537 * c);
    }

    /** The eccentricity of the earth's orbit. */
    private static double eccentricity(double c) {
        return 0.016708634 - c * (0.000042037 + 0.0000001267 * c);
    }

    /** The longitude of the moon's ascending node, in radians, for nutation. */
    private static double node(double c) {
        return Math.toRadians(125.04 - 1934.136 * c);
    }

    /** The tilt of the earth's axis, corrected for nutation, in radians. */
    private static double obliquity(double c) {
        double seconds = 21.448 - c * (46.815 + c * (0.00059 - c * 0.001813));
        return Math.toRadians(23 + (26 + seconds / 60) / 60 + 0.00256 * Math.cos(node(c)));
    }

    /** The sun's declination, in radians. */
    private static double declination(double c) {
        double m = Math.toRadians(meanAnomaly(c));
        double centre = Math.sin(m) * (1.914602 - c * (0.004817 + 0.000014 * c))
                + Math.sin(2 * m) * (0.019993 - 0.000101 * c) + Math.sin(3 * m) * 0.000289;
        double apparent = Math.toRadians(meanLongitude(c) + centre - 0.00569 - 0.00478 * Math.sin(node(c)));
        return Math.asin(Math.sin(obliquity(c)) * Math.sin(apparent));
    }

    /** The equation of time, in minutes: how far the true sun runs ahead of the mean sun. */
    private static double equationOfTime(double c) {
        double y = Math.tan(obliquity(c) / 2);
        y *= y;
        double l = Math.toRadians(meanLongitude(c)), m = Math.toRadians(meanAnomaly(c)), e = eccentricity(c);
        double v = y * Math.sin(2 * l) - 2 * e * Math.sin(m) + 4 * e * y * Math.sin(m) * Math.cos(2 * l)
                - 0.5 * y * y * Math.sin(4 * l) - 1.25 * e * e * Math.sin(2 * m);
        return 4 * Math.toDegrees(v);
    }
}
