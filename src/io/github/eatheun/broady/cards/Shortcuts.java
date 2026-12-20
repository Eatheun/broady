package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.SharedPreferences;

import io.github.eatheun.broady.Sidebar;
import io.github.eatheun.broady.core.Apps;

/**
 * The six shortcuts on home. A slot that was never set uses a matching default app (Maps, Spotify, Phone,
 * Radio, Bluetooth, Settings); "" means it was deliberately left empty.
 */
public final class Shortcuts {
    public static final int N = 6;

    private Shortcuts() { }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("shortcuts", Context.MODE_PRIVATE);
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

    private static Apps.App fallback(Apps apps, int i) {
        Apps.App a;
        switch (i) {
            case 0:
                return apps.find(Sidebar.MAPS);
            case 1:
                return apps.find(Sidebar.MUSIC);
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
