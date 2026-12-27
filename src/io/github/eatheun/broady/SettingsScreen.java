package io.github.eatheun.broady;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.DayNight;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.FirstRun;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.broady.units.LocalAdb;
import io.github.eatheun.broady.units.Unit;
import io.github.eatheun.broady.units.UnitInfo;
import io.github.eatheun.broady.units.Units;
import io.github.eatheun.kit.Popup;
import io.github.eatheun.kit.Row;

/**
 * The Settings screen: the everyday rows in two columns, the Advanced switch as the last of them, all on one screen
 * without scrolling. An everyday row is a card with a title and its buttons; a row across the screen has a one-line
 * description too.
 *
 * <p>The rows behind Advanced - custom cards, the arcade, developer mode, USB debugging and the unit report - are built
 * only while it is on, and then the screen scrolls. The Custom cards row, which ends recovery mode, is up without the
 * switch too while that mode is on, and all of it still fits on one screen. The Permissions row opens a page of its own
 * in the same place, with a row for each grant, the Layout row one with the pick of a Home layout and, for one with its
 * shell down the side, the menu position, and the Colours row one with the pick of a palette. The activity builds this
 * screen again for another page and when the switch changes.
 */
final class SettingsScreen extends ScrollView {
    /** What the screen shows ({@code HomeActivity.page}): its rows, or one of its pages. */
    static final int ROWS = 0, PERMISSIONS = 1, LAYOUT = 2, COLOURS = 3;
    private static final String[] THEMES = {DayNight.LIGHT, DayNight.DARK, DayNight.AUTO};
    private static final String[] TEXT_SIZES = {"normal", "large"};

    /**
     * A row is higher than its buttons, so its edge shows whole above and below them.
     */
    private static final float BTN_Y = 3, BTN_H = 76, ROW_H = BTN_H + 2 * BTN_Y, GAP = 8, TOP = 84, END = 6,
            PAD = 28, LANG_W = 240, SWITCH_W = 120, SPEED_W = 100;
    /** Where the button back of a page is, and where the page starts under it. The rows have no such button. */
    private static final float BACK_Y = 4, PAGE_TOP = BACK_Y + BTN_H + 2 * GAP;
    /**
     * The everyday rows in a column. A last line has Colours and the Advanced switch side by side, so nine rows stand
     * before that switch, the most Settings shows (ci/check_settings.py).
     */
    private static final int LINES = 4;

    /** The rows run from {@code edge} to the gap at the far edge, and their buttons end {@code PAD} in from the end. */
    private final float edge, rowW, end;
    /** From one row to the next. */
    private final float step;

    private final HomeActivity act;
    /** The scroll position to start at, in design units. */
    private final float startAt;
    private final FrameLayout content;
    /** The buttons of the rows; those of a page or of Advanced rows that are not up are null. */
    private TextView langBtn, permBtn, launcherBtn, locBtn, notifBtn, brightBtn, usbBtn, usbDescView;
    private TextView[] themeBtns, sideBtns, speedBtns, textSizeBtns, contrastBtns, motionBtns, advancedBtns, customBtns,
            arcadeBtns, devBtns;

