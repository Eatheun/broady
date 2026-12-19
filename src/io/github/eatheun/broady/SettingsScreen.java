package io.github.eatheun.broady;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/** The Settings screen: the permissions the home features need, with their status. */
final class SettingsScreen extends FrameLayout {
    private static final String[] THEMES = {Ui.LIGHT, Ui.DARK, Ui.AUTO};

    private static final float ROW_H = 66, BTN_Y = 8, BTN_H = 50;

    private final HomeActivity act;
    private final TextView launcherBtn, locBtn, notifBtn, brightBtn;
    private final TextView[] themeBtns = new TextView[THEMES.length];
    private final TextView[] sideBtns = new TextView[2];
    private final TextView[] speedBtns = new TextView[2];

    SettingsScreen(HomeActivity a) {
        super(a);
        act = a;
        String[] themeNames = {a.getString(R.string.theme_light), a.getString(R.string.theme_dark),
            a.getString(R.string.theme_auto)};
        String[] sideNames = {a.getString(R.string.side_left), a.getString(R.string.side_right)};
        String[] speedNames = {a.getString(R.string.speed_show), a.getString(R.string.speed_hide)};
        TextView title = Ui.add(this, Ui.text(a, 48, Ui.bold, Ui.TEXT), 140, 30, 600, 60);
        title.setText(a.getString(R.string.settings_title));

        float y = 96, step = 74;
        FrameLayout theme = rowBox(y, a.getString(R.string.settings_theme_title),
                a.getString(R.string.settings_theme_desc), 700);
        for (int i = 0; i < THEMES.length; i++) {
            final String t = THEMES[i];
            themeBtns[i] = choice(theme, i, 3, themeNames[i], v -> act.changeTheme(t));
        }
        FrameLayout side = rowBox(y += step, a.getString(R.string.settings_menu_pos_title),
                a.getString(R.string.settings_menu_pos_desc), 700);
        for (int i = 0; i < 2; i++) {
            final boolean right = i == 1;
            sideBtns[i] = choice(side, i, 2, sideNames[i], v -> act.changeSidebar(right));
        }
        FrameLayout speed = rowBox(y += step, a.getString(R.string.settings_speedo_title),
                a.getString(R.string.settings_speedo_desc), 700);
        for (int i = 0; i < 2; i++) {
            final boolean show = i == 0;
            speedBtns[i] = choice(speed, i, 2, speedNames[i], v -> act.changeSpeed(show));
        }
        launcherBtn = row(y += step, a.getString(R.string.settings_make_home_title),
                a.getString(R.string.settings_make_home_desc),
                v -> {
                    if (HomeSwitch.isDefault(act)) HomeSwitch.restore(act, this::refresh);
                    else HomeSwitch.makeDefault(act, this::refresh);
                });
        locBtn = row(y += step, a.getString(R.string.settings_location_title),
                a.getString(R.string.settings_location_desc), v -> act.askLocation());
        notifBtn = row(y += step, a.getString(R.string.settings_notif_title),
                a.getString(R.string.settings_notif_desc),
                v -> Ui.start(act, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        brightBtn = row(y += step, a.getString(R.string.settings_brightness_title),
                a.getString(R.string.settings_brightness_desc),
                v -> Ui.start(act, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + act.getPackageName()))));
        TextView sys = row(y += step, a.getString(R.string.settings_android_title),
                a.getString(R.string.settings_android_desc),
                v -> Ui.start(act, new Intent(Settings.ACTION_SETTINGS)));
        state(sys, false, "", a.getString(R.string.action_open));

        TextView ver = Ui.add(this, Ui.text(a, 15, Ui.regular, Ui.TEXT3), 140, 692, 600, 20);
        ver.setText(a.getString(R.string.app_name) + " " + version());
        refresh();
    }

    private FrameLayout rowBox(float y, String title, String desc, float descW) {
        Context c = getContext();
        FrameLayout r = Ui.add(this, new FrameLayout(c), 128, y, 1128, ROW_H);
        r.setBackground(Ui.card());
        TextView t = Ui.add(r, Ui.text(c, 21, Ui.medium, Ui.TEXT), 28, 7, 700, 28);
        t.setText(title);
        TextView d = Ui.add(r, Ui.text(c, 16, Ui.regular, Ui.TEXT2), 28, 37, descW, 22);
        d.setText(desc);
        return r;
    }

    /** The i-th choice button out of n, right-aligned in the row (the same total width as a single action button, about 352). */
    private TextView choice(FrameLayout row, int i, int n, String label, View.OnClickListener click) {
        float w = n == 2 ? 172 : 112, gap = 8, start = 1100 - n * w - (n - 1) * gap;
        TextView b = Ui.add(row, Ui.text(getContext(), 18, Ui.medium, Ui.TEXT), start + i * (w + gap), BTN_Y, w, BTN_H);
        b.setGravity(Gravity.CENTER);
        b.setText(label);
        Ui.pressable(b, 26);
        b.setOnClickListener(click);
        return b;
    }

    private TextView row(float y, String title, String desc, View.OnClickListener click) {
        FrameLayout r = rowBox(y, title, desc, 850);
        TextView b = Ui.add(r, Ui.text(getContext(), 18, Ui.medium, Ui.WHITE), 900, BTN_Y, 200, BTN_H);
        b.setGravity(Gravity.CENTER);
        Ui.pressable(b, 26);
        b.setOnClickListener(click);
        return b;
    }

    private static void state(TextView b, boolean ok, String on, String off) {
        b.setText(ok ? on : off);
        b.setBackground(ok ? Ui.field(26) : Ui.accent(26));
        b.setTextColor(ok ? Ui.TEXT2 : Ui.WHITE);
    }

    void refresh() {
        String cur = Ui.themePref(act);
        for (int i = 0; i < THEMES.length; i++) {
            boolean on = THEMES[i].equals(cur);
            themeBtns[i].setBackground(on ? Ui.accent(26) : Ui.field(26));
            themeBtns[i].setTextColor(on ? Ui.WHITE : Ui.TEXT2);
        }
        boolean right = Ui.sidebarRight(act);
        for (int i = 0; i < 2; i++) {
            boolean on = (i == 1) == right;
            sideBtns[i].setBackground(on ? Ui.accent(26) : Ui.field(26));
            sideBtns[i].setTextColor(on ? Ui.WHITE : Ui.TEXT2);
        }
        boolean show = Ui.showSpeed(act);
        for (int i = 0; i < 2; i++) {
            boolean on = (i == 0) == show;
            speedBtns[i].setBackground(on ? Ui.accent(26) : Ui.field(26));
            speedBtns[i].setTextColor(on ? Ui.WHITE : Ui.TEXT2);
        }
        state(launcherBtn, HomeSwitch.isDefault(act), act.getString(R.string.status_active), act.getString(R.string.action_make_default));
        state(locBtn, Loc.allowed(act), act.getString(R.string.status_allowed), act.getString(R.string.action_allow));
        state(notifBtn, Media.allowed(act), act.getString(R.string.status_allowed), act.getString(R.string.action_open));
        state(brightBtn, Settings.System.canWrite(act), act.getString(R.string.status_allowed), act.getString(R.string.action_allow));
    }

    private String version() {
        try {
            return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
