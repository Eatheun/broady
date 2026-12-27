package io.github.eatheun.broady;

import io.github.eatheun.broady.core.Env;

/** The Colours page: the palettes to pick from, all in sight. */
final class ColoursPage extends SettingsPage {
    ColoursPage(HomeActivity act, SettingsRoom room) {
        super(act, room, R.string.settings_colours_title, 0);
    }

    @Override void build() {
        under(new PalettePicker(act, room.w, room.rest())).getLayoutParams().height =
                seen() - Env.px(SettingsRoom.OVER) - Env.px(SettingsRoom.GAP);
    }
}