    /**
     * Settings on a screen {@code w} wide, with its rows from {@code edge} to {@code far} short of the far edge, placed
     * by the activity clear of the shell: the page the activity has up, else the settings themselves.
     */
    SettingsScreen(HomeActivity a, float startAt, float w, float edge, float far) {
        super(a);
        act = a;
        this.startAt = startAt;
        this.edge = edge;
        rowW = w - far - edge;
        end = rowW - PAD;
        // The row that recovery mode adds must fit without scrolling too, in the 605 units a shell leaves at 1024x600.
        step = ROW_H + (CustomCards.recoveryOn(a) && !Choices.advanced(a) ? GAP / 2 : GAP);
        content = new FrameLayout(a);
        content.setClipChildren(false);
        float h = a.page == PERMISSIONS ? permissions() : a.page == LAYOUT ? layout() : a.page == COLOURS ? colours()
                : settings();
        addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Env.px(h)));
        // With nothing to scroll no bar is seen, but Android would still draw the page anew for each step of its fading.
        setVerticalScrollBarEnabled(Env.px(h) > Env.px(a.settingsHeight()));
        refresh();
    }

    /** The version, the everyday rows, the Advanced switch and the rows under it; returns their height. */
    private float settings() {
        title(R.string.settings_title);
        TextView ver = Stage.add(content, Words.text(act, 24, Words.regular, Theme.INK_2),
                edge + rowW - 12 - 300, 34, 300, 32);
        ver.setGravity(Stage.rtl ? Gravity.LEFT : Gravity.RIGHT);
        ver.setText(act.getString(R.string.app_name) + " " + version());
        String[] onOff = {act.getString(R.string.toggle_on), act.getString(R.string.toggle_off)};
        int i = 0;
        themeBtns = choices(everyday(i++, R.string.settings_theme_title, 3, SWITCH_W), SWITCH_W, new String[] {
            act.getString(R.string.theme_light), act.getString(R.string.theme_dark), act.getString(R.string.theme_auto)},
                k -> act.changeTheme(THEMES[k]));
        LayoutFile used = act.layoutUsed();
        value(choices(everyday(i++, R.string.settings_layout_title, 1, LANG_W), LANG_W, new String[] {
            used == null ? "" : used.title(Look.used())}, k -> act.showPage(LAYOUT))[0]);
        speedBtns = choices(everyday(i++, R.string.settings_speedo_title, 3, SPEED_W), SPEED_W, new String[] {
            act.getString(R.string.unit_kmh), act.getString(R.string.unit_mph), act.getString(R.string.toggle_off)},
                k -> act.changeSpeed(k < 2, k == 0));
        textSizeBtns = choices(everyday(i++, R.string.settings_textsize_title, 2, SWITCH_W), SWITCH_W, new String[] {
            act.getString(R.string.text_normal), act.getString(R.string.text_large)},
                k -> act.changeTextSize(TEXT_SIZES[k]));
        contrastBtns = choices(everyday(i++, R.string.settings_contrast_title, 2, SWITCH_W), SWITCH_W, onOff,
                k -> act.changeContrast(k == 0));
        motionBtns = choices(everyday(i++, R.string.settings_motion_title, 2, SWITCH_W), SWITCH_W, onOff,
                k -> act.changeMotion(k == 0));
        langBtn = choices(everyday(i++, R.string.settings_lang_title, 1, LANG_W), LANG_W,
                new String[] {languageName(Env.langPref(act))}, k -> pickLanguage())[0];
        value(langBtn);
        permBtn = choices(everyday(i++, R.string.settings_permissions_title, 1, 200), 200,
                new String[] {act.getString(R.string.action_open)}, k -> act.showPage(PERMISSIONS))[0];
        value(choices(everyday(i++, R.string.settings_colours_title, 1, LANG_W), LANG_W, new String[] {
            PalettePicker.title(act, Look.palettePicked(act))}, k -> act.showPage(COLOURS))[0]);
        advancedBtns = choices(everyday(i++, R.string.settings_advanced_title, 2, SWITCH_W), SWITCH_W, onOff,
                k -> act.changeAdvanced(k == 0));

        float y = TOP + LINES * step;
        boolean advanced = Choices.advanced(act);
        if (advanced || CustomCards.recoveryOn(act)) customCards(y += step, onOff);
        else {
            // What the switch above would bring, where the first of its rows would be.
            TextView d = Stage.add(content, Words.text(act, 24, Words.regular, Theme.INK_2),
                    edge + PAD, y + step, end - PAD, 32);
            d.setGravity(Stage.rtl ? Gravity.LEFT : Gravity.RIGHT);
            Words.textIn(d, act.getString(R.string.settings_advanced_desc), 24, end - PAD);
        }
        if (advanced) y = advanced(y, onOff);
        return y + ROW_H + END;
    }

    /** The Custom cards row, which is Off while recovery mode is on; its buttons switch that mode. */
    private void customCards(float y, String[] onOff) {
        customBtns = choices(rowBox(y, R.string.settings_custom_cards_title, R.string.settings_custom_cards_desc,
                2 * SWITCH_W + GAP), SWITCH_W, onOff, k -> {
                    if (CustomCards.recoveryOn(act) == (k == 1)) return;
                    CustomCards.setRecovery(act, k == 1);
                    act.customFilesSwitched();
                });
        // A long press turns every custom file off and restarts, so a crashing card cannot lock the user out.
        for (TextView b : customBtns) {
            b.setOnLongClickListener(v -> {
                CustomCards.setRecovery(act, true);
                Messages.sayLonger(act, act.getString(R.string.toast_custom_cards_off));
                act.recreate();
                return true;
            });
        }
    }

    /** The other rows behind the Advanced switch, under the row at {@code y}; returns where the last one is. */
    private float advanced(float y, String[] onOff) {
        arcadeBtns = choices(rowBox(y += step, R.string.settings_arcade_title, R.string.settings_arcade_desc,
                2 * SWITCH_W + GAP), SWITCH_W, onOff, k -> act.changeArcade(k == 0));
        devBtns = choices(rowBox(y += step, R.string.settings_devmode_title, R.string.settings_devmode_desc,
                2 * SWITCH_W + GAP), SWITCH_W, onOff, k -> {
                    CustomCards.setDeveloperMode(k == 0);
                    refresh();
                });
        // USB debugging: the description itself warns while it is on, because system commands need it and
        // leaving it on leaves the unit open to anyone on the same network.
        FrameLayout usb = rowBox(y += step, R.string.settings_usb_title, R.string.settings_usb_desc, 200);
        usbDescView = (TextView) usb.getChildAt(1);
        usbBtn = button(usb, 0, 200, "", v -> Env.start(act, new Intent(Settings.ACTION_SETTINGS)));
        value(usbBtn);
        labelledRow(y += step, R.string.settings_report_title, R.string.settings_report_desc,
                R.string.action_copy_unit_report, v -> copyUnitReport());
        return y;
    }

    /** The Permissions page: a row for each grant, with its status, and Android's own settings; returns its height. */
    private float permissions() {
        page(R.string.settings_permissions_title);
        float y = PAGE_TOP;
        launcherBtn = row(y, R.string.settings_make_home_title, R.string.settings_make_home_desc,
                v -> {
                    Unit u = Units.get(act);
                    if (u.isDefaultHome(act)) {
                        FirstRunCard.givenUp(act, FirstRun.HOME);
                        u.restoreHome(act, act::refreshSettings);
                    } else u.makeDefaultHome(act, act::refreshSettings);
                });
        locBtn = row(y += step, R.string.settings_location_title, R.string.settings_location_desc,
                v -> act.askLocation());
        notifBtn = row(y += step, R.string.settings_notif_title, R.string.settings_notif_desc,
                v -> {
                    if (Media.allowed(act)) FirstRunCard.givenUp(act, FirstRun.NOTIFICATIONS);
                    Env.start(act, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                });
        brightBtn = row(y += step, R.string.settings_brightness_title, R.string.settings_brightness_desc,
                v -> Env.start(act, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + act.getPackageName()))));
        value(button(rowBox(y += step, R.string.settings_android_title, R.string.settings_android_desc, 200), 0, 200,
                act.getString(R.string.action_open), v -> Env.start(act, new Intent(Settings.ACTION_SETTINGS))));
        return y + ROW_H + END;
    }

    /**
     * The Layout page: the layouts to pick from with previews, and, when the one in use has its shell down the side, the
     * side of it; returns its height.
     */
    private float layout() {
        float around = LayoutPicker.AROUND, tileW = LayoutPicker.tileWidth(rowW, 3), h = LayoutPicker.height(tileW);
        Stage.add(content, act.layoutPicker(tileW), edge - around, PAGE_TOP - around, rowW + 2 * around, h);
        page(R.string.settings_layout_title);
        float y = PAGE_TOP + h - 2 * around + 2 * GAP;
        LayoutFile used = act.layoutUsed();
        if (used == null || used.format != LayoutFile.GRID || !LayoutFile.START.equals(used.shell.id)) return y;
        sideBtns = choices(rowBox(y, R.string.settings_menu_pos_title, R.string.settings_menu_pos_desc,
                2 * SWITCH_W + GAP), SWITCH_W, new String[] {act.getString(R.string.side_left),
                    act.getString(R.string.side_right)}, k -> act.changeShellSide(k == 1));
        return y + ROW_H + END;
    }

    /** The Colours page: the palettes to pick from, all in sight; returns its height. */
    private float colours() {
        page(R.string.settings_colours_title);
        float h = act.settingsHeight() - PAGE_TOP - END;
        Stage.add(content, new PalettePicker(act, rowW, h), edge, PAGE_TOP, rowW, h);
        return PAGE_TOP + h + END;
    }

    /** The title of a page, and the button back to the rows. */
    private void page(int text) {
        title(text);
        TextView back = Stage.add(content, Words.text(act, 24, Words.medium, Theme.INK), edge + end - 200, BACK_Y, 200,
                BTN_H);
        back.setGravity(Gravity.CENTER);
        Words.textIn(back, act.getString(R.string.action_go_back), 24, 200 - 16);
        back.setBackground(Shapes.card(26));
        Shapes.pressable(back, 26);
        back.setOnClickListener(v -> act.showPage(ROWS));
    }

    /** A plain button, which shows the choice made and opens the others, or does something: not in the accent colour. */
    private static void value(TextView b) {
        b.setBackground(Shapes.quiet(26));
        b.setTextColor(Theme.INK);
    }

    private void title(int text) {
        TextView t = Stage.add(content, Words.text(act, 48, Words.bold, Theme.INK), edge + 12, 12, 600, 60);
        t.setText(act.getString(text));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        boolean first = !isLaidOut();
        super.onLayout(changed, l, t, r, b);
        if (first) scrollTo(0, Env.px(startAt));
    }

    /** The scroll position in design units. */
    float position() {
        return isLaidOut() ? getScrollY() / Env.s : startAt;
    }

    /** The list of languages: follow the unit, then every language the app has, each by its own name. */
    private void pickLanguage() {
        Popup list = new Popup(act, Theme.style, act.getString(R.string.settings_lang_title));
        List<Row> rows = new ArrayList<>();
        rows.add(language(list, Env.LANG_FOLLOW));
        for (String tag : Languages.TAGS) rows.add(language(list, tag));
        Dialogs.show(act, list.rows(rows));
    }

    private Row language(Popup list, String tag) {
        return new Row(act, Theme.style, languageName(tag), null).option(tag.equals(Env.langPref(act)),
                () -> list.closeAnd(() -> act.changeLanguage(tag)));
    }

    private String languageName(String tag) {
        if (tag.equals(Env.LANG_FOLLOW)) return act.getString(R.string.lang_follow);
        Configuration config = new Configuration();
        config.setLocale(Locale.forLanguageTag(tag));
        return act.createConfigurationContext(config).getString(R.string.language_name);
    }

    /**
     * The i-th everyday row, down the start column, then down the end one, and then along the last line: its title,
     * with room at the end for {@code n} buttons {@code w} units wide.
     */
    private FrameLayout everyday(int i, int title, int n, float w) {
        float colW = (rowW - GAP) / 2, titleW = colW - 2 * PAD - n * (w + GAP) - 4;
        boolean last = i >= 2 * LINES;
        int column = last ? i - 2 * LINES : i / LINES, line = last ? LINES : i % LINES;
        FrameLayout r = box(edge + column * (colW + GAP), TOP + line * step, colW, title);
        TextView t = Stage.add(r, Words.text(act, 24, Words.medium, Theme.INK), PAD, 0, titleW, ROW_H);
        t.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);
        Words.textIn(t, act.getString(title), 24, titleW);
        return r;
    }

    /** A row across the screen, with a title and a description, and room at the end for {@code buttons} units of them. */
    private FrameLayout rowBox(float y, int title, int desc, float buttons) {
        float textW = end - PAD - buttons - 24;
        FrameLayout r = box(edge, y, rowW, title);
        TextView t = Stage.add(r, Words.text(act, 24, Words.medium, Theme.INK), PAD, 6 + BTN_Y, textW, 32);
        Words.textIn(t, act.getString(title), 24, textW);
        TextView d = Stage.add(r, Words.text(act, 24, Words.regular, Theme.INK_2), PAD, 40 + BTN_Y, textW, 32);
        Words.textIn(d, act.getString(desc), 24, textW);
        return r;
    }

    /** The card of a row, tagged with its title for {@link #describe}. */
    private FrameLayout box(float x, float y, float w, int title) {
        FrameLayout r = Stage.add(content, new FrameLayout(act), x, y, w, ROW_H);
        r.setBackground(Shapes.card());
        r.setTag(act.getString(title));
        return r;
    }

    /** One button for each label, {@code w} units wide, up to the row's end; a tap on the k-th picks k. */
    private TextView[] choices(FrameLayout row, float w, String[] labels, IntConsumer pick) {
        TextView[] btns = new TextView[labels.length];
        for (int i = 0; i < btns.length; i++) {
            final int k = i;
            btns[i] = button(row, (btns.length - 1 - i) * (w + GAP), w, labels[i], v -> pick.accept(k));
        }
        return btns;
    }

    /** A button {@code w} units wide that ends {@code before} units before the row's own end. */
    private TextView button(FrameLayout row, float before, float w, String label, View.OnClickListener click) {
        float rowEnd = row.getLayoutParams().width / Env.s - PAD;
        TextView b = Stage.add(row, Words.text(act, 24, Words.medium, Theme.ON_ACCENT),
                    rowEnd - before - w, BTN_Y, w, BTN_H);
        b.setGravity(Gravity.CENTER);
        Words.textIn(b, label, 24, w - 16);
        describe(b);
        Shapes.pressable(b, 26);
        b.setOnClickListener(click);
        return b;
    }

    /** A row across the screen with one button that shows a status, set by {@link #state}. */
    private TextView row(float y, int title, int desc, View.OnClickListener click) {
        return button(rowBox(y, title, desc, 200), 0, 200, "", click);
    }

    /**
     * A row whose button carries its own label rather than a status. The label is held back as far as needed to fit
     * its button at the largest text size, and the row mirrors like every other one.
     */
    private void labelledRow(float y, int title, int desc, int label, View.OnClickListener click) {
        value(button(rowBox(y, title, desc, 280), 0, 280, act.getString(label), click));
    }

    /** The unit report on the clipboard, and a short confirmation. Nothing is sent anywhere. */
    private void copyUnitReport() {
        ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(act.getString(R.string.settings_report_title), UnitInfo.text(act)));
        Messages.sayLonger(act, act.getString(R.string.toast_report_copied));
    }

    /** A button says the title of its row first: "High contrast, On". */
    private static void describe(TextView b) {
        b.setContentDescription(Words.spoken((String) ((View) b.getParent()).getTag(), b.getText()));
    }

    private static void state(TextView b, boolean ok, String on, String off) {
        Words.textIn(b, ok ? on : off, 24, b.getLayoutParams().width / Env.s - 16);
        describe(b);
        b.setBackground(ok ? Shapes.quiet(26) : Shapes.accent(26));
        b.setTextColor(ok ? Theme.INK_2 : Theme.ON_ACCENT);
    }

    /** Highlight the selected button of a choice group and grey out the rest. */
    private static void select(TextView[] btns, int selected) {
        for (int i = 0; i < btns.length; i++) {
            boolean on = i == selected;
            btns[i].setSelected(on);
            btns[i].setBackground(on ? Shapes.accent(26) : Shapes.quiet(26));
            btns[i].setTextColor(on ? Theme.ON_ACCENT : Theme.INK_2);
        }
    }

    /** Show every choice and status as it is now, on the rows that are up. */
    void refresh() {
        String allowed = act.getString(R.string.status_allowed), allow = act.getString(R.string.action_allow);
        boolean home = Units.get(act).isDefaultHome(act), loc = Loc.allowed(act), notif = Media.allowed(act),
                bright = Settings.System.canWrite(act);
        if (launcherBtn != null) {
            state(launcherBtn, home, act.getString(R.string.status_active), act.getString(R.string.action_make_default));
            state(locBtn, loc, allowed, allow);
            state(notifBtn, notif, allowed, act.getString(R.string.action_open));
            state(brightBtn, bright, allowed, allow);
            return;
        }
        if (sideBtns != null) select(sideBtns, Choices.sidebarRight(act) ? 1 : 0);
        if (themeBtns == null) return;
        select(themeBtns, indexOf(THEMES, Choices.theme(act)));
        select(speedBtns, !Choices.showSpeed(act) ? 2 : Choices.speedKmh(act) ? 0 : 1);
        select(textSizeBtns, indexOf(TEXT_SIZES, Choices.textSize(act)));
        select(contrastBtns, Choices.highContrast(act) ? 0 : 1);
        select(motionBtns, Choices.reducedMotion(act) ? 0 : 1);
        Words.textIn(langBtn, languageName(Env.langPref(act)), 24, LANG_W - 16);
        describe(langBtn);
        // The row stands out while a grant is missing.
        state(permBtn, home && loc && notif && bright, allowed, act.getString(R.string.action_open));
        select(advancedBtns, Choices.advanced(act) ? 0 : 1);
        if (customBtns != null) select(customBtns, CustomCards.recoveryOn(act) ? 1 : 0);
        if (devBtns == null) return;
        select(arcadeBtns, Choices.arcade(act) ? 0 : 1);
        select(devBtns, CustomCards.developerMode() ? 0 : 1);
        boolean usbOn = LocalAdb.debuggingOn(act);
        Words.textIn(usbDescView, act.getString(usbOn ? R.string.settings_usb_warning : R.string.settings_usb_desc), 24,
                end - PAD - 200 - 24);
        Words.textIn(usbBtn, act.getString(usbOn ? R.string.toggle_on : R.string.action_open), 24, 200 - 16);
        describe(usbBtn);
    }

    private static int indexOf(String[] values, String v) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(v)) return i;
        return 0;
    }

    private String version() {
        try {
            return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
