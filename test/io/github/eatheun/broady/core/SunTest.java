package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.Instant;

import org.junit.Test;

/**
 * Sunrise and sunset at given places and dates, and the Auto theme's rule. The expected times are the US Naval
 * Observatory's (aa.usno.navy.mil, "Sun and Moon rise/set for one day", time zone 0), which it gives to the minute; the
 * computed ones must be within two minutes of them.
 */
public class SunTest {
    private static final long MINUTE = 60_000L, TOLERANCE = 2 * MINUTE;

    // Public city centres only.
    private static final double LONDON_LAT = 51.5074, LONDON_LON = -0.1278;
    private static final double SYDNEY_LAT = -33.8688, SYDNEY_LON = 151.2093;
    private static final double LA_LAT = 34.0522, LA_LON = -118.2437;
    private static final double JAKARTA_LAT = -6.2088, JAKARTA_LON = 106.8456;
    private static final double REYKJAVIK_LAT = 64.1466, REYKJAVIK_LON = -21.9426;
    private static final double TROMSO_LAT = 69.6492, TROMSO_LON = 18.9553;

    private static long at(String utc) {
        return Instant.parse(utc).toEpochMilli();
    }

    private static void near(String expected, long actual) {
        long want = at(expected);
        assertTrue("expected " + expected + " but was " + Instant.ofEpochMilli(actual),
                Math.abs(actual - want) <= TOLERANCE);
    }

    @Test public void londonInSummer() {
        long day = at("2025-06-21T12:00:00Z");
        near("2025-06-21T03:43:00Z", Sun.rise(LONDON_LAT, LONDON_LON, day));
        near("2025-06-21T20:22:00Z", Sun.set(LONDON_LAT, LONDON_LON, day));
    }

    @Test public void londonInWinter() {
        long day = at("2025-12-21T12:00:00Z");
        near("2025-12-21T08:04:00Z", Sun.rise(LONDON_LAT, LONDON_LON, day));
        near("2025-12-21T15:54:00Z", Sun.set(LONDON_LAT, LONDON_LON, day));
    }

    @Test public void anyTimeOfTheDayGivesThatDay() {
        for (String t : new String[] {"2025-12-21T00:30:00Z", "2025-12-21T08:00:00Z", "2025-12-21T23:30:00Z"}) {
            near("2025-12-21T08:04:00Z", Sun.rise(LONDON_LAT, LONDON_LON, at(t)));
            near("2025-12-21T15:54:00Z", Sun.set(LONDON_LAT, LONDON_LON, at(t)));
        }
    }

    @Test public void sydneyInSummerRisesTheUtcDayBefore() {
        // 21 December in Sydney runs from 05:41 to 20:06 local time (UTC+11).
        long day = at("2025-12-21T02:00:00Z");
        near("2025-12-20T18:41:00Z", Sun.rise(SYDNEY_LAT, SYDNEY_LON, day));
        near("2025-12-21T09:06:00Z", Sun.set(SYDNEY_LAT, SYDNEY_LON, day));
    }

    @Test public void losAngelesSetsTheUtcDayAfter() {
        // 21 June in Los Angeles runs from 05:42 to 20:08 local time (UTC-7).
        long day = at("2025-06-21T20:00:00Z");
        near("2025-06-21T12:42:00Z", Sun.rise(LA_LAT, LA_LON, day));
        near("2025-06-22T03:08:00Z", Sun.set(LA_LAT, LA_LON, day));
    }

    @Test public void jakartaNearTheEquator() {
        // 20 March in Jakarta runs from 05:57 to 18:03 local time (UTC+7).
        long day = at("2025-03-20T05:00:00Z");
        near("2025-03-19T22:57:00Z", Sun.rise(JAKARTA_LAT, JAKARTA_LON, day));
        near("2025-03-20T11:03:00Z", Sun.set(JAKARTA_LAT, JAKARTA_LON, day));
    }

    @Test public void reykjavikSetsAfterUtcMidnightInSummer() {
        long day = at("2025-06-21T13:30:00Z");
        near("2025-06-21T02:55:00Z", Sun.rise(REYKJAVIK_LAT, REYKJAVIK_LON, day));
        near("2025-06-22T00:04:00Z", Sun.set(REYKJAVIK_LAT, REYKJAVIK_LON, day));
    }

