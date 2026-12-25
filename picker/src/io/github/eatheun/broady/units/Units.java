package io.github.eatheun.broady.units;

import android.content.Context;

import io.github.eatheun.broady.R;

/**
 * The unit of the head unit Broady runs on. Picked once per process, because detection reads system properties and
 * each of those starts a process; the properties are read once on a background thread ({@link HomeSwitch#preload})
 * and cached, so nothing is forked on the main thread or read again while the app is idle. HomeActivity's start
 * thread picks the unit before Home is built, waiting briefly for the properties, so the main thread never waits for
 * them. A unit picked before the properties are in is not kept, so the next call picks again with them.
 */
public final class Units {
    private static Unit unit;
    /** Which detection fact picked the unit, as a string resource, for the unit report. */
    private static int whyRes = R.string.report_why_generic;

    private Units() { }

    /** The unit for this head unit: {@link NwdUnit} when its detection matches, {@link GenericUnit} otherwise. */
    public static Unit get(Context c) {
        synchronized (Units.class) {
            if (unit != null) return unit;
        }
        boolean propsIn = HomeSwitch.awaitProps();
        synchronized (Units.class) {
            if (unit != null) return unit;
            NwdUnit nwd = new NwdUnit();
            boolean isNwd = nwd.detect(c);
            Unit picked = isNwd ? nwd : new GenericUnit();
            if (!propsIn) return picked;
            whyRes = isNwd ? nwd.whyRes() : R.string.report_why_generic;
            unit = picked;
            return unit;
        }
    }

    /** Why the unit was picked, in the unit's own words, for the unit report. */
    public static String why(Context c) {
        get(c);
        return c.getString(whyRes);
    }
}