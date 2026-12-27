package io.github.eatheun.broady;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import io.github.eatheun.broady.core.AppLanguages;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.LanguageRow;
import io.github.eatheun.broady.core.LanguageShelf;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Question;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Style;

/**
 * The Language page: follow the unit, then the languages in the app and those to download ({@link LanguageShelf}), each by
 * its own name. A row says what its language is doing and has at its end what can be done with it ({@link LanguageRow}).
 * When that changes only this row is made again. The list may be longer than the screen.
 */
final class LanguagePage extends SettingsPage {
    /** The least width of a card, with room beside a name for more than one button, in units. */
    private static final int CARD = 600;

    private final LanguageShelf shelf = AppLanguages.get(act);
    private final Map<String, Row> rows = new HashMap<>();
    /** The language named under the choice to follow the unit. */
    private String followed;

    LanguagePage(HomeActivity act, SettingsRoom room) {
        super(act, room, R.string.settings_lang_title, 84);
    }

    /** What the first page says: the language Broady is in by its own name, or the words for the unit's own choice. */
    static String inUse(Context c) {
        return c.getString(Env.langPref(c).equals(Env.LANG_FOLLOW) ? R.string.lang_follow : R.string.language_name);
    }

    @Override Object state() {
        return Arrays.asList(Env.langPref(act), shelf.tags());
    }

    @Override void build() {
        List<String> tags = new ArrayList<>();
        tags.add(Env.LANG_FOLLOW);
        tags.addAll(Arrays.asList(Languages.TAGS));
        tags.addAll(shelf.tags());
        rows.clear();
        // Side by side they read across, as the order of the list goes.
        boolean two = room.two(CARD);
        List<Row> first = new ArrayList<>(), second = new ArrayList<>();
        for (int i = 0; i < tags.size(); i++) (two && i % 2 == 1 ? second : first).add(language(tags.get(i)));
        if (two) cards(CARD, first.toArray(new Row[0]), second.toArray(new Row[0]));
        else card(first.toArray(new Row[0]));
    }

    @Override void changed(String tag) {
        again(tag);
        if (!Objects.equals(followed, shelf.followed())) again(Env.LANG_FOLLOW);
    }

    /** Make the row of this language again, in its place. */
    private void again(String tag) {
        Row old = rows.get(tag);
        if (old == null) return;
        ViewGroup card = (ViewGroup) old.getParent();
        int at = card.indexOfChild(old);
        card.removeViewAt(at);
        card.addView(language(tag), at, old.getLayoutParams());
    }

    private Row language(String tag) {
        LanguageRow now = shelf.row(tag);
        CharSequence name = tag.equals(Env.LANG_FOLLOW) ? act.getString(R.string.lang_follow) : LanguageNames.of(act, tag);
        Row r = row(name, tag.equals(Env.LANG_FOLLOW) ? followed() : line(now.line));
        for (LanguageRow.End e : now.ends) r.end(end(e, tag, name));
        rows.put(tag, r);
        return r;
    }

    private CharSequence line(LanguageRow.Line line) {
        switch (line) {
            case LOADING: return act.getString(R.string.lang_loading);
            case FAILED: return act.getString(R.string.lang_failed);
            case UPDATE: return act.getString(R.string.lang_update);
            default: return null;
        }
    }

    private View end(LanguageRow.End end, String tag, CharSequence name) {
        switch (end) {
            case IN_USE: return says(R.string.lang_in_use).ticked();
            case CHOSEN: return says(R.string.lang_chosen);
            case REMOVE: return remove(tag, name);
            case USE: return button(Button.Kind.PLAIN, R.string.action_use, () -> shelf.use(tag));
            default: return button(Button.Kind.PLAIN, end == LanguageRow.End.DOWNLOAD ? R.string.action_download
                    : end == LanguageRow.End.UPDATE ? R.string.action_update : R.string.action_try_again,
                    () -> shelf.download(tag));
        }
    }

    private Label says(int words) {
        return new Label(act, style, Label.Kind.QUIET, Style.TEXT, act.getString(words));
    }

    private View remove(String tag, CharSequence name) {
        Button b = Button.icon(act, style, Button.Kind.BARE, act.getDrawable(R.drawable.ic_trash),
                act.getString(R.string.action_remove)).quiet();
        b.setOnClickListener(v -> Dialogs.show(act, new Question(act, style, null,
                act.getString(R.string.lang_remove_ask, name)).answers(act.getString(R.string.action_cancel),
                act.getString(R.string.action_remove), () -> shelf.remove(tag))));
        return b;
    }

    /** The language Broady is in when it follows the unit. */
    private CharSequence followed() {
        followed = shelf.followed();
        return followed == null ? LanguageNames.inApp(act, Env.unitLocale()) : LanguageNames.of(act, followed);
    }
}
