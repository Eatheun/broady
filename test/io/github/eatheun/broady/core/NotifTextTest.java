package io.github.eatheun.broady.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Navigation notification text rules: a distance is shown large, anything else is not a distance. */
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

    @Test public void sameTextIsUnchanged() {
        // A navigation app reposts the same instruction every second; the listener must skip it.
        assertTrue(NotifText.same("300 m", "Turn right", "12 min", "300 m", "Turn right", "12 min"));
        assertTrue(NotifText.same(null, null, null, null, null, null));
        assertTrue(NotifText.same("300 m", null, "12 min", "300 m", null, "12 min"));
        assertTrue(NotifText.same("300 m", "300 m"));
        assertTrue(NotifText.same(null, null));
    }

    @Test public void changedTextIsNotUnchanged() {
        assertFalse(NotifText.same("300 m", "Turn right", "12 min", "200 m", "Turn right", "12 min"));
        assertFalse(NotifText.same("300 m", "Turn right", "12 min", "300 m", "Turn left", "12 min"));
        assertFalse(NotifText.same("300 m", "Turn right", "12 min", "300 m", "Turn right", "11 min"));
        assertFalse(NotifText.same("300 m", null, null, "300 m", "Turn right", null));
        assertFalse(NotifText.same(null, ""));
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
}