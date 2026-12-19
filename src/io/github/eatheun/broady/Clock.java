package io.github.eatheun.broady;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.text.format.DateFormat;

import java.text.SimpleDateFormat;
import java.util.Date;

/** Clock and date formatting in the chosen language, and the broadcasts that mark the time as needing a redraw. */
final class Clock {

    private Clock() { }

    static String time(Context c, Date d) {
        return new SimpleDateFormat(DateFormat.is24HourFormat(c) ? "HH:mm" : "h:mm", Ui.locale(c)).format(d);
    }

    static String date(Context c, Date d) {
        return new SimpleDateFormat("EEEE, d MMMM", Ui.locale(c)).format(d);
    }

    static IntentFilter filter() {
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        return f;
    }
}
