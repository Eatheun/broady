package io.github.eatheun.broady;

import android.content.Context;
import android.content.res.Configuration;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Style;

/**
 * The Language page: follow the unit, then every language the app has, each by its own name. The one in use has a tick,
 * and each other one a button. The list may be longer than the screen.
 */
final class LanguagePage extends SettingsPage {
    /** The least width of a card, with room beside a name for more than one button, in units. */
    private static final int CARD = 560;

    LanguagePage(HomeActivity act, SettingsRoom room) {
        super(act, room, R.string.settings_lang_title, 84);
    }

    /** What a language calls itself, or the words for the unit's own choice. */
    static String name(Context c, String tag) {
        return tag.equals(Env.LANG_FOLLOW) ? c.getString(R.string.lang_follow) : name(c, Locale.forLanguageTag(tag));
    }

    /** The language the app is in for this locale: English when it does not have the one asked for. */
    private static String name(Context c, Locale locale) {
        Configuration config = new Configuration();
        config.setLocale(locale);
        return c.createConfigurationContext(config).getString(R.string.language_name);
    }

    @Override Object state() {
        return Env.langPref(act);
    }

    @Override void build() {
        List<Row> rows = new ArrayList<>();
        rows.add(language(Env.LANG_FOLLOW, name(act, Env.unitLocale())));
        for (String tag : Languages.TAGS) rows.add(language(tag, null));
        // Side by side they read across, as the order of the list goes.
        boolean two = room.two(CARD);
        List<Row> first = new ArrayList<>(), second = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) (two && i % 2 == 1 ? second : first).add(rows.get(i));
        if (two) cards(CARD, first.toArray(new Row[0]), second.toArray(new Row[0]));
        else card(first.toArray(new Row[0]));
    }

    private Row language(String tag, String line) {
        return row(name(act, tag), line).end(tag.equals(Env.langPref(act)) ? inUse()
                : button(Button.Kind.PLAIN, R.string.action_use, () -> act.changeLanguage(tag)));
    }

    private View inUse() {
        return new Label(act, style, Label.Kind.QUIET, Style.TEXT, act.getString(R.string.lang_in_use)).ticked();
    }
}
