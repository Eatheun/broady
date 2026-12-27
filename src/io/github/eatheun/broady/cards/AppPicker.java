package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.function.Consumer;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Picker;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Style;

/** The apps to pick a shortcut from. */
final class AppPicker {
    private AppPicker() { }

    /**
     * @param name what a screen reader says for it
     * @param now  the app the shortcut has, which can be cleared, or null
     * @param pick told the picked app, or null for none
     */
    static void show(Context c, String name, Apps.App now, Consumer<Apps.App> pick) {
        Picker<Apps.App> p = new Picker<>(c, Theme.style, name, new ArrayList<>(Apps.get(c).visible()), a -> a.label,
                a -> icon(c, a), pick);
        if (now != null) {
            Button clear = Button.words(c, Theme.style, Button.Kind.PLAIN, c.getString(R.string.action_clear))
                .drawn(Style.LOW);
            clear.setOnClickListener(v -> p.closeAnd(() -> pick.accept(null)));
            p.add(Row.title(c, Theme.style, now.label).picture(icon(c, now), 48).end(clear));
        }
        p.setOnDismissListener(d -> Apps.letGoUnused());
        Dialogs.show(c, p);
    }

    private static Drawable icon(Context c, Apps.App a) {
        return a.icon == null ? null : a.icon.drawable(c.getResources());
    }
}
