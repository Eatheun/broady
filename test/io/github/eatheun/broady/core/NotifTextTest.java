package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Navigation notification text rules: a distance is shown large, anything else is not a distance; and a trip text too
 * long for its box loses its other parts before its arrival time.
 */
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
        // Navigation apps often append the rest of the instruction to the same text.
        assertTrue(NotifText.isDistance("300 m then turn right"));
    }

    @Test public void sameTextOrBothMissingIsTheSame() {
        assertTrue(NotifText.same("300 m", "300 m"));
        assertTrue(NotifText.same(null, null));
    }

    @Test public void differentOrOneMissingTextIsNotTheSame() {
        assertFalse(NotifText.same(null, ""));
        assertFalse(NotifText.same("", null));
        assertFalse(NotifText.same("300 m", "300  m"));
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

    @Test public void aTripThatFitsIsShownWhole() {
        assertEquals("12 min \u00b7 8.4 km \u00b7 ETA 09:12", trip("12 min \u00b7 8.4 km \u00b7 ETA 09:12", 27));
    }

    @Test public void aTripThatDoesNotFitKeepsTheArrivalTimeWhereverItIs() {
        assertEquals("12 min \u00b7 ETA 09:12", trip("12 min \u00b7 8.4 km \u00b7 ETA 09:12", 20));
        assertEquals("ETA 09:12", trip("12 min \u00b7 8.4 km \u00b7 ETA 09:12", 10));
        assertEquals("ETA 09:12 \u00b7 12 min", trip("ETA 09:12 \u00b7 12 min \u00b7 8.4 km", 20));
        assertEquals("ETA 09:12", trip("ETA 09:12 \u00b7 12 min \u00b7 8.4 km", 10));
        assertEquals("10:42AM", trip("8.4 km \u2022 12 min \u2022 10:42AM", 10));
        assertEquals("Tiba 09.12", trip("12 mnt \u00b7 8,4 km \u00b7 Tiba 09.12", 10));
    }

    @Test public void aDistanceIsNotAnArrivalTime() {
        assertEquals("12 min", trip("12 min \u00b7 10.25 km", 10));
    }

    @Test public void aTripOfOnePartIsLeftAsItIs() {
        assertEquals("Arriving at 09:12", trip("Arriving at 09:12", 10));
    }

    /** A trip text shown where {@code room} characters fit. */
    private static String trip(String text, int room) {
        return NotifText.trip(text, t -> t.length() <= room);
    }
}
