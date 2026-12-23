package io.github.eatheun.broady.cards;

import org.junit.Test;

import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

public class ClockFormatsTest {
    private static final Date NOON = new Date(0L); // 1970-01-01T00:00:00Z

    private static String time(Locale l, boolean h24) {
        TimeZone before = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            return ClockFormats.time(l, h24, NOON);
        } finally {
            TimeZone.setDefault(before);
        }
    }

    @Test public void timeUses24HourPatternWhenSet() {
        assertEquals("00:00", time(Locale.US, true));
    }

    @Test public void timeUses12HourPatternWhenNotSet() {
        assertEquals("12:00", time(Locale.US, false));
    }

    @Test public void changing24HourSettingChangesTheTime() {
        assertNotEquals(time(Locale.US, true), time(Locale.US, false));
    }

    @Test public void aLocaleChangeSeenOnlyByTheTimeRebuildsTheDate() {
        TimeZone before = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            assertEquals("Thu, 1 January", ClockFormats.date("EEE, d MMMM", Locale.US, true, NOON));
            // Only the time is asked for in the new locale; the date formatter must follow it too.
            ClockFormats.time(Locale.GERMANY, true, NOON);
            assertEquals("Do., 1 Januar", ClockFormats.date("EEE, d MMMM", Locale.GERMANY, true, NOON));
        } finally {
            TimeZone.setDefault(before);
        }
    }

    @Test public void changingLocaleChangesTheDate() {
        TimeZone before = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            String en = ClockFormats.date("EEE, d MMMM", Locale.US, true, NOON);
            String de = ClockFormats.date("EEE, d. MMMM", Locale.GERMANY, true, NOON);
            assertNotEquals(en, de);
            // Repeating the same locale and setting keeps the same formatter and the same text.
            assertEquals(de, ClockFormats.date("EEE, d. MMMM", Locale.GERMANY, true, NOON));
            assertEquals(en, ClockFormats.date("EEE, d MMMM", Locale.US, true, NOON));
        } finally {
            TimeZone.setDefault(before);
        }
    }
}
