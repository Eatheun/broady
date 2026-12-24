package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.NumberFormat;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Prefs;

/** What outlives a game: its record, and the game that was left half way with the number it showed. */
public final class Scores {
    /** The preference file; HomeActivity loads it off the main thread. */
    public static final String PREFS = "arcade";

    private final Context c;
    private final SharedPreferences prefs;

    Scores(Context c) {
        this.c = c;
        prefs = Prefs.get(c, PREFS);
    }

    int record(String id) {
        return prefs.getInt(id + ".record", 0);
    }

    void record(String id, int n) {
        prefs.edit().putInt(id + ".record", n).apply();
    }

    /** The text of the game that waits, or null. */
    String kept(String id) {
        return prefs.getString(id + ".kept", null);
    }

    /** The number the game that waits showed. */
    int value(String id) {
        return prefs.getInt(id + ".value", 0);
    }

    /** Keep a game to carry on with, or none when {@code text} is null. */
    void keep(String id, String text, int value) {
        prefs.edit().putString(id + ".kept", text).putInt(id + ".value", value).apply();
    }

    /** A number as the chosen language writes it. */
    String number(int n) {
        return NumberFormat.getIntegerInstance(Env.locale(c)).format(n);
    }
}