    @Test public void midnightSunHasNoSunriseOrSunset() {
        long day = at("2025-06-21T10:46:00Z");
        assertEquals(Sun.NONE, Sun.rise(TROMSO_LAT, TROMSO_LON, day));
        assertEquals(Sun.NONE, Sun.set(TROMSO_LAT, TROMSO_LON, day));
        assertTrue(Sun.up(TROMSO_LAT, TROMSO_LON, day));
        assertTrue("up at the lowest point, local midnight", Sun.up(TROMSO_LAT, TROMSO_LON, at("2025-06-21T22:46:00Z")));
    }

    @Test public void polarNightHasNoSunriseOrSunset() {
        long noon = at("2025-12-21T10:46:00Z");
        assertEquals(Sun.NONE, Sun.rise(TROMSO_LAT, TROMSO_LON, noon));
        assertEquals(Sun.NONE, Sun.set(TROMSO_LAT, TROMSO_LON, noon));
        assertFalse("down even at noon", Sun.up(TROMSO_LAT, TROMSO_LON, noon));
    }

    @Test public void upFromSunriseToSunset() {
        long day = at("2025-12-21T12:00:00Z");
        long rise = Sun.rise(LONDON_LAT, LONDON_LON, day), set = Sun.set(LONDON_LAT, LONDON_LON, day);
        assertFalse(Sun.up(LONDON_LAT, LONDON_LON, rise - MINUTE));
        assertTrue(Sun.up(LONDON_LAT, LONDON_LON, rise));
        assertTrue(Sun.up(LONDON_LAT, LONDON_LON, day));
        assertTrue(Sun.up(LONDON_LAT, LONDON_LON, set - MINUTE));
        assertFalse(Sun.up(LONDON_LAT, LONDON_LON, set));
        assertFalse(Sun.up(LONDON_LAT, LONDON_LON, at("2025-12-21T00:00:00Z")));
        assertFalse(Sun.up(LONDON_LAT, LONDON_LON, at("2025-12-21T23:59:00Z")));
    }

    @Test public void autoIsDarkOnAWinterAfternoonTheClockCallsDay() {
        // 17:00 in London on 21 December: the sun set at 15:54, the clock rule would still say day.
        assertTrue(Sun.autoDark(false, true, LONDON_LAT, LONDON_LON, at("2025-12-21T17:00:00Z"), 17));
        assertFalse(Sun.autoDark(false, false, 0, 0, at("2025-12-21T17:00:00Z"), 17));
    }

    @Test public void autoIsLightOnASummerEveningTheClockCallsNight() {
        // 19:00 in London on 21 June (18:00 UTC): the sun sets at 21:22 local time, the clock rule would say night.
        assertFalse(Sun.autoDark(false, true, LONDON_LAT, LONDON_LON, at("2025-06-21T18:00:00Z"), 19));
        assertTrue(Sun.autoDark(false, false, 0, 0, at("2025-06-21T18:00:00Z"), 19));
    }

    @Test public void withoutAFixTheClockRuleIsTheFallback() {
        long now = at("2025-06-21T12:00:00Z");
        assertTrue(Sun.autoDark(false, false, 0, 0, now, 18));
        assertTrue(Sun.autoDark(false, false, 0, 0, now, 23));
        assertTrue(Sun.autoDark(false, false, 0, 0, now, 0));
        assertTrue(Sun.autoDark(false, false, 0, 0, now, 5));
        assertFalse(Sun.autoDark(false, false, 0, 0, now, 6));
        assertFalse(Sun.autoDark(false, false, 0, 0, now, 12));
        assertFalse(Sun.autoDark(false, false, 0, 0, now, 17));
    }

    @Test public void theUnitsNightModeIsDarkEvenAtNoon() {
        // 12:00 UTC on 21 June is near solar noon in London (the sun is up from 03:43 to 20:22 UTC), and 12:00 is day
        // by the clock: only the night mode, set in a tunnel by the headlights on some units, can make Auto dark.
        long noon = at("2025-06-21T12:00:00Z");
        assertTrue(Sun.autoDark(true, true, LONDON_LAT, LONDON_LON, noon, 13));
        assertTrue(Sun.autoDark(true, false, 0, 0, noon, 12));
        assertFalse(Sun.autoDark(false, true, LONDON_LAT, LONDON_LON, noon, 13));
        assertFalse(Sun.autoDark(false, false, 0, 0, noon, 12));
    }
}
