package io.github.eatheun.broady.core;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.text.TextUtils;
import android.view.View;

import java.util.Arrays;
import java.util.Locale;

import io.github.eatheun.broady.Languages;
import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.Stage;

/**
 * What every package shares and no view is built for: the scale of the screen, reading a saved choice, the language of
 * the interface and the unit's own, and opening another screen or app.
 */
public final class Env {
    /** Pixels per design unit; {@code Stage.init} sets it for the size of the screen. */
    public static float s = 1f;

    /** The language choice: "" follows the unit's own locale, or one of the tags in {@link Languages#TAGS}. */
    public static final String LANG_FOLLOW = "";

    private Env() { }

    public static int px(float u) {
        return Math.round(u * s);
    }

    /** Pixels that are not rounded, for what is drawn on a canvas and for text. */
    public static float pxf(float u) {
        return u * s;
    }

    /** A saved choice from Settings. A missing or damaged one is the default, so the app always starts. */
    @SuppressWarnings("unchecked")
    public static <T> T saved(Context c, String key, T def) {
        Object v = Prefs.get(c, "ui").getAll().get(key);
        return def.getClass().isInstance(v) ? (T) v : def;
    }

    /** The language the interface uses now: the Settings choice, or the unit's own locale when following it. */
    public static Locale locale(Context c) {
        String lang = langPref(c);
        return lang.equals(LANG_FOLLOW) ? Locale.getDefault() : Locale.forLanguageTag(lang);
    }

    /** The unit's own system locale, which the interface language never changes. */
    public static Locale unitLocale() {
        return Resources.getSystem().getConfiguration().getLocales().get(0);
    }

    /** True when the chosen language reads right-to-left, so the layout mirrors. */
    public static boolean rtl(Context c) {
        return TextUtils.getLayoutDirectionFromLocale(locale(c)) == View.LAYOUT_DIRECTION_RTL;
    }

    public static void setLangPref(Context c, String lang) {
        Prefs.get(c, "ui").edit().putString("lang", lang).apply();
    }

    /** The language choice. One the app does not have follows the unit. */
    public static String langPref(Context c) {
        String lang = saved(c, "lang", LANG_FOLLOW);
        return Arrays.asList(Languages.TAGS).contains(lang) ? lang : LANG_FOLLOW;
    }

    /** Open the first of these that this unit has and lets Broady open, or say that none can be opened. */
    public static boolean start(Context c, Intent... ways) {
        for (Intent i : ways) {
            try {
                if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
                return true;
            } catch (RuntimeException e) {
                // Not on this unit: the next one.
            }
        }
        Messages.say(c, c.getString(R.string.toast_cannot_open));
        return false;
    }
}
