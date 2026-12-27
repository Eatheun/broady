package io.github.eatheun.broady;

import android.content.Context;
import android.content.res.Configuration;
import android.text.SpannableString;
import android.text.style.LocaleSpan;

import java.util.Arrays;
import java.util.Locale;

import io.github.eatheun.broady.core.AppLanguages;

/** What the languages call themselves. */
final class LanguageNames {
    private LanguageNames() { }

    /** The name of a language to choose, which a screen reader says in that language. */
    static CharSequence of(Context c, String tag) {
        Locale l = Locale.forLanguageTag(tag);
        SpannableString name = new SpannableString(Arrays.asList(Languages.TAGS).contains(tag) ? inApp(c, l)
                : AppLanguages.get(c).name(tag));
        name.setSpan(new LocaleSpan(l), 0, name.length(), 0);
        return name;
    }

    /** The name of the language that the app itself has for this locale: English when it does not have the one asked for. */
    static String inApp(Context c, Locale l) {
        Configuration config = new Configuration();
        config.setLocale(l);
        return c.createConfigurationContext(config).getString(R.string.language_name);
    }
}
