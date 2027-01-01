package io.github.eatheun.broady;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.View;

import java.util.Arrays;

import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.broady.units.LocalAdb;
import io.github.eatheun.broady.units.Repair;
import io.github.eatheun.broady.units.UnitInfo;
import io.github.eatheun.broady.units.Units;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Switch;

/**
 * The Advanced page, with its switch beside the title. While that is off its rows are there to read but cannot be used,
 * except for two that somebody may need: Custom cards while recovery mode is on, as that row is the way out of it, and
 * USB debugging while it is on, as its warning must be read and it must be possible to turn it off.
 */
final class AdvancedPage extends SettingsPage {
    private static final int ROWS = 5;

    AdvancedPage(HomeActivity act, SettingsRoom room) {
        super(act, room, R.string.settings_advanced_title, room.row(ROWS));
    }

    @Override View beside() {
        return turns(title, Choices.advanced(act), act::changeAdvanced);
    }

    @Override Object state() {
        return Arrays.asList(CustomCards.recoveryOn(act), CustomCards.developerMode(), LocalAdb.debuggingOn(act));
    }

    @Override void build() {
        boolean recovery = CustomCards.recoveryOn(act);
        Row cards = turns(row(R.string.settings_custom_cards_title, R.string.settings_custom_cards_desc),
                R.string.settings_custom_cards_title, !recovery, this::customCards);
        cards.setOnLongClickListener(v -> allCustomFilesOff());
        Row arcade = turns(row(R.string.settings_arcade_title, R.string.settings_arcade_desc),
                R.string.settings_arcade_title, Choices.arcade(act), act::changeArcade);
        Row developer = turns(row(R.string.settings_devmode_title, R.string.settings_devmode_desc),
                R.string.settings_devmode_title, CustomCards.developerMode(), CustomCards::setDeveloperMode);
        Row usb = usb();
        Row report = row(R.string.settings_report_title, R.string.settings_report_desc).end(
                button(Button.Kind.PLAIN, R.string.action_copy, this::copyUnitReport));
        if (!Choices.advanced(act)) {
            cards.setEnabled(recovery);
            usb.setEnabled(LocalAdb.debuggingOn(act));
            for (Row r : new Row[] {arcade, developer, report}) r.setEnabled(false);
        }
        card(cards, arcade, developer, usb, report);
        for (Repair repair : Units.get(act).repairs()) {
            Row r = row(repair.title(act), repair.desc(act));
            Switch sw = new Switch(act, style, repair.title(act));
            sw.setChecked(repair.enabled(act));
            sw.onChange(on -> repair.setEnabled(act, on));
            r.end(sw);
            r.end(button(Button.Kind.PLAIN, R.string.repair_run, () -> repair.run(act, act::refreshSettings)));
            if (!Choices.advanced(act)) r.setEnabled(false);
            card(r);
        }
    }

    /** Off is recovery mode: no custom file is read until it is on again. */
    private void customCards(boolean on) {
        CustomCards.setRecovery(act, !on);
        act.customFilesSwitched();
    }

    /** A long press turns every custom file off and starts again, so a card that crashes cannot lock the driver out. */
    private boolean allCustomFilesOff() {
        CustomCards.setRecovery(act, true);
        Messages.sayLonger(act, act.getString(R.string.toast_custom_cards_off));
        act.recreate();
        return true;
    }

    /**
     * USB debugging, which only Android's settings change. While it is on the line warns: system commands need it, but
     * left on it opens the unit to anyone on the same network.
     */
    private Row usb() {
        boolean on = LocalAdb.debuggingOn(act);
        Row r = row(R.string.settings_usb_title, on ? R.string.settings_usb_warning : R.string.settings_usb_desc);
        if (on) r.warns();
        return r.end(button(Button.Kind.PLAIN, on ? R.string.toggle_on : R.string.action_open,
                () -> Env.start(act, new Intent(Settings.ACTION_SETTINGS))));
    }

    /** The unit report on the clipboard, and a short confirmation. Nothing is sent anywhere. */
    private void copyUnitReport() {
        ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(act.getString(R.string.settings_report_title), UnitInfo.text(act)));
        Messages.sayLonger(act, act.getString(R.string.toast_report_copied));
    }
}
