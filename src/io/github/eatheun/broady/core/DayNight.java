package io.github.eatheun.broady.core;

import android.content.Context;
import android.content.res.Configuration;
import android.location.Location;
import android.util.Log;

import java.util.Calendar;

/** Whether the look is the one of the day or of the night. */
public final class DayNight {
    /** The choices of Theme in Settings. */
    public static final String LIGHT = "light", DARK = "dark", AUTO = "auto";

    /** The last Auto answer and what decided it, so the log has a line only when either changes. */
    private static String autoWhy;

    private DayNight() { }

    /**
     * Whether it should be the night look now. Auto is dark whenever Android's night mode is on (Configuration.uiMode),
     * which some head units set from the headlights. Otherwise it is dark while the sun is down at the last fix
     * ({@link Sun}), and from 18:00 to 06:00 by the unit's clock until there is a fix. Each time the Auto answer or
     * what decided it changes, it goes to the log, without the position.
     */
    public static boolean dark(Context c) {
        String t = Choices.theme(c);
        if (!AUTO.equals(t)) {
            autoWhy = null;
            return DARK.equals(t);
        }
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        Location l = Loc.get(c).last();
        boolean fix = l != null;
        boolean d = Sun.autoDark(night, fix, fix ? l.getLatitude() : 0, fix ? l.getLongitude() : 0,
                System.currentTimeMillis(), Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
        String why = (d ? "dark" : "light") + (night ? ", from the unit's night mode"
                : fix ? ", from the sun at the last fix" : ", from the clock: no fix yet");
        if (!why.equals(autoWhy)) {
            autoWhy = why;
            Log.i("Broady", "auto theme: " + why);
        }
        return d;
    }
}
