package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.text.format.DateFormat;

import java.util.Date;
import java.util.Locale;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Ui;

/**
 * Clock and date formatting in the chosen language, with 12 or 24 hours as on the unit itself, and the broadcasts that mark
 * the time as needing a redraw. The formatters live in {@link ClockFormats} and are rebuilt only when the locale or the
 * 24-hour setting changes; the context that decides the 24-hour setting is cached with the unit locale that made it.
 */
public final class Clock {
    /** The context for the unit's own locale, cached with that locale. */
    private static Locale unitLocale;
    private static Context unitContext;

    private Clock() { }

    public static String time(Context c, Date d) {
        return ClockFormats.time(Env.locale(c), is24Hour(c), d);
    }

    public static String date(Context c, Date d) {
        Locale l = Env.locale(c);
        return ClockFormats.date(DateFormat.getBestDateTimePattern(l, "EEEEdMMMM"), l, is24Hour(c), d);
    }

    /** The 24-hour setting, decided by the unit's own locale. The context is made again only when that locale changes. */
    private static synchronized boolean is24Hour(Context c) {
        Locale unit = Ui.unitLocale();
        if (unitContext == null || !unit.equals(unitLocale)) {
            Configuration config = new Configuration();
            config.setLocale(unit);
            unitLocale = unit;
            unitContext = c.createConfigurationContext(config);
        }
        return DateFormat.is24HourFormat(unitContext);
    }

    /** The date with the day and month cut short, for the narrow clock in the shell. */
    public static String shortDate(Context c, Date d) {
        Locale l = Env.locale(c);
        return ClockFormats.date(DateFormat.getBestDateTimePattern(l, "EEEdMMM"), l, is24Hour(c), d);
    }

    public static IntentFilter filter() {
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        return f;
    }
}
