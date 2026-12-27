package io.github.eatheun.broady;

import android.widget.LinearLayout;

import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.LayoutFile;

/** The Layout page: the layouts to pick from and, when the one in use has its shell down the side, which side. */
final class LayoutPage extends SettingsPage {
    LayoutPage(HomeActivity act, SettingsRoom room) {
        super(act, room, R.string.settings_layout_title, SettingsRoom.ROW);
    }

    @Override void build() {
        float tileW = LayoutPicker.tileWidth(room.w, 3);
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) under(act.layoutPicker(tileW)).getLayoutParams();
        // The picker has the room around its tiles in it, for their shadows. What comes after it lies over that.
        int around = -Env.px(LayoutPicker.AROUND);
        p.setMargins(around, around, around, around);
        p.height = Env.px(LayoutPicker.height(tileW));
        LayoutFile used = act.layoutUsed();
        if (used == null || used.format != LayoutFile.GRID || !LayoutFile.START.equals(used.shell.id)) return;
        card(row(R.string.settings_menu_pos_title).end(choice(Choices.sidebarRight(act) ? 1 : 0,
                k -> act.changeShellSide(k == 1), R.string.side_left, R.string.side_right)));
    }
}
