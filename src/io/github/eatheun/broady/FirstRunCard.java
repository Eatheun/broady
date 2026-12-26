package io.github.eatheun.broady;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.FirstRun;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Prefs;
import io.github.eatheun.broady.ui.Ui;
import io.github.eatheun.broady.units.Units;

/**
 * The first-run card, over the whole window on a 1280x720 stage of its own: one tap each to make Broady the home
 * screen, allow location and allow notification access, the pick of a Home layout ({@link LayoutPicker}), and Done. It
 * is up after a fresh install and again when a grant Broady had is taken back ({@link FirstRun}). It is built only while
 * it is up, and the layouts it offers are read only then.
 */
final class FirstRunCard extends FrameLayout implements View.OnClickListener {
    /** The card on the 1280x720 stage, its grant rows, buttons and layout pick, in design units. */
    private static final float X = 140, W = 1000, MAX_H = 640, PAD = 24, ROW_W = W - 2 * PAD, ROW_Y = 92,
            ROW_H = 88, STEP = 96, BTN_W = 240, BTN_H = 76, BTN_X = ROW_W - BTN_W - 6, TILE_Y = ROW_Y + 3 * STEP + 16;
    private static final int[] GRANTS = {FirstRun.HOME, FirstRun.LOCATION, FirstRun.NOTIFICATIONS};
    private static final int[] TITLES = {R.string.settings_make_home_title, R.string.settings_location_title,
        R.string.settings_notif_title};
    private static final int[] ASK = {R.string.action_make_default, R.string.action_allow, R.string.action_allow};
    private static final int[] GIVEN = {R.string.status_active, R.string.status_allowed, R.string.status_allowed};

    private final HomeActivity act;
    private final TextView[] buttons = new TextView[GRANTS.length];
    private int grants;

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
        act = a;
        // Home stays dimly in sight behind the card, in the theme's own window colour, across the whole window.
        setBackgroundColor(Ui.alpha(Ui.WINDOW, 0xE0));
        // The card ends under the layout tiles, whose height follows the shape of the screen.
        float h = Math.min(MAX_H, TILE_Y + LayoutPicker.height() + PAD);
        FrameLayout card = Ui.add(Ui.stage(this, Ui.W), new FrameLayout(a), X, (Ui.H - h) / 2, W, h);
        card.setBackground(Ui.card());
        TextView title = Ui.add(card, Ui.text(a, 36, Ui.bold, Ui.TEXT), PAD + 8, 24, ROW_W - 16, 44);
        Ui.textIn(title, a.getString(R.string.firstrun_title), 36, ROW_W - 16);

        for (int i = 0; i < GRANTS.length; i++) {
            FrameLayout row = Ui.add(card, new FrameLayout(a), PAD, ROW_Y + i * STEP, ROW_W, ROW_H);
            row.setBackground(Ui.inner());
            TextView t = Ui.add(row, Ui.text(a, 28, Ui.medium, Ui.TEXT), 24, 0, BTN_X - 48, ROW_H);
            t.setGravity(Ui.textStart() | Gravity.CENTER_VERTICAL);
            Ui.textIn(t, a.getString(TITLES[i]), 28, BTN_X - 48);
            row.setTag(t.getText());
            buttons[i] = button(row, BTN_X, (ROW_H - BTN_H) / 2, i);
        }

        Ui.add(card, a.layoutPicker(), PAD, TILE_Y, LayoutPicker.width(ROW_W - BTN_W), LayoutPicker.height());

        TextView done = button(card, W - PAD - BTN_W, h - PAD - LayoutPicker.BAR - BTN_H, -1);
        Ui.textIn(done, a.getString(R.string.action_done), 24, BTN_W - 16);
        done.setBackground(Ui.accent(26));
    }

    private TextView button(FrameLayout parent, float x, float y, int tag) {
        TextView b = Ui.add(parent, Ui.text(getContext(), 24, Ui.medium, Ui.ON_ACCENT), x, y, BTN_W, BTN_H);
        b.setGravity(Gravity.CENTER);
        b.setTag(tag);
        Ui.pressable(b, 26);
        b.setOnClickListener(this);
        return b;
    }

    /** Show the grants as they are now: a button for each one missing, and its state for each one given. */
    void refresh(int now) {
        grants = now;
        for (int i = 0; i < GRANTS.length; i++) {
            boolean given = (now & GRANTS[i]) != 0;
            TextView b = buttons[i];
            Ui.textIn(b, getContext().getString(given ? GIVEN[i] : ASK[i]), 24, BTN_W - 16);
            b.setBackground(given ? Ui.field(26) : Ui.accent(26));
            b.setTextColor(given ? Ui.TEXT2 : Ui.ON_ACCENT);
            // The button says its row first, as Settings does: "Location (GPS), Allow".
            b.setContentDescription(Ui.spoken((CharSequence) ((View) b.getParent()).getTag(), b.getText()));
        }
    }

    @Override public void onClick(View v) {
        int i = (Integer) v.getTag();
        if (i < 0) act.setupDone();
        else if ((grants & GRANTS[i]) != 0) return;
        else if (i == 0) act.setupHome();
        else if (i == 1) act.askLocation();
        else Env.start(act, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }

    /** The card takes every touch in the window, so nothing on Home behind it is pressed by mistake. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        return true;
    }
}
