package com.goldendash.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Aturan teks notifikasi navigasi: jarak ditampilkan besar, selain itu bukan jarak. */
public class NotifTextTest {

    @Test public void acceptsDistanceWithUnit() {
        assertTrue(NotifText.isDistance("300 m"));
        assertTrue(NotifText.isDistance("1.5 km"));
        assertTrue(NotifText.isDistance("12 mi"));
        assertTrue(NotifText.isDistance("500 ft"));
        assertTrue(NotifText.isDistance("2 yd"));
    }

    @Test public void acceptsSpacingAndDecimalForms() {
        assertTrue(NotifText.isDistance("300m"));
        assertTrue(NotifText.isDistance("  300 m  "));
        assertTrue(NotifText.isDistance("3.5 km"));
        assertTrue(NotifText.isDistance("1,5 km"));
        assertTrue(NotifText.isDistance("1.200,5 km"));
    }

    @Test public void acceptsTrailingText() {
        // Aplikasi navigasi sering menempelkan sisa petunjuk di teks yang sama.
        assertTrue(NotifText.isDistance("300 m then turn right"));
    }

    @Test public void rejectsNonDistance() {
        assertFalse(NotifText.isDistance("Turn left"));
        assertFalse(NotifText.isDistance(""));
        assertFalse(NotifText.isDistance("300"));
        assertFalse(NotifText.isDistance(" m"));
        assertFalse(NotifText.isDistance("km"));
        assertFalse(NotifText.isDistance("300 meters"));
        assertFalse(NotifText.isDistance("next exit 300 m away"));
    }
}