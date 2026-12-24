package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.SharedPreferences;

import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Prefs;

/**
 * The six saved shortcuts; the Shortcuts card shows as many of them as fit ({@link #shown}). A slot that was never
 * set uses a matching default app (Maps, Spotify, Phone, Radio, Bluetooth, Settings); "" means it was deliberately
 * left empty.
 */
public final class Shortcuts {
    public static final int N = 6;

    private Shortcuts() { }

    public static SharedPreferences prefs(Context c) {
        return Prefs.get(c, "shortcuts");
    }

    public static Apps.App get(Context c, int i) {
        Apps apps = Apps.get(c);
        String k = prefs(c).getString("s" + i, null);
        if (k != null) return k.isEmpty() ? null : apps.byKey(k);
        return fallback(apps, i);
    }

    public static void set(Context c, int i, Apps.App a) {
        prefs(c).edit().putString("s" + i, a == null ? "" : a.key()).apply();
    }

    /** The slots the Shortcuts card shows, ascending ({@link ShortcutSlots#shown}). Nothing saved is changed. */
    public static int[] shown(Context c) {
        return ShortcutSlots.shown(holds(c));
    }

    /** The slots of the shell's first {@code n} favourites ({@link ShortcutSlots#favourites}). Nothing saved is changed. */
    public static int[] favourites(Context c, int n) {
        return ShortcutSlots.favourites(holds(c), n);
    }

    /** What each slot holds, as {@link ShortcutSlots} names it. */
    private static int[] holds(Context c) {
        int[] holds = new int[N];
        for (int i = 0; i < N; i++) {
            holds[i] = get(c, i) == null ? ShortcutSlots.EMPTY
                    : prefs(c).contains("s" + i) ? ShortcutSlots.SAVED : ShortcutSlots.DEFAULT;
        }
        return holds;
    }

    private static Apps.App fallback(Apps apps, int i) {
        Apps.App a;
        switch (i) {
            case 0:
                return apps.find(Apps.MAPS);
            case 1:
                return apps.find(Apps.MUSIC);
            case 2:
                a = apps.findLabel("telepon", "phone", "dialer", "panggilan");
                return a != null ? a : apps.find("com.android.dialer", "com.google.android.dialer");
            case 3:
                return apps.findLabel("radio", "fm");
            case 4:
                return apps.findLabel("bluetooth", "bt");
            case 5:
                return apps.find("com.android.settings");
            default:
                return null;
        }
    }
}
