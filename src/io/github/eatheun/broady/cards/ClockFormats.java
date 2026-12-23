package io.github.eatheun.broady.cards;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The one clock and date formatter. A {@link SimpleDateFormat} is built once and reused for every tick;
 * it is built again only when the locale, the date pattern or the 24-hour setting changes. The time zone
 * is taken from the default zone on each format, so a zone change needs no rebuild. No Android imports,
 * so the reuse is tested without a device; the date pattern itself, which Android picks from the locale,
 * is supplied by {@link Clock}.
 */
public final class ClockFormats {
    private static Locale locale;
    private static String datePattern;
    private static Boolean h24;
    private static SimpleDateFormat time, date;

    private ClockFormats() { }

    public static synchronized String time(Locale l, boolean is24, Date d) {
        refresh(l, null, is24);
        time.setTimeZone(TimeZone.getDefault());
        return time.format(d);
    }

    public static synchronized String date(String pattern, Locale l, boolean is24, Date d) {
        refresh(l, pattern, is24);
        date.setTimeZone(TimeZone.getDefault());
        return date.format(d);
    }

    private static void refresh(Locale l, String pattern, boolean is24) {
        boolean changed = locale == null || !locale.equals(l) || h24 == null || h24.booleanValue() != is24
                || (pattern != null && !pattern.equals(datePattern));
        if (!changed) return;
        locale = l;
        h24 = Boolean.valueOf(is24);
        if (pattern != null) datePattern = pattern;
        time = new SimpleDateFormat(is24 ? "HH:mm" : "h:mm", l);
        if (datePattern != null) date = new SimpleDateFormat(datePattern, l);
    }
}
