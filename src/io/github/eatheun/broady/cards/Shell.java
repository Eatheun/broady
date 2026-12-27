package io.github.eatheun.broady.cards;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Weather;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.broady.units.Units;
import io.github.eatheun.kit.SliderPopup;
import io.github.eatheun.kit.Steps;

/**
 * The shell: the one bar, on every screen, along the edge the layout names, with the items it lists in order: the
 * buttons from the start of that edge, and the clock, weather, levels and status that follow them at its end
 * ({@link LayoutFile#places}). Each item takes the length {@link LayoutFile#length} gives it, the same length the layout
 * check counted, so the items never run past the shell. Buttons take the whole depth of the shell as their target.
 *
 * <p>The items are the menu (home, maps, music, apps, arcade, settings), the clock, the weather, the volume and brightness
 * levels, which open the step dialog, a minus and a plus that move the volume one step for each tap, the WiFi and
 * Bluetooth status, and favourites: the Shortcuts card's apps. Every item is one button long but the clock, the weather
 * along the top or bottom, and the favourites.
 */
public final class Shell extends FrameLayout implements Loc.Listener, Apps.Listener, Runnable, View.OnClickListener,
        DialogInterface.OnDismissListener, SharedPreferences.OnSharedPreferenceChangeListener {

    /** The screens the menu can go to: Home, All Apps, Settings and the arcade, which all carry this shell. */
    public interface Nav {
        void go(int screen);
    }

    public static final int HOME = 0, APPS = 1, SETTINGS = 2, ARCADE = 3;
    /**
     * What a tap on a box does, kept as its tag: a screen, an app, a level, a volume step, or the app in
     * the shortcut slot n at FAVOURITE + n.
     */
    private static final int MAPS = 4, MUSIC = 5, VOLUME = 6, BRIGHTNESS = 7, DOWN = 8, UP = 9, FAVOURITE = 10;
    /** The menu buttons, in the order of {@link LayoutFile#ITEMS}: what each does, its icon and its label. */
    private static final int[] DOES = {HOME, MAPS, MUSIC, APPS, ARCADE, SETTINGS};
    private static final int[] ICON = {R.drawable.ic_home, R.drawable.ic_pin, R.drawable.ic_music, R.drawable.ic_grid,
        R.drawable.ic_arcade, R.drawable.ic_tune};
    private static final int[] LABEL = {R.string.nav_home, R.string.nav_maps, R.string.nav_music, R.string.nav_apps,
        R.string.nav_arcade, R.string.nav_settings};

    private final Context c;
    private final Nav nav;
    private final boolean wide;
    private final float depth;
    private TextView time, date, temp, cond, volValue, briValue;
    private WeatherIcon weather;
    private final Runnable weatherChanged = this::showWeather;
    private ImageView wifi, bt;
    /** The two levels the buttons show and the dialog changes; one of each, so the dialog and the shell agree. */
    private SliderCard.Source vol, bri;
    private SliderPopup dialog;
    private final List<FrameLayout> favourites = new ArrayList<FrameLayout>();
    /** The menu buttons, in the order of {@link LayoutFile#ITEMS} among the menu items, with their marks and icons. */
    private final List<FrameLayout> menuBox = new ArrayList<FrameLayout>();
    private final List<ImageView> menuIcon = new ArrayList<ImageView>();
    /** One current-screen mark, moved between the menu buttons by select() and kept behind the icon. */
    private View mark;
    private float menuW, menuH;
    /** The widths the texts of the two levels get. */
    private float volW, briW;
    private final List<Integer> menuDoes = new ArrayList<Integer>();
    private int current = HOME;
    /** The texts are filled in only while the shell can be seen, and once when it comes up. */
    private boolean visible;

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent i) {
            refresh();
        }
    };

    /**
     * A shell on {@code edge}, {@code w} by {@code h} units, holding {@code items}. {@code right} says a start shell
     * is on the right of the screen, so its edge line faces the other way.
     */
    public Shell(Context c, Nav nav, String edge, List<String> items, boolean right, float w, float h) {
        super(c);
        this.c = c;
        this.nav = nav;
        boolean top = LayoutFile.TOP.equals(edge);
        wide = top || LayoutFile.BOTTOM.equals(edge);
        depth = wide ? h : w;
        // Flat and solid, with a thin line on the side facing the content.
        setBackgroundColor(Theme.CARD);
        View line = new View(c);
        line.setBackgroundColor(Theme.EDGE);
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int px = Math.max(1, Env.px(1.5f)), all = ViewGroup.LayoutParams.MATCH_PARENT;
        addView(line, wide ? new LayoutParams(all, px, top ? Gravity.BOTTOM : Gravity.TOP)
                : new LayoutParams(px, all, right ? Gravity.LEFT : Gravity.RIGHT));

        float[] places = LayoutFile.places(items, wide, wide ? w : h);
        for (int k = 0; k < items.size(); k++) {
            String item = items.get(k);
            float at = places[k];
            int n = LayoutFile.favourites(item);
            for (int i = 0; i < n; i++) favourites.add(slot(at + i * LayoutFile.SLOT, LayoutFile.SLOT));
            float len = LayoutFile.length(item, wide);
            if (n == 0) item(item, slot(at, len), len, wide ? LayoutFile.levelW(items, places, k) : depth - LayoutFile.GAP);
        }
        if (!menuBox.isEmpty()) {
            mark = new View(c);
            mark.setBackground(Shapes.chosen(22));
            select(current);
        }
        if (weather != null) Weather.load(c);
    }

    /** The box of one item, {@code len} along the shell from {@code at}, and the whole depth across it. */
    private FrameLayout slot(float at, float len) {
        return wide ? Stage.add(this, new FrameLayout(c), at, 0, len, depth)
                : Stage.add(this, new FrameLayout(c), 0, at, depth, len);
    }

    /** Fill the box of one item; {@code levelW} is the width a level's text gets in it. */
    private void item(String item, FrameLayout box, float len, float levelW) {
        float w = wide ? len : depth, h = wide ? depth : len, mid = h / 2;
        if (vol == null && item.startsWith("volume")) vol = Units.get(c).volume(c);
        int i = Arrays.asList(LayoutFile.ITEMS).indexOf(item);
        if (i >= 0 && i < DOES.length) {
            // A menu button: the whole box is the target, with the icon in the middle; the current screen's shows as
            // current. The mark and the icon tint move with select(), so one shell serves every screen.
            boolean on = DOES[i] == current;
            if (menuBox.isEmpty()) {
                menuW = w;
                menuH = h;
            }
            ImageView icon = Stage.add(box, Shapes.icon(c, ICON[i], on ? Theme.ACCENT : Theme.INK_2), (w - 28) / 2,
                    (h - 28) / 2, 28, 28);
            box.setSelected(on);
            menuBox.add(box);
            menuDoes.add(DOES[i]);
            menuIcon.add(icon);
            tappable(box, c.getString(LABEL[i]), DOES[i]);
        } else if ("clock".equals(item)) {
            // Along the top or bottom, the time over the date; down the side, the time alone.
            time = Stage.add(box, Words.text(c, wide ? 34 : 32, Words.medium, Theme.INK),
                0, wide ? mid - 30 : mid - 15, w, 36);
            if (wide) date = Stage.add(box, Words.text(c, 24, Words.regular, Theme.INK_2), 2, mid + 10, w, 32);
            else time.setGravity(Gravity.CENTER_HORIZONTAL);
        } else if ("weather".equals(item)) {
            // Along the top or bottom, the icon beside the temperature over the conditions; down the side, the icon
            // over the temperature.
            weather = Stage.add(box, new WeatherIcon(c), wide ? 0 : (w - 44) / 2, mid - (wide ? 22 : 30), wide ? 58 : 44,
                    wide ? 44 : 34);
            temp = Stage.add(box, ClockCard.tempView(c, wide ? 28 : 24), wide ? 66 : 0, wide ? mid - 32 : mid + 6,
                    wide ? w - 66 : w, 32);
            if (wide) cond = Stage.add(box, Words.text(c, 24, Words.regular, Theme.INK_2), 66, mid + 4, w - 66, 32);
            else temp.setGravity(Gravity.CENTER_HORIZONTAL);
        } else if ("links".equals(item)) {
            wifi = Stage.add(box, Shapes.icon(c, R.drawable.ic_wifi, Theme.INK), w / 2 - 28, mid - 12, 24, 24);
            bt = Stage.add(box, Shapes.icon(c, R.drawable.ic_bluetooth, Theme.INK), w / 2 + 4, mid - 12, 24, 24);
        } else if (item.startsWith("volume-")) {
            boolean up = "volume-up".equals(item);
            Stage.add(box, Shapes.icon(c, up ? R.drawable.ic_add : R.drawable.ic_remove, Theme.INK_2),
                (w - 28) / 2, (h - 28) / 2,
                    28, 28);
            tappable(box, c.getString(up ? R.string.cd_volume_up : R.string.cd_volume_down), up ? UP : DOWN);
        } else {
            boolean volume = "volume".equals(item);
            if (!volume) bri = Units.get(c).brightness((Activity) c);
            Stage.add(box, Shapes.icon(c, volume ? R.drawable.ic_volume : R.drawable.ic_brightness, Theme.INK_2),
                (w - 26) / 2,
                    mid - 26, 26, 26);
            TextView value = Stage.add(box, Words.text(c, 24, Words.medium, Theme.INK),
                (w - levelW) / 2, mid + 4, levelW, 32);
            value.setGravity(Gravity.CENTER_HORIZONTAL);
            if (volume) {
                volValue = value;
                volW = levelW;
            } else {
                briValue = value;
                briW = levelW;
            }
            tappable(box, c.getString(volume ? R.string.volume : R.string.brightness), volume ? VOLUME : BRIGHTNESS);
        }
    }

    /**
     * Mark {@code shown} as the current screen, so its menu button shows as current on this screen too. The arcade is
     * opened from All Apps when this shell has no button for it, so then All Apps shows as current.
     */
    public void select(int shown) {
        int screen = shown == ARCADE && !menuDoes.contains(ARCADE) ? APPS : shown;
        current = screen;
        for (int i = 0; i < menuBox.size(); i++) {
            boolean on = menuDoes.get(i) == screen;
            menuBox.get(i).setSelected(on);
            menuIcon.get(i).setImageTintList(ColorStateList.valueOf(on ? Theme.ACCENT : Theme.INK_2));
            if (on && mark != null && mark.getParent() != menuBox.get(i)) {
                if (mark.getParent() != null) ((ViewGroup) mark.getParent()).removeView(mark);
                menuBox.get(i).addView(mark, 0, Stage.at((menuW - 56) / 2, (menuH - 56) / 2, 56, 56));
            }
        }
    }

    /** Make a box a target that does {@code does} when tapped, and say what it is. */
    private void tappable(FrameLayout box, String label, int does) {
        box.setContentDescription(label);
        box.setTag(does);
        Shapes.pressable(box, 22);
        box.setOnClickListener(this);
    }

    @Override public void onClick(View v) {
        int does = (Integer) v.getTag();
        if (does == MAPS) Menu.maps(c);
        else if (does == MUSIC) Menu.music(c);
        else if (does == VOLUME || does == BRIGHTNESS) open(does == VOLUME);
        else if (does == DOWN || does == UP) step(does == UP);
        else if (does >= FAVOURITE) Apps.get(c).launch(c, Shortcuts.get(c, does - FAVOURITE));
        else nav.go(does);
    }

    /** Move the volume as a tap at that end of its slider does: one step from where it is, or is on its way to. */
    private void step(boolean up) {
        vol.set(Steps.tap(vol.get(), up ? 1 : 0, vol.stepSize()));
        vol.release();
        showLevels();
    }

    private void open(boolean volume) {
        dialog = LevelPopup.of(getContext(), volume, volume ? vol : bri);
        dialog.setOnDismissListener(this);
        Dialogs.show(getContext(), dialog);
    }

    @Override public void onDismiss(DialogInterface d) {
        dialog = null;
        showLevels();
    }

    /** A level changed: show it, and move the open dialog to the new level. */
    @Override public void run() {
        showLevels();
        if (dialog != null) dialog.pull();
    }

    private void showLevels() {
        if (!visible) return;
        if (volValue != null) Words.textIn(volValue, Math.round(vol.get() * 100) + "%", 24, volW);
        if (briValue != null) Words.textIn(briValue, Math.round(bri.get() * 100) + "%", 24, briW);
    }

    /** Show the Shortcuts card's apps in its order ({@link ShortcutSlots#favourites}), then blank room. */
    private void showFavourites() {
        float w = wide ? LayoutFile.SLOT : depth, h = wide ? depth : LayoutFile.SLOT;
        int[] slots = ShortcutSlots.favourites(Shortcuts.holds(c), favourites.size());
        for (int i = 0; i < slots.length; i++) {
            FrameLayout box = favourites.get(i);
            box.removeAllViews();
            Apps.App a = Shortcuts.get(c, slots[i]);
            box.setVisibility(a != null ? VISIBLE : INVISIBLE);
            if (a == null) continue;
            ShortcutsCard.showIcon(Stage.add(box, new ImageView(c), (w - 44) / 2, (h - 44) / 2, 44, 44), a);
            tappable(box, a.label, FAVOURITE + slots[i]);
        }
    }

    private void refresh() {
        if (!visible) return;
        Date now = new Date();
        if (time != null) Words.textIn(time, Clock.time(c, now), wide ? 34 : 32,
                wide ? LayoutFile.CLOCK_WIDE : depth - LayoutFile.GAP);
        if (date != null) Words.textIn(date, Clock.shortDate(c, now), 24, LayoutFile.length("clock", true));
        if (wifi != null) Menu.links(c, wifi, bt);
        showWeather();
        if (weather != null) ClockCard.askWeather(this);
    }

    private void showWeather() {
        if (!visible || weather == null) return;
        temp.setText(ClockCard.tempText());
        if (cond != null) Words.textIn(cond, ClockCard.condText(c), 24, LayoutFile.length("weather", true) - 66);
        weather.invalidate();
    }

    @Override public void onLocation(Location l) {
        ClockCard.askWeather(this);
    }

    @Override public void onAppsChanged() {
        showFavourites();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        showFavourites();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        c.registerReceiver(rx, Menu.filter());
        if (weather != null) {
            Weather.add(weatherChanged);
            Loc.get(c).add(this);
        }
        if (vol != null) vol.watch(this);
        if (bri != null) bri.watch(this);
        if (!favourites.isEmpty()) {
            Apps.get(c).add(this);
            Shortcuts.prefs(c).registerOnSharedPreferenceChangeListener(this);
            showFavourites();
        }
    }

    /** Home and the other screens each keep a shell of their own; the one that comes up shows things as they are now. */
    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        refresh();
        showLevels();
    }

    @Override protected void onDetachedFromWindow() {
        c.unregisterReceiver(rx);
        Weather.remove(weatherChanged);
        Loc.get(c).remove(this);
        if (vol != null) vol.unwatch();
        if (bri != null) bri.unwatch();
        Apps.get(c).remove(this);
        Shortcuts.prefs(c).unregisterOnSharedPreferenceChangeListener(this);
        if (dialog != null) dialog.dismiss();
        super.onDetachedFromWindow();
    }
}
