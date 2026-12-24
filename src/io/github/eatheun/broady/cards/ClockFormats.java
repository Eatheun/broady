package io.github.eatheun.broady.cards;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * The one clock and date formatter. A {@link SimpleDateFormat} is built once and reused for every tick: one for the
 * time and one for each date pattern, so the long date of the clock card and the short one of the shell clock, shown
 * at the same time, each keep theirs. They are built again only when the locale or the 24-hour setting changes. The
 * time zone is taken from the default zone on each format, so a zone change needs no rebuild. No Android imports, so
 * the reuse is tested without a device; the date patterns themselves, which Android picks from the locale, are
 * supplied by {@link Clock}.
 */
public final class ClockFormats {
    private static Locale locale;
    private static Boolean h24;
    private static SimpleDateFormat time;
    private static final Map<String, SimpleDateFormat> dates = new HashMap<String, SimpleDateFormat>();

    private ClockFormats() { }

    public static synchronized String time(Locale l, boolean is24, Date d) {
        refresh(l, is24);
        time.setTimeZone(TimeZone.getDefault());
        return time.format(d);
    }

    public static synchronized String date(String pattern, Locale l, boolean is24, Date d) {
        SimpleDateFormat f = dateFormat(pattern, l, is24);
        f.setTimeZone(TimeZone.getDefault());
        return f.format(d);
    }

    /** The formatter {@link #date} uses for {@code pattern} in this locale and 24-hour setting. */
    static synchronized SimpleDateFormat dateFormat(String pattern, Locale l, boolean is24) {
        refresh(l, is24);
        SimpleDateFormat f = dates.get(pattern);
        if (f == null) {
            f = new SimpleDateFormat(pattern, l);
            dates.put(pattern, f);
        }
        return f;
    }

    private static void refresh(Locale l, boolean is24) {
        if (locale != null && locale.equals(l) && h24 != null && h24.booleanValue() == is24) return;
        locale = l;
        h24 = Boolean.valueOf(is24);
        time = new SimpleDateFormat(is24 ? "HH:mm" : "h:mm", l);
        dates.clear();
    }
}
