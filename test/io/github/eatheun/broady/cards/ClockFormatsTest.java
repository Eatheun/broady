package io.github.eatheun.broady.cards;

import org.junit.Test;

import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.function.Supplier;

import static org.junit.Assert.assertEquals;

/**
 * The expected texts are CLDR's names and patterns for 1970-01-01, a Thursday, at midnight UTC: English "Thu" and
 * "January", German "Do." and "Januar", "HH:mm" as 00:00 and "h:mm" as 12:00.
 */
public class ClockFormatsTest {
    private static final Date EPOCH = new Date(0L); // 1970-01-01T00:00:00Z, midnight UTC

    private static <T> T inUtc(Supplier<T> s) {
        TimeZone before = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            return s.get();
        } finally {
            TimeZone.setDefault(before);
        }
    }

    private static String time(Locale l, boolean h24) {
        return inUtc(() -> ClockFormats.time(l, h24, EPOCH));
    }

    private static String date(Locale l) {
        return inUtc(() -> ClockFormats.date("EEE, d MMMM", l, true, EPOCH));
    }

    @Test public void timeUses24HourPatternWhenSet() {
        assertEquals("00:00", time(Locale.US, true));
    }

    @Test public void timeUses12HourPatternWhenNotSet() {
        assertEquals("12:00", time(Locale.US, false));
    }

    @Test public void changing24HourSettingChangesTheTime() {
        assertEquals("00:00", time(Locale.US, true));
        assertEquals("12:00", time(Locale.US, false));
        assertEquals("00:00", time(Locale.US, true));
    }

    @Test public void aLocaleChangeSeenOnlyByTheTimeRebuildsTheDate() {
        assertEquals("Thu, 1 January", date(Locale.US));
        // Only the time is asked for in the new locale; the date formatter must follow it too.
        time(Locale.GERMANY, true);
        assertEquals("Do., 1 Januar", date(Locale.GERMANY));
    }

    @Test public void changingLocaleChangesTheDate() {
        // The same pattern in both locales, back and forth: a formatter left in the old locale gives the old names.
        assertEquals("Thu, 1 January", date(Locale.US));
        assertEquals("Do., 1 Januar", date(Locale.GERMANY));
        assertEquals("Thu, 1 January", date(Locale.US));
    }
}
