package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Speed from a GPS fix: only a GPS fix that is still recent and has a speed counts. */
public class GpsSpeedTest {

    @Test public void convertsMetresPerSecondToKmh() {
        assertEquals(36, GpsSpeed.kmh(true, true, 0, 10f));
        assertEquals(4, GpsSpeed.kmh(true, true, 0, 1f));
        assertEquals(100, GpsSpeed.kmh(true, true, 0, 27.77f));
    }

    @Test public void ignoresSpeedBelowTwoKmh() {
        // 1.8 km/h: the head unit is almost still, the speedometer must stay 0.
        assertEquals(0, GpsSpeed.kmh(true, true, 0, 0.5f));
        assertEquals(2, GpsSpeed.kmh(true, true, 0, 0.6f));
    }

    @Test public void ignoresFixWithoutSpeed() {
        assertEquals(GpsSpeed.UNKNOWN, GpsSpeed.kmh(false, true, 0, 10f));
    }

    @Test public void ignoresNonGpsFix() {
        // A network fix may be used for location, but not for the speedometer.
        assertEquals(GpsSpeed.UNKNOWN, GpsSpeed.kmh(true, false, 0, 10f));
    }

    @Test public void ignoresOldFix() {
        // Lost while driving, as in a tunnel: that must not read as standing still.
        assertEquals(GpsSpeed.UNKNOWN, GpsSpeed.kmh(true, true, 4001, 10f));
        assertEquals(GpsSpeed.UNKNOWN, GpsSpeed.kmh(true, true, 60_000, 10f));
    }

    @Test public void acceptsFixExactlyAtTheAgeLimit() {
        assertEquals(36, GpsSpeed.kmh(true, true, 4000, 10f));
    }

    // Search in All Apps is on only while parked() says so.

    @Test public void searchIsOffWhileMoving() {
        assertFalse(GpsSpeed.parked(true, true, 0, 27.77f));
        // Walking pace in a queue is moving too.
        assertFalse(GpsSpeed.parked(true, true, 0, 0.6f));
    }

    @Test public void searchIsOnWhileStandingStill() {
        assertTrue(GpsSpeed.parked(true, true, 0, 0f));
        // The jitter of a car that stands still.
        assertTrue(GpsSpeed.parked(true, true, 4000, 0.5f));
    }

    @Test public void searchIsOffWhileTheSpeedIsUnknown() {
        // A stale fix (a tunnel), a fix from the network or saved before this start, and a fix with no speed.
        assertFalse(GpsSpeed.parked(true, true, 4001, 0f));
        assertFalse(GpsSpeed.parked(true, false, 0, 0f));
        assertFalse(GpsSpeed.parked(false, true, 0, 0f));
    }
}