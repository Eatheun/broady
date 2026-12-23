package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.text.format.DateFormat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Ui;

/**
 * Clock and date formatting in the chosen language, with 12 or 24 hours as on the unit itself, and the broadcasts that mark
 * the time as needing a redraw.
 */
public final class Clock {

    private Clock() { }

    public static String time(Context c, Date d) {
        Configuration unit = new Configuration();
        unit.setLocale(Ui.unitLocale());
        boolean h24 = DateFormat.is24HourFormat(c.createConfigurationContext(unit));
        return new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Env.locale(c)).format(d);
    }

    public static String date(Context c, Date d) {
        Locale l = Env.locale(c);
        return new SimpleDateFormat(DateFormat.getBestDateTimePattern(l, "EEEEdMMMM"), l).format(d);
    }

    /** The date with the day and month cut short, for the narrow clock in the shell. */
    public static String shortDate(Context c, Date d) {
        Locale l = Env.locale(c);
        return new SimpleDateFormat(DateFormat.getBestDateTimePattern(l, "EEEdMMM"), l).format(d);
    }

    public static IntentFilter filter() {
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        return f;
    }
}
