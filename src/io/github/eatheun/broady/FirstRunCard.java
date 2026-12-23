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
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Ui;
import io.github.eatheun.broady.units.Units;

/**
 * The first-run card, over the whole window on a 1280x720 stage of its own: one tap each to make Broady the home
 * screen, allow location and allow notification access, the Home layout with its preview, and Done. It is up after a
 * fresh install and again when a grant Broady had is taken back ({@link FirstRun}). It is built only while it is up,
 * and its preview draws the layout Home has already read for its size, so nothing is read for it.
 *
 * <p>The layout pick shows the layout Home uses, as {@link Look} picks it: the user's own layout.json when there is one,
 * otherwise the built-in one, and the built-in fallback when that one does not read or fit the screen. There is
 * nothing to choose yet.
 */
final class FirstRunCard extends FrameLayout implements View.OnClickListener {
    /** The card on the 1280x720 stage, its grant rows, buttons and layout preview, in design units. */
    private static final float X = 140, Y = 40, W = 1000, H = 640, PAD = 24, ROW_W = W - 2 * PAD, ROW_Y = 92,
            ROW_H = 88, STEP = 96, BTN_W = 240, BTN_H = 76, BTN_X = ROW_W - BTN_W - 6, TILE_Y = ROW_Y + 3 * STEP + 16,
            PREVIEW_W = 208;
    private static final int[] GRANTS = {FirstRun.HOME, FirstRun.LOCATION, FirstRun.NOTIFICATIONS};
    private static final int[] TITLES = {R.string.settings_make_home_title, R.string.settings_location_title,
        R.string.settings_notif_title};
    private static final int[] ASK = {R.string.action_make_default, R.string.action_allow, R.string.action_allow};
    private static final int[] GIVEN = {R.string.status_active, R.string.status_allowed, R.string.status_allowed};

    private final HomeActivity act;
    private final TextView[] buttons = new TextView[GRANTS.length];
    private int grants;
    /** The preview is mirrored as Home is: a format 2 start shell that the menu position puts at the end edge. */
    private final boolean mirror;

    /**
     * The card's own preferences: whether it was ever closed with Done, and the grants Broady had then and since.
     * Always through the application context, so once they are loaded no caller looks at the disk again.
     */
    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("firstrun", Context.MODE_PRIVATE);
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

    /**
     * The card for a Home built at {@code w} by {@code h} pixels; {@code menuAtEnd} says the menu position puts a start
     * shell at the end edge.
     */
    FirstRunCard(HomeActivity a, int w, int h, boolean menuAtEnd) {
        super(a);
        act = a;
        // Home stays dimly in sight behind the card, in the theme's own window colour, across the whole window.
        setBackgroundColor(Ui.WINDOW & 0xFFFFFF | 0xE0000000);
        FrameLayout card = Ui.add(Ui.stage(this), new FrameLayout(a), X, Y, W, H);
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

        // The layout Home uses at its size, drawn to scale and in Home's order: the map in the map colour, the panels
        // and shell in their colours, every other card as a card, mirrored when Home is. A format 2 layout fills the
        // screen; a format 1 layout, the stage, under the shell Home puts across its top.
        LayoutFile f = Look.layout(a, w, h);
        mirror = f != null && f.mirrored(menuAtEnd);
        boolean grid = f != null && f.format == LayoutFile.GRID;
        float k = PREVIEW_W / (grid ? Ui.screenW : Ui.W), ph = (grid ? Ui.screenH : Ui.H) * k;
        FrameLayout tile = Ui.add(card, new FrameLayout(a), PAD, TILE_Y, PREVIEW_W + 16, ph + 56);
        tile.setBackground(Ui.accent(16));
        tile.setSelected(true);
        FrameLayout preview = Ui.add(tile, new FrameLayout(a), 8, 8, PREVIEW_W, ph);
        preview.setBackground(Ui.round(Ui.WINDOW, 6));
        Ui.clip(preview, 6);
        if (grid) {
            if (f.map) box(preview, f.area, k, Ui.MAP);
            for (LayoutFile.Card c : f.panels) box(preview, c, k, Ui.WINDOW);
        }
        if (f != null) {
            for (LayoutFile.Card c : f.cards()) box(preview, c, k, "map".equals(c.id) ? Ui.MAP : Ui.CARD_T);
            if (grid) box(preview, f.shell, k, Ui.SIDE_A);
            else Ui.add(preview, new View(a), 0, 0, PREVIEW_W, LayoutFile.TOP_DEPTH * k).setBackgroundColor(Ui.SIDE_A);
        }
        TextView name = Ui.add(tile, Ui.text(a, 24, Ui.medium, Ui.WHITE), 8, ph + 14, PREVIEW_W, 32);
        name.setGravity(Gravity.CENTER);
        Ui.textIn(name, Look.ownLayout() ? Look.LAYOUT_NAME : a.getString(R.string.layout_standard), 24, PREVIEW_W);

        TextView done = button(card, W - PAD - BTN_W, H - PAD - BTN_H, -1);
        Ui.textIn(done, a.getString(R.string.action_done), 24, BTN_W - 16);
        done.setBackground(Ui.accent(26));
    }

    /** One part of the layout preview, at {@code k} of its size, flat in one colour. */
    private void box(FrameLayout preview, LayoutFile.Card c, float k, int color) {
        float x = mirror ? Ui.screenW - c.x - c.w : c.x;
        Ui.add(preview, new View(getContext()), x * k, c.y * k, c.w * k, c.h * k).setBackgroundColor(color);
    }

    private TextView button(FrameLayout parent, float x, float y, int tag) {
        TextView b = Ui.add(parent, Ui.text(getContext(), 24, Ui.medium, Ui.WHITE), x, y, BTN_W, BTN_H);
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
            b.setTextColor(given ? Ui.TEXT2 : Ui.WHITE);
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
