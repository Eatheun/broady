package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.NumberFormat;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Prefs;

/** What outlives a game: its record, and the game that was left half way with the number it showed. */
public final class Scores implements Session.Store {
    /** The preference file; HomeActivity loads it off the main thread. */
    public static final String PREFS = "arcade";

    private final SharedPreferences prefs;
    private final NumberFormat numbers;

    Scores(Context c) {
        prefs = Prefs.get(c, PREFS);
        numbers = NumberFormat.getIntegerInstance(Env.locale(c));
    }

    @Override public int record(String id) {
        return prefs.getInt(id + ".record", 0);
    }

    @Override public void record(String id, int n) {
        prefs.edit().putInt(id + ".record", n).apply();
    }

    @Override public String kept(String id) {
        return prefs.getString(id + ".kept", null);
    }

    /** The number the game that waits showed. */
    int value(String id) {
        return prefs.getInt(id + ".value", 0);
    }

    @Override public void keep(String id, String text, int value) {
        prefs.edit().putString(id + ".kept", text).putInt(id + ".value", value).apply();
    }

    /** A number as the chosen language writes it. */
    String number(int n) {
        return numbers.format(n);
    }
}
