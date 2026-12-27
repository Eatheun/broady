package io.github.eatheun.broady;

import android.content.Intent;
import android.provider.Settings;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.FirstRun;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.units.Units;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Question;
import io.github.eatheun.kit.Row;

/**
 * The Permissions page: a row for each grant, with a strong button to give one that is missing and a faint one to take
 * back one that is there, and the way to Android's own settings. Android has the last word on all of them ({@link Grants}).
 */
final class PermissionsPage extends SettingsPage {
    private static final int[] GRANTS = {FirstRun.HOME, FirstRun.LOCATION, FirstRun.NOTIFICATIONS, FirstRun.BRIGHTNESS};
    private static final int[] TITLES = {R.string.settings_make_home_title, R.string.settings_location_title,
        R.string.settings_notif_title, R.string.settings_brightness_title};
    private static final int[] LINES = {R.string.settings_make_home_desc, R.string.settings_location_desc,
        R.string.settings_notif_desc, R.string.settings_brightness_desc};
    /** In a card less wide than this the faint buttons have less air, so that the lines beside them need no second one. */
    private static final int NARROW = 1134;

    PermissionsPage(HomeActivity act, SettingsRoom room) {
        super(act, room, R.string.settings_permissions_title, room.row(GRANTS.length + 1));
    }

    @Override Object state() {
        return Grants.now(act);
    }

    @Override void build() {
        int now = Grants.now(act);
        Row[] rows = new Row[GRANTS.length + 1];
        for (int i = 0; i < GRANTS.length; i++) {
            rows[i] = row(TITLES[i], LINES[i]).end(button(GRANTS[i], (now & GRANTS[i]) != 0));
        }
        rows[GRANTS.length] = row(R.string.settings_android_title, R.string.settings_android_desc).end(button(
                Button.Kind.PLAIN, R.string.action_open, () -> Env.start(act, new Intent(Settings.ACTION_SETTINGS))));
        card(rows);
    }

    private Button button(int grant, boolean given) {
        boolean home = grant == FirstRun.HOME;
        if (!given) {
            return button(Button.Kind.MAIN, home ? R.string.action_make_default : R.string.action_allow, () -> ask(grant));
        }
        Button b = button(Button.Kind.FAINT, home ? R.string.status_active : R.string.status_allowed, () -> takeBack(grant));
        return room.w < NARROW ? b.tight() : b;
    }

    private void ask(int grant) {
        if (grant == FirstRun.HOME) Units.get(act).makeDefaultHome(act, act::refreshSettings);
        else if (grant == FirstRun.LOCATION) act.askLocation();
        else Grants.open(act, grant);
    }

    /** The home screen goes back only after a question, as on some units nothing of Android's asks. */
    private void takeBack(int grant) {
        if (grant != FirstRun.HOME) {
            FirstRunCard.givenUp(act, grant);
            Grants.open(act, grant);
            return;
        }
        Dialogs.show(act, new Question(act, style, null, act.getString(R.string.homeswitch_restore_message))
                .answers(act.getString(R.string.action_cancel), act.getString(R.string.action_go_back), () -> {
                    FirstRunCard.givenUp(act, grant);
                    Units.get(act).restoreHome(act, act::refreshSettings);
                }));
    }
}
