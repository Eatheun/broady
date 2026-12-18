package com.goldendash.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Kecepatan dari fix GPS: hanya fix GPS yang masih baru dan punya kecepatan yang dihitung. */
public class GpsSpeedTest {

    @Test public void convertsMetresPerSecondToKmh() {
        assertEquals(36, GpsSpeed.kmh(true, true, 0, 10f));
        assertEquals(4, GpsSpeed.kmh(true, true, 0, 1f));
        assertEquals(100, GpsSpeed.kmh(true, true, 0, 27.77f));
    }

    @Test public void ignoresSpeedBelowTwoKmh() {
        // 1.8 km/jam: headunit nyaris diam, speedometer harus tetap 0.
        assertEquals(0, GpsSpeed.kmh(true, true, 0, 0.5f));
        assertEquals(2, GpsSpeed.kmh(true, true, 0, 0.6f));
    }

    @Test public void ignoresFixWithoutSpeed() {
        assertEquals(0, GpsSpeed.kmh(false, true, 0, 10f));
    }

    @Test public void ignoresNonGpsFix() {
        // Fix jaringan boleh dipakai untuk lokasi, tapi tidak untuk speedometer.
        assertEquals(0, GpsSpeed.kmh(true, false, 0, 10f));
    }

    @Test public void ignoresOldFix() {
        assertEquals(0, GpsSpeed.kmh(true, true, 4001, 10f));
        assertEquals(0, GpsSpeed.kmh(true, true, 60_000, 10f));
    }

    @Test public void acceptsFixExactlyAtTheAgeLimit() {
        assertEquals(36, GpsSpeed.kmh(true, true, 4000, 10f));
    }
}