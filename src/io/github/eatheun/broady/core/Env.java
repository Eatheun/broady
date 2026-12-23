package io.github.eatheun.broady.core;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.Toast;

import java.util.Arrays;
import java.util.Locale;

import io.github.eatheun.broady.Languages;
import io.github.eatheun.broady.R;

/**
 * What every package shares and no view is built for: the scale of the screen, the saved choices from Settings with the
 * interface language among them, and opening another screen or app.
 */
public final class Env {
    /** Pixels per design unit; {@code Ui.init} sets it for the size of the screen. */
    public static float s = 1f;

    /** The language choice: "" follows the unit's own locale, or one of the tags in {@link Languages#TAGS}. */
    public static final String LANG_FOLLOW = "";

    private Env() { }

    public static int px(float u) {
        return Math.round(u * s);
    }

    /**
     * One of Broady's preference files, always through the application context. A context resolves a file's path, which
     * looks at the disk, the first time it is asked for that file; with one context for all of them, the files
     * HomeActivity loads off the main thread at start are never looked up on disk again.
     */
    public static SharedPreferences prefs(Context c, String name) {
        return c.getApplicationContext().getSharedPreferences(name, Context.MODE_PRIVATE);
    }

    /** A saved choice from Settings. A missing or damaged one is the default, so the app always starts. */
    @SuppressWarnings("unchecked")
    public static <T> T saved(Context c, String key, T def) {
        Object v = prefs(c, "ui").getAll().get(key);
        return def.getClass().isInstance(v) ? (T) v : def;
    }

    /** The language the interface uses now: the Settings choice, or the unit's own locale when following it. */
    public static Locale locale(Context c) {
        String lang = langPref(c);
        return lang.equals(LANG_FOLLOW) ? Locale.getDefault() : Locale.forLanguageTag(lang);
    }

    public static void setLangPref(Context c, String lang) {
        prefs(c, "ui").edit().putString("lang", lang).apply();
    }

    /** The language choice. One the app does not have follows the unit. */
    public static String langPref(Context c) {
        String lang = saved(c, "lang", LANG_FOLLOW);
        return Arrays.asList(Languages.TAGS).contains(lang) ? lang : LANG_FOLLOW;
    }

    public static boolean start(Context c, Intent i) {
        try {
            if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (RuntimeException e) {
            Toast.makeText(c, c.getString(R.string.toast_cannot_open), Toast.LENGTH_SHORT).show();
            return false;
        }
    }
}
