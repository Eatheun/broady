package io.github.eatheun.broady;

import android.app.AlertDialog;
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
import android.widget.Toast;

import java.util.Locale;

import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.FirstRun;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.ui.Ui;
import io.github.eatheun.broady.units.LocalAdb;
import io.github.eatheun.broady.units.Unit;
import io.github.eatheun.broady.units.UnitInfo;
import io.github.eatheun.broady.units.Units;

/**
 * The Settings screen. It scrolls, because it now holds the language, unit and accessibility choices next to the
 * permissions the home features need. Every row is a card with a title, a one-line description and its buttons.
 */
final class SettingsScreen extends ScrollView {
    private static final String[] THEMES = {Ui.LIGHT, Ui.DARK, Ui.AUTO};
    private static final String[] TEXT_SIZES = {"normal", "large"};

    private static final float ROW_H = 76, BTN_Y = 0, BTN_H = 76, STEP = 84;
    /** The first row, below the shell when it runs along the top, and the scroll height, above a bottom shell. */
    private final float top, contentH;

    /**
     * The rows run from the theme's content edge to 24 short of the far edge (128..1256 in the built-in theme), and
     * their buttons end 28 in from the row's end.
     */
    private final float edge = Ui.contentEdge, rowW = Ui.W - 24 - edge, end = rowW - 28;

    private final HomeActivity act;
    /** The scroll position to start at, in design units. */
    private final float startAt;
    private FrameLayout content;
    private final TextView langBtn, launcherBtn, locBtn, notifBtn, brightBtn, customBtn, usbBtn;
    private final TextView usbDescView;
    private final TextView[] devBtns = new TextView[2];
    private final TextView[] themeBtns = new TextView[THEMES.length];
    private final TextView[] sideBtns = new TextView[2];
    private final TextView[] speedBtns = new TextView[2];
    private final TextView[] unitBtns = new TextView[2];
    private final TextView[] textSizeBtns = new TextView[TEXT_SIZES.length];
    private final TextView[] contrastBtns = new TextView[2];
    private final TextView[] motionBtns = new TextView[2];

    SettingsScreen(HomeActivity a, float startAt, float topClear, float bottomClear) {
        super(a);
        act = a;
        this.startAt = startAt;
        top = 96 + topClear;
        contentH = top + 16 * STEP + ROW_H + 42 + bottomClear;
        content = new FrameLayout(a);

        TextView title = Ui.add(content, Ui.text(a, 48, Ui.bold, Ui.TEXT), edge + 12, 30 + topClear, 600, 60);
        title.setText(a.getString(R.string.settings_title));

        String[] themeNames = {a.getString(R.string.theme_light), a.getString(R.string.theme_dark),
            a.getString(R.string.theme_auto)};
        String[] sideNames = {a.getString(R.string.side_left), a.getString(R.string.side_right)};
        String[] speedNames = {a.getString(R.string.speed_show), a.getString(R.string.speed_hide)};
        String[] unitNames = {a.getString(R.string.unit_kmh), a.getString(R.string.unit_mph)};
        String[] textSizeNames = {a.getString(R.string.text_normal), a.getString(R.string.text_large)};
        String[] onOff = {a.getString(R.string.toggle_on), a.getString(R.string.toggle_off)};

        float y = top;
        FrameLayout lang = rowBox(y, a.getString(R.string.settings_lang_title),
                a.getString(R.string.settings_lang_desc), 700);
        langBtn = choice(lang, 0, 1, 240, languageName(Env.langPref(a)), v -> pickLanguage());
        langBtn.setBackground(Ui.field(26));
        FrameLayout theme = rowBox(y += STEP, a.getString(R.string.settings_theme_title),
                a.getString(R.string.settings_theme_desc), 700);
        for (int i = 0; i < THEMES.length; i++) {
            final int k = i;
            themeBtns[i] = choice(theme, i, THEMES.length, 112, themeNames[i], v -> act.changeTheme(THEMES[k]));
        }
        FrameLayout side = rowBox(y += STEP, a.getString(R.string.settings_menu_pos_title),
                a.getString(R.string.settings_menu_pos_desc), 700);
        for (int i = 0; i < 2; i++) {
            final boolean right = i == 1;
            sideBtns[i] = choice(side, i, 2, 172, sideNames[i], v -> act.changeShellSide(right));
        }
        FrameLayout speed = rowBox(y += STEP, a.getString(R.string.settings_speedo_title),
                a.getString(R.string.settings_speedo_desc), 700);
        for (int i = 0; i < 2; i++) {
            final boolean show = i == 0;
            speedBtns[i] = choice(speed, i, 2, 172, speedNames[i], v -> act.changeSpeed(show));
        }
        FrameLayout unit = rowBox(y += STEP, a.getString(R.string.settings_speedunit_title),
                a.getString(R.string.settings_speedunit_desc), 700);
        for (int i = 0; i < 2; i++) {
            final boolean kmh = i == 0;
            unitBtns[i] = choice(unit, i, 2, 172, unitNames[i], v -> act.changeSpeedUnit(kmh));
        }
        FrameLayout textSize = rowBox(y += STEP, a.getString(R.string.settings_textsize_title),
                a.getString(R.string.settings_textsize_desc), 700);
        for (int i = 0; i < TEXT_SIZES.length; i++) {
            final int k = i;
            textSizeBtns[i] = choice(textSize, i, TEXT_SIZES.length, 112, textSizeNames[i],
                    v -> act.changeTextSize(TEXT_SIZES[k]));
        }
        FrameLayout contrast = rowBox(y += STEP, a.getString(R.string.settings_contrast_title),
                a.getString(R.string.settings_contrast_desc), 700);
        for (int i = 0; i < 2; i++) {
            final boolean on = i == 0;
            contrastBtns[i] = choice(contrast, i, 2, 172, onOff[i], v -> act.changeContrast(on));
        }
        FrameLayout motion = rowBox(y += STEP, a.getString(R.string.settings_motion_title),
                a.getString(R.string.settings_motion_desc), 700);
        for (int i = 0; i < 2; i++) {
            final boolean on = i == 0;
            motionBtns[i] = choice(motion, i, 2, 172, onOff[i], v -> act.changeMotion(on));
        }
        launcherBtn = row(y += STEP, a.getString(R.string.settings_make_home_title),
                a.getString(R.string.settings_make_home_desc),
                v -> {
                    Unit u = Units.get(act);
                    if (u.isDefaultHome(act)) {
                        FirstRunCard.givenUp(act, FirstRun.HOME);
                        u.restoreHome(act, this::refresh);
                    } else u.makeDefaultHome(act, this::refresh);
                });
        locBtn = row(y += STEP, a.getString(R.string.settings_location_title),
                a.getString(R.string.settings_location_desc), v -> act.askLocation());
        notifBtn = row(y += STEP, a.getString(R.string.settings_notif_title),
                a.getString(R.string.settings_notif_desc),
                v -> {
                    if (Media.allowed(act)) FirstRunCard.givenUp(act, FirstRun.NOTIFICATIONS);
                    Env.start(act, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                });
        brightBtn = row(y += STEP, a.getString(R.string.settings_brightness_title),
                a.getString(R.string.settings_brightness_desc),
                v -> Env.start(act, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + act.getPackageName()))));
        labelledRow(y += STEP, a.getString(R.string.settings_report_title),
                a.getString(R.string.settings_report_desc),
                a.getString(R.string.action_copy_unit_report), v -> copyUnitReport());
        TextView sys = row(y += STEP, a.getString(R.string.settings_android_title),
                a.getString(R.string.settings_android_desc),
                v -> Env.start(act, new Intent(Settings.ACTION_SETTINGS)));
        state(sys, false, "", a.getString(R.string.action_open));
        // USB debugging: the description itself warns while it is on, because system commands need it and
        // leaving it on leaves the unit open to anyone on the same network.
        FrameLayout usb = Ui.add(content, new FrameLayout(a), edge, y += STEP, rowW, ROW_H);
        usb.setBackground(Ui.card());
        usb.setTag(a.getString(R.string.settings_usb_title));
        TextView usbTitle = Ui.add(usb, Ui.text(a, 24, Ui.medium, Ui.TEXT), 28, 6, 700, 32);
        usbTitle.setText(a.getString(R.string.settings_usb_title));
        usbDescView = Ui.add(usb, Ui.text(a, 24, Ui.regular, Ui.TEXT2), 28, 40, end - 250, 32);
        Ui.textIn(usbDescView, a.getString(R.string.settings_usb_desc), 24, end - 250);
        usbBtn = Ui.add(usb, Ui.text(a, 24, Ui.medium, Ui.WHITE), end - 200, BTN_Y, 200, BTN_H);
        usbBtn.setGravity(Gravity.CENTER);
        usbBtn.setText(a.getString(R.string.action_open));
        Ui.pressable(usbBtn, 26);
        usbBtn.setOnClickListener(v -> Env.start(act, new Intent(Settings.ACTION_SETTINGS)));
        customBtn = row(y += STEP, a.getString(R.string.settings_custom_cards_title),
                a.getString(R.string.settings_custom_cards_desc),
                v -> {
                    CustomCards.setRecovery(act, !CustomCards.recoveryOn(act));
                    act.customFilesSwitched();
                });
        // A long press turns every custom file off and restarts, so a crashing card cannot lock the user out.
        customBtn.setOnLongClickListener(v -> {
            CustomCards.setRecovery(act, true);
            Toast.makeText(act, act.getString(R.string.toast_custom_cards_off), Toast.LENGTH_LONG).show();
            act.recreate();
            return true;
        });
        FrameLayout dev = rowBox(y += STEP, a.getString(R.string.settings_devmode_title),
                a.getString(R.string.settings_devmode_desc), 700);
        for (int i = 0; i < 2; i++) {
            final boolean on = i == 0;
            devBtns[i] = choice(dev, i, 2, 172, onOff[i], v -> {
                CustomCards.setDeveloperMode(on);
                refresh();
            });
        }

        TextView ver = Ui.add(content, Ui.text(a, 24, Ui.regular, Ui.TEXT3), edge + 12, y + ROW_H + 12, 600, 32);
        ver.setText(a.getString(R.string.app_name) + " " + version());

        addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Env.px(contentH)));
        refresh();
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
        String[] tags = new String[Languages.TAGS.length + 1], names = new String[tags.length];
        tags[0] = Env.LANG_FOLLOW;
        System.arraycopy(Languages.TAGS, 0, tags, 1, Languages.TAGS.length);
        for (int i = 0; i < tags.length; i++) names[i] = languageName(tags[i]);
        new AlertDialog.Builder(act, Ui.DIALOG)
                .setTitle(act.getString(R.string.settings_lang_title))
                .setSingleChoiceItems(names, indexOf(tags, Env.langPref(act)), (d, which) -> {
                    d.dismiss();
                    act.changeLanguage(tags[which]);
                })
                .setNegativeButton(act.getString(R.string.action_cancel), null)
                .show();
    }

    private String languageName(String tag) {
        if (tag.equals(Env.LANG_FOLLOW)) return act.getString(R.string.lang_follow);
        Configuration config = new Configuration();
        config.setLocale(Locale.forLanguageTag(tag));
        return act.createConfigurationContext(config).getString(R.string.language_name);
    }

    private FrameLayout rowBox(float y, String title, String desc, float descW) {
        Context c = getContext();
        FrameLayout r = Ui.add(content, new FrameLayout(c), edge, y, rowW, ROW_H);
        r.setBackground(Ui.card());
        r.setTag(title);
        TextView t = Ui.add(r, Ui.text(c, 24, Ui.medium, Ui.TEXT), 28, 6, 700, 32);
        t.setText(title);
        TextView d = Ui.add(r, Ui.text(c, 24, Ui.regular, Ui.TEXT2), 28, 40, descW, 32);
        Ui.textIn(d, desc, 24, descW);
        return r;
    }

    /** The i-th choice button out of n, right-aligned in the row. w is the button width in design units. */
    private TextView choice(FrameLayout row, int i, int n, float w, String label, View.OnClickListener click) {
        float gap = 8, start = end - n * w - (n - 1) * gap;
        TextView b = Ui.add(row, Ui.text(getContext(), 24, Ui.medium, Ui.TEXT), start + i * (w + gap), BTN_Y, w, BTN_H);
        b.setGravity(Gravity.CENTER);
        b.setText(label);
        describe(b);
        Ui.pressable(b, 26);
        b.setOnClickListener(click);
        return b;
    }

    private TextView row(float y, String title, String desc, View.OnClickListener click) {
        FrameLayout r = rowBox(y, title, desc, end - 250);
        TextView b = Ui.add(r, Ui.text(getContext(), 24, Ui.medium, Ui.WHITE), end - 200, BTN_Y, 200, BTN_H);
        b.setGravity(Gravity.CENTER);
        Ui.pressable(b, 26);
        b.setOnClickListener(click);
        return b;
    }

    /**
     * A row whose button carries its own label rather than a status. The label is held back as far as needed to fit
     * its button at the largest text size, and the row mirrors like every other one.
     */
    private TextView labelledRow(float y, String title, String desc, String label, View.OnClickListener click) {
        float w = 280;
        FrameLayout r = rowBox(y, title, desc, end - w - 52);
        TextView b = Ui.add(r, Ui.text(getContext(), 24, Ui.medium, Ui.WHITE), end - w, BTN_Y, w, BTN_H);
        b.setGravity(Gravity.CENTER);
        Ui.textIn(b, label, 24, w - 16);
        b.setBackground(Ui.accent(26));
        Ui.pressable(b, 26);
        b.setOnClickListener(click);
        describe(b);
        return b;
    }

    /** The unit report on the clipboard, and a short confirmation. Nothing is sent anywhere. */
    private void copyUnitReport() {
        ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(act.getString(R.string.settings_report_title), UnitInfo.text(act)));
        Toast.makeText(act, act.getString(R.string.toast_report_copied), Toast.LENGTH_LONG).show();
    }

    /** A button says the title of its row first: "High contrast, On". */
    private static void describe(TextView b) {
        b.setContentDescription(Ui.spoken((String) ((View) b.getParent()).getTag(), b.getText()));
    }

    private static void state(TextView b, boolean ok, String on, String off) {
        b.setText(ok ? on : off);
        describe(b);
        b.setBackground(ok ? Ui.field(26) : Ui.accent(26));
        b.setTextColor(ok ? Ui.TEXT2 : Ui.WHITE);
    }

    /** Highlight the selected button of a choice group and grey out the rest. */
    private static void select(TextView[] btns, int selected) {
        for (int i = 0; i < btns.length; i++) {
            boolean on = i == selected;
            btns[i].setSelected(on);
            btns[i].setBackground(on ? Ui.accent(26) : Ui.field(26));
            btns[i].setTextColor(on ? Ui.WHITE : Ui.TEXT2);
        }
    }

    void refresh() {
        langBtn.setText(languageName(Env.langPref(act)));
        describe(langBtn);
        select(themeBtns, indexOf(THEMES, Ui.themePref(act)));
        select(sideBtns, Ui.sidebarRight(act) ? 1 : 0);
        select(speedBtns, Ui.showSpeed(act) ? 0 : 1);
        select(unitBtns, Ui.speedKmh(act) ? 0 : 1);
        select(textSizeBtns, indexOf(TEXT_SIZES, Ui.textSizePref(act)));
        select(contrastBtns, Ui.highContrast(act) ? 0 : 1);
        select(motionBtns, Ui.reducedMotion(act) ? 0 : 1);
        state(launcherBtn, Units.get(act).isDefaultHome(act), act.getString(R.string.status_active),
                act.getString(R.string.action_make_default));
        state(locBtn, Loc.allowed(act), act.getString(R.string.status_allowed), act.getString(R.string.action_allow));
        state(notifBtn, Media.allowed(act), act.getString(R.string.status_allowed), act.getString(R.string.action_open));
        state(brightBtn, Settings.System.canWrite(act), act.getString(R.string.status_allowed), act.getString(R.string.action_allow));
        boolean usbOn = LocalAdb.debuggingOn(act);
        usbDescView.setText(usbOn ? act.getString(R.string.settings_usb_warning) : act.getString(R.string.settings_usb_desc));
        Ui.textIn(usbDescView, usbDescView.getText().toString(), 24, end - 250);
        state(usbBtn, usbOn, act.getString(R.string.status_active), act.getString(R.string.action_open));
        state(customBtn, !CustomCards.recoveryOn(act), act.getString(R.string.toggle_on), act.getString(R.string.toggle_off));
        select(devBtns, CustomCards.developerMode() ? 0 : 1);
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
