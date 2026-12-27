package io.github.eatheun.broady;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Settings;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import io.github.eatheun.broady.cards.Shortcuts;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Choice;
import io.github.eatheun.kit.Popup;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Style;
import io.github.eatheun.kit.TickBox;

/** What opens over All Apps: the menu of an app, with the shortcut to give it, and the order and the hidden apps. */
final class AppMenus {
    private final Context c;
    private final Consumer<Boolean> refill;
    private final Consumer<String> say;
    /** The menu of an app, or its list of shortcuts, while it is up, and that app. */
    private Dialog menu;
    private Apps.App menuOf;

    /**
     * @param refill puts the apps on the grid again, as one is hidden, shown or in another place: from the first page or
     *               from the page in sight
     * @param say    shows a short message
     */
    AppMenus(Context c, Consumer<Boolean> refill, Consumer<String> say) {
        this.c = c;
        this.refill = refill;
        this.say = say;
    }

    /** What a long press on an app opens. */
    void open(final Apps.App a) {
        Popup p = new Popup(c, Theme.style, a.label).wide(480)
                .add(Row.title(c, Theme.style, a.label).picture(picture(a), 48));
        show(a, p.rows(Arrays.asList(
                p.row(c.getString(R.string.menu_add_shortcut), ifInstalled(a, () -> addToShortcut(a))),
                p.row(c.getString(R.string.menu_app_info), ifInstalled(a, () -> Env.start(c, new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg(), null))))),
                p.row(c.getString(R.string.menu_hide), ifInstalled(a, () -> {
                    Apps.get(c).setHidden(a, true);
                    refill.accept(false);
                    say.accept(c.getString(R.string.toast_app_hidden, a.label));
                })))));
    }

    /** The installed apps are others: what is open about one that is gone closes. */
    void onAppsChanged() {
        if (menu != null && Apps.get(c).byKey(menuOf.key()) == null) menu.dismiss();
    }

    private Drawable picture(Apps.App a) {
        return a.icon == null ? null : a.icon.drawable(c.getResources());
    }

    private Runnable ifInstalled(Apps.App a, Runnable does) {
        return () -> {
            if (Apps.get(c).installed(a)) does.run();
        };
    }

    /** Show a dialog about {@code a}, which closes when that app is removed. */
    private void show(Apps.App a, Dialog d) {
        menuOf = a;
        menu = d;
        d.setOnDismissListener(x -> {
            if (menu == d) menu = null;
        });
        Dialogs.show(c, d);
    }

    private void addToShortcut(final Apps.App a) {
        String which = c.getString(R.string.replace_which);
        Popup p = new Popup(c, Theme.style, which).add(Row.title(c, Theme.style, which));
        List<Row> slots = new ArrayList<>();
        int[] shown = Shortcuts.shown(c);
        for (int i = 0; i < Shortcuts.N; i++) {
            Apps.App cur = Shortcuts.get(c, i);
            String name = cur != null ? cur.label : c.getString(R.string.shortcut_empty);
            boolean onCard = Arrays.binarySearch(shown, i) >= 0;
            int slot = i;
            slots.add(p.row((i + 1) + ". " + (onCard ? name : c.getString(R.string.shortcut_not_on_card, name)),
                    () -> putInSlot(a, slot)));
        }
        show(a, p.rows(slots));
    }

    private void putInSlot(Apps.App a, int slot) {
        if (!Shortcuts.set(c, slot, a)) return;
        boolean onCard = Arrays.binarySearch(Shortcuts.shown(c), slot) >= 0;
        say.accept(onCard ? c.getString(R.string.toast_added_shortcut, a.label)
                : c.getString(R.string.toast_saved_shortcut, a.label, slot + 1));
    }

    /** The order of the apps, and the way to those that are hidden. */
    void arrange() {
        final SharedPreferences prefs = Apps.get(c).prefs();
        Popup p = new Popup(c, Theme.style, c.getString(R.string.apps_manage));
        p.add(new Choice(c, Theme.style, Style.MID, prefs.getBoolean("byUse", false) ? 1 : 0, i -> p.closeAnd(() -> {
            prefs.edit().putBoolean("byUse", i == 1).apply();
            refill.accept(true);
        }), c.getString(R.string.sort_az), c.getString(R.string.sort_most_used)), 24, 12, 0);
        String hidden = NumberFormat.getInstance(Env.locale(c)).format(Apps.get(c).hiddenApps().size());
        Dialogs.show(c, p.add(new Row(c, Theme.style, c.getString(R.string.hidden_apps), null)
                .opens(hidden, () -> p.closeAnd(this::showHidden))));
    }

    private void showHidden() {
        final List<Apps.App> hidden = Apps.get(c).hiddenApps();
        if (hidden.isEmpty()) {
            say.accept(c.getString(R.string.toast_no_hidden));
            return;
        }
        String untick = c.getString(R.string.untick_to_show);
        List<Row> rows = new ArrayList<>();
        List<Apps.App> show = new ArrayList<>();
        for (Apps.App a : hidden) {
            TickBox hide = new TickBox(c, Theme.style, a.label);
            hide.setChecked(true);
            hide.onChange(on -> {
                if (on) show.remove(a);
                else show.add(a);
            });
            rows.add(new Row(c, Theme.style, a.label, null).picture(picture(a), Style.LOW).toggles(hide));
        }
        Popup p = new Popup(c, Theme.style, untick).add(Row.title(c, Theme.style, untick)).rows(rows)
                .answers(c.getString(R.string.action_cancel), c.getString(R.string.action_save), () -> {
                    for (Apps.App a : show) Apps.get(c).setHidden(a, false);
                    refill.accept(false);
                });
        // Only this list shows the icons of the hidden apps.
        p.setOnDismissListener(d -> Apps.letGoUnused());
        Dialogs.show(c, p);
    }
}
