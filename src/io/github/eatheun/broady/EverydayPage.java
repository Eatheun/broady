package io.github.eatheun.broady;

import android.content.pm.PackageManager;
import android.view.View;

import java.util.Arrays;

import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.DayNight;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Style;
import io.github.eatheun.kit.Swatch;

/** The first page of Settings: the everyday choices, and the ways to the other pages with what is chosen there now. */
final class EverydayPage extends SettingsPage {
    private static final String[] THEMES = {DayNight.LIGHT, DayNight.DARK, DayNight.AUTO};
    private static final String[] TEXT_SIZES = {"normal", "large"};
    /** The least width of a card with the longest title and joined bar of any language, in units. */
    private static final int CARD = 480;

    EverydayPage(HomeActivity act, SettingsRoom room) {
        super(act, room, R.string.settings_title, SettingsRoom.ROW);
    }

    @Override int top() {
        return room.firstTop();
    }

    /** The version, where the other pages have the way back. */
    @Override View end() {
        Label l = new Label(act, style, Label.Kind.QUIET, Style.TEXT, act.getString(R.string.app_name) + " " + version());
        l.setPadding(style.px(8), 0, style.px(8), 0);
        return l;
    }

    @Override Object state() {
        return allowed();
    }

    private boolean allowed() {
        return Grants.now(act) == Grants.ALL;
    }

    @Override void build() {
        LayoutFile used = act.layoutUsed();
        cards(CARD, new Row[] {
            row(R.string.settings_theme_title).end(choice(Arrays.asList(THEMES).indexOf(Choices.theme(act)),
                    k -> act.changeTheme(THEMES[k]), R.string.theme_light, R.string.theme_dark, R.string.theme_auto)),
            opens(R.string.settings_layout_title, used == null ? "" : used.title(Look.used()), SettingsScreen.LAYOUT),
            row(R.string.settings_textsize_title).end(choice(Arrays.asList(TEXT_SIZES).indexOf(Choices.textSize(act)),
                    k -> act.changeTextSize(TEXT_SIZES[k]), R.string.text_normal, R.string.text_large)),
            turns(row(R.string.settings_contrast_title), R.string.settings_contrast_title, Choices.highContrast(act),
                    act::changeContrast)
        }, new Row[] {
            row(R.string.settings_speedo_title).end(choice(!Choices.showSpeed(act) ? 2 : Choices.speedKmh(act) ? 0 : 1,
                    k -> act.changeSpeed(k < 2, k == 0), R.string.unit_kmh, R.string.unit_mph, R.string.toggle_off)),
            opens(R.string.settings_lang_title, LanguagePage.name(act, Env.langPref(act)), SettingsScreen.LANGUAGE),
            turns(row(R.string.settings_motion_title), R.string.settings_motion_title, Choices.reducedMotion(act),
                    act::changeMotion),
            opens(R.string.settings_permissions_title,
                    act.getString(allowed() ? R.string.status_allowed : R.string.action_open), SettingsScreen.PERMISSIONS)
        });
        card(row(R.string.settings_colours_title).opens(new Swatch(style), PalettePicker.title(act, Look.palettePicked(act)),
                () -> act.showPage(SettingsScreen.COLOURS)),
            row(R.string.settings_advanced_title, R.string.settings_advanced_desc).opens(
                    act.getString(Choices.advanced(act) ? R.string.toggle_on : R.string.toggle_off),
                    () -> act.showPage(SettingsScreen.ADVANCED)));
    }

    private Row opens(int title, String now, int page) {
        return row(title).opens(now, () -> act.showPage(page));
    }

    private String version() {
        try {
            return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
