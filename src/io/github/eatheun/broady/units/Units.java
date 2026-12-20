package io.github.eatheun.broady.units;

import android.content.Context;

/**
 * The unit of the head unit Broady runs on. Picked once per process, because detection reads system properties and
 * each of those starts a process; nothing is read again while the app is idle.
 */
public final class Units {
    private static Unit unit;

    private Units() { }

    /** The unit for this head unit: {@link NwdUnit} when its detection matches, {@link GenericUnit} otherwise. */
    public static Unit get(Context c) {
        if (unit == null) {
            NwdUnit nwd = new NwdUnit();
            unit = nwd.detect(c) ? nwd : new GenericUnit();
        }
        return unit;
    }
}