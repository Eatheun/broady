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
    private static final String MAPS = "com.google.android.apps.maps", OSMAND = "net.osmand";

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

    @Test public void aTripSplitByHyphensOrBarsIsShortenedToo() {
        String maps = "Arrive 10:42 PM - 1 hr 12 min - 128.4 km - via Example Highway";
        assertEquals(maps, trip(maps, 80));
        assertEquals("Arrive 10:42 PM \u00b7 1 hr 12 min", trip(maps, 34));
        assertEquals("Arrive 10:42 PM", trip(maps, 16));
        assertEquals("ETA 09:12", trip("12 min | 8.4 km | ETA 09:12", 10));
    }

    /** On the speed card a line never starts with the dot that splits two parts. */
    @Test public void eachPartOfATripCanHaveALineOfItsOwn() {
        assertEquals("12 min\n8.4 km\nETA 09:12", lines("12 min \u00b7 8.4 km \u00b7 ETA 09:12", 3));
        assertEquals("12 min\nETA 09:12", lines("12 min \u00b7 8.4 km \u00b7 ETA 09:12", 2));
        assertEquals("Arrive 10:42 PM", lines("Arrive 10:42 PM - 1 hr 12 min - 128.4 km", 1));
        assertEquals("Arriving at 09:12", lines("Arriving at 09:12", 1));
    }

    @Test public void aRoadNameWithALongDashIsLeftOutWhole() {
        assertEquals("ETA 09:12", trip("ETA 09:12 \u00b7 Example City \u2013 Example Town Highway", 25));
        assertEquals("ETA 09:12", trip("ETA 09:12 \u00b7 Example City \u2014 Example Town Highway", 25));
    }

    @Test public void aHyphenInsideAPartDoesNotSplitIt() {
        assertEquals("10:42-10:50", trip("10:42-10:50 - 8.4 km", 12));
    }

    /** Units from Unicode CLDR 28 (Android 7) and 48, short and narrow. */
    @Test public void aDistanceInAnotherScriptIsADistance() {
        distances("300 м", "1,5 км", "2 ми", "2 миля", "3 мили", "5 миль", "500 фт", "500 фут", "500 фута",
                "500 футов", "5 ярд.", "5 ярда", "5 ярдов");
        distances("300米", "300 米", "1.5公里", "2英里", "500英尺", "5码");
        distances("300 m", "2マイル", "5ヤード");
        distances("300 م", "300 متر", "3 أمتار", "11 مترًا", "1.5 كم", "2 ميل", "3 أميال", "11 ميلاً", "500 قدم",
                "3 أقدام", "11 قدمًا", "5 ياردة", "5 ياردات");
        distances("300 मी", "1.5 किमी", "1.5 कि.मी.", "1.5 कि॰मी॰", "2 मील", "500 फ़ीट", "5 यार्ड", "5गज");
        distances("300 ม.", "300ม.", "1.5 กม.", "2 ไมล์", "500 ฟุต", "5 หลา");
        distances("300 மீ.", "1.5 கி.மீ.", "2 மை.", "500 அடி", "5 கெஜ.");
        distances("500 pi", "500 pé", "500 pés", "1 milha", "2 milhas", "2 dặm");
    }

    @Test public void aDistanceMayHaveOtherDigitsSpacesAndMarks() {
        distances("\u0663\u0660\u0660 م", "\u0661\u066b\u0665 كم", "\u0969\u0966\u0966 मी", "\u0e53\u0e50\u0e50 ม.");
        distances("300\u00a0m", "300\u202fm", "300\u00a0м", "1\u00a0500 м", "1\u202f000 pi");
        distances("\u200f300 م", "\u202b300 م\u202c", "300\u200f م");
    }

    @Test public void whatFollowsTheDistanceMayTouchIt() {
        distances("300米后右转", "300m先、右折", "1.5km先", "300 м, направо", "300 м\u00b7направо");
    }

    @Test public void aTimeIsNotADistance() {
        String[] times = {"5 min", "5min", "5 мин", "5 ч", "5分", "5 分", "5分钟", "5 分钟", "2小时", "2 時間", "5 د", "2 س",
                "5 मि", "5 मि॰", "5 मि.", "2 घं॰", "5 นาที", "2 ชม.", "5 நிமி.", "2 ம.", "2 ம.நே.", "5 phút", "2 giờ",
                "10:42", "10:42 م", "\u0661\u0660:\u0664\u0662 م", "10:42 PM", "5 ม.ค.", "5 мая", "5 mai"};
        for (String s : times) {
            assertFalse(s, NotifText.isDistance(s));
            assertFalse(s, NotifText.isTurn(MAPS, "service", false, "Example", s));
        }
    }

    @Test public void aWordThatStartsAsAUnitIsNotADistance() {
        for (String s : new String[] {"5 минут", "3 мая", "300 метров", "3码头", "5 pièces", "5 मीनार", "5 மீன்", "300 meters"}) {
            assertFalse(s, NotifText.isDistance(s));
        }
    }

    @Test public void aTripInAnotherScriptKeepsTheArrivalTimeAndNotTheDistance() {
        assertEquals("09:12 \u00b7 12 мин", trip("09:12 \u00b7 12 мин \u00b7 128.45 км", 16));
        assertEquals("\u0660\u0669:\u0661\u0662", trip("12 د \u00b7 \u0660\u0669:\u0661\u0662", 6));
    }

    private static void distances(String... all) {
        for (String s : all) {
            assertTrue(s, NotifText.isDistance(s));
            assertTrue(s, NotifText.isTurn(MAPS, "service", true, "Example", s));
        }
    }

    @Test public void aNoticeOfWorkGoingOnIsNotATurn() {
        assertFalse(NotifText.isTurn(MAPS, "progress", true, "Downloading Example Region", "12 of 80 MB"));
        assertFalse(NotifText.isTurn(MAPS, null, true, "Downloading Example Region", null));
        assertFalse(NotifText.isTurn(MAPS, "service", false, "Example Maps is running", null));
    }

    @Test public void aTurnIsATurnHoweverTheAppLabelsIt() {
        assertTrue(NotifText.isTurn(MAPS, "navigation", false, "Turn left", null));
        assertTrue(NotifText.isTurn(MAPS, "navigation", true, "Turn left", null));
        assertTrue(NotifText.isTurn(MAPS, null, false, "Turn left", "Example Street"));
        assertTrue(NotifText.isTurn(MAPS, "service", false, "300 m", "Turn left"));
        assertTrue(NotifText.isTurn(MAPS, "service", true, "Turn left", "300 m"));
    }

    @Test public void anOsmAndNoticeIsATurnOnlyWithADistanceOrTheNavigationCategory() {
        assertFalse(NotifText.isTurn(OSMAND, null, false, "Trip \u2022 0:12:30 \u2022 8.4 km", null));
        assertTrue(NotifText.isTurn(OSMAND, "navigation", false, "Turn left", null));
        assertTrue(NotifText.isTurn(OSMAND, null, false, "300 m \u2022 Turn left", null));
        assertTrue(NotifText.isTurn(OSMAND, null, false, "Turn left", "300 m"));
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

    private static String lines(String text, int room) {
        return NotifText.tripLines(text, t -> t.split("\n").length <= room);
    }

    /** A trip text shown where {@code room} characters fit. */
    private static String trip(String text, int room) {
        return NotifText.trip(text, t -> t.length() <= room);
    }
}
