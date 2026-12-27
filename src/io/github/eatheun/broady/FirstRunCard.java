package io.github.eatheun.broady;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.view.MotionEvent;
import android.widget.FrameLayout;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.FirstRun;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Prefs;
import io.github.eatheun.broady.ui.ScreenRoom;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.units.Units;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Card;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Style;

/**
 * The first start, over the whole window: one tap each to make Broady the home screen, allow location and allow
 * notification access, the pick of a Home layout ({@link LayoutPicker}), and Done. It is up after a fresh install and
 * again when a grant Broady had is taken back ({@link FirstRun}). It is built only while it is up, and the layouts it
 * offers are read only then.
 */
final class FirstRunCard extends FrameLayout {
    private static final int[] GRANTS = {FirstRun.HOME, FirstRun.LOCATION, FirstRun.NOTIFICATIONS};
    private static final int[] TITLES = {R.string.settings_make_home_title, R.string.settings_location_title,
        R.string.settings_notif_title};
    private static final int[] ASK = {R.string.action_make_default, R.string.action_allow, R.string.action_allow};
    private static final int[] GIVEN = {R.string.status_active, R.string.status_allowed, R.string.status_allowed};

    /** At the end of each row, one of the two in sight: what asks for the grant, and what says it is there. */
    private final Button[] ask = new Button[GRANTS.length], given = new Button[GRANTS.length];

    /** The card's own preferences: whether it was ever closed with Done, and the grants Broady had then and since. */
    static SharedPreferences prefs(Context c) {
        return Prefs.get(c, "firstrun");
    }

    /** The grants Broady has now, as {@link FirstRun} bits. On some units this starts a process: not on the UI thread. */
    static int grants(Context c) {
        return (Units.get(c).isDefaultHome(c) ? FirstRun.HOME : 0) | (Loc.allowed(c) ? FirstRun.LOCATION : 0)
                | (Media.allowed(c) ? FirstRun.NOTIFICATIONS : 0);
    }

    /** The driver gave up {@code grant} from Broady's own Settings, so the card does not come back for it. */
    static void givenUp(Context c, int grant) {
        SharedPreferences p = prefs(c);
        p.edit().putInt("had", FirstRun.givenUp(p.getInt("had", 0), grant)).apply();
    }

    FirstRunCard(HomeActivity a) {
        super(a);
        Style style = Theme.style;
        setBackgroundColor(Theme.GROUND);
        setClipChildren(false);
        SetupRoom room = new SetupRoom(Stage.screenW, Stage.screenH, GRANTS.length);
        // The picker has the room around its tiles in it, for their shadows. What comes after it lies over that.
        float around = LayoutPicker.AROUND, end = room.side + room.wide;
        Stage.add(this, a.layoutPicker(room.tileW, room.tileH), room.side - around, room.tiles - around,
                SetupRoom.TILES * (room.tileW + SetupRoom.GAP) - SetupRoom.GAP + 2 * around, room.tileH + 2 * around);
        Stage.add(this, new Label(a, style, Label.Kind.STRONG, Style.TITLE, a.getString(R.string.firstrun_title)),
                room.side, room.title, room.wide, ScreenRoom.TITLE_H);

        Runnable[] asks = {a::setupHome, a::askLocation,
            () -> Env.start(a, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))};
        Row[] rows = new Row[GRANTS.length];
        for (int i = 0; i < rows.length; i++) {
            Runnable does = asks[i];
            ask[i] = Button.words(a, style, Button.Kind.PLAIN, a.getString(ASK[i])).drawn(Style.LOW);
            ask[i].setOnClickListener(v -> does.run());
            given[i] = Button.words(a, style, Button.Kind.FAINT, a.getString(GIVEN[i])).drawn(Style.LOW);
            given[i].setClickable(false);
            given[i].setFocusable(false);
            rows[i] = new Row(a, style, a.getString(TITLES[i]), null).end(ask[i]).end(given[i]);
            rows[i].setMinimumHeight(Env.px(room.row));
        }
        Stage.add(this, new Card(a, style).with(rows), room.side, room.card, room.wide, room.cardH);

        Button done = Button.words(a, style, Button.Kind.MAIN, a.getString(R.string.action_done));
        done.setOnClickListener(v -> a.setupDone());
        Stage.add(this, done, end - room.done, room.tiles + room.tileH - Style.TOUCH, room.done, Style.TOUCH);
    }

    /** Show the grants as they are now: a button for each one missing, and its state for each one given. */
    void refresh(int now) {
        for (int i = 0; i < GRANTS.length; i++) {
            boolean there = (now & GRANTS[i]) != 0;
            ask[i].setVisibility(there ? GONE : VISIBLE);
            given[i].setVisibility(there ? VISIBLE : GONE);
        }
    }

    /** It takes every touch in the window, so nothing on Home behind it is pressed by mistake. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        return true;
    }
}
