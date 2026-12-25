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

    @Test public void aTripSplitByDashesOrBarsIsShortenedToo() {
        String maps = "Arrive 10:42 PM - 1 hr 12 min - 128.4 km - via Example Highway";
        assertEquals(maps, trip(maps, 80));
        assertEquals("Arrive 10:42 PM \u00b7 1 hr 12 min", trip(maps, 34));
        assertEquals("Arrive 10:42 PM", trip(maps, 16));
        assertEquals("ETA 09:12", trip("12 min | 8.4 km | ETA 09:12", 10));
        assertEquals("ETA 09:12", trip("12 min \u2013 8.4 km \u2014 ETA 09:12", 10));
    }

    @Test public void aDashInsideAPartDoesNotSplitIt() {
        assertEquals("10:42-10:50", trip("10:42-10:50 - 8.4 km", 12));
    }

    @Test public void aNoticeOfWorkGoingOnIsNotATurn() {
        assertFalse(NotifText.isTurn("progress", true, "Downloading Example Region", "12 of 80 MB"));
        assertFalse(NotifText.isTurn(null, true, "Downloading Example Region", null));
        assertFalse(NotifText.isTurn("service", false, "Example Maps is running", null));
    }

    @Test public void aTurnIsATurnHoweverTheAppLabelsIt() {
        assertTrue(NotifText.isTurn("navigation", false, "Turn left", null));
        assertTrue(NotifText.isTurn("navigation", true, "Turn left", null));
        assertTrue(NotifText.isTurn(null, false, "Turn left", "Example Street"));
        assertTrue(NotifText.isTurn("service", false, "300 m", "Turn left"));
        assertTrue(NotifText.isTurn("service", true, "Turn left", "300 m"));
    }

    @Test public void aTextOfOnlySpacesHasNothingToRead() {
        assertFalse(NotifText.shown(null));
        assertFalse(NotifText.shown(""));
        assertFalse(NotifText.shown(" "));
        assertFalse(NotifText.shown(" \t\n\u00a0\u2003"));
        assertTrue(NotifText.shown(" a "));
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
