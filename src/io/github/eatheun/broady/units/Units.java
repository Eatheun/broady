package io.github.eatheun.broady.units;

import android.content.Context;

import io.github.eatheun.broady.R;

/**
 * The unit of the head unit Broady runs on. Picked once per process, because detection reads system properties and
 * each of those starts a process; nothing is read again while the app is idle.
 */
public final class Units {
    private static Unit unit;
    /** Which detection fact picked the unit, as a string resource, for the unit report. */
    private static int whyRes = R.string.report_why_generic;

    private Units() { }

    /** The unit for this head unit: {@link NwdUnit} when its detection matches, {@link GenericUnit} otherwise. */
    public static synchronized Unit get(Context c) {
        if (unit == null) {
            NwdUnit nwd = new NwdUnit();
            boolean isNwd = nwd.detect(c);
            whyRes = isNwd ? nwd.whyRes() : R.string.report_why_generic;
            unit = isNwd ? nwd : new GenericUnit();
        }
        return unit;
    }

    /** Why the unit was picked, in the unit's own words, for the unit report. */
    public static String why(Context c) {
        get(c);
        return c.getString(whyRes);
    }
}