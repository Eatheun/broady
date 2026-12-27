package io.github.eatheun.broady.cards;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Reading;
import io.github.eatheun.kit.SliderPopup;
import io.github.eatheun.kit.Steps;
import io.github.eatheun.kit.Style;

/**
 * The shell: the one bar, on every screen, a card along the edge the layout names, with the items it lists in order: the
 * buttons from the start of that edge, and the clock, weather, levels and status that follow them at its end
 * ({@link LayoutFile#places}). Each item takes the length {@link LayoutFile#length} gives it, the same length the layout
 * check counted, so the items never run past the shell.
 *
 * <p>The items are the menu (home, maps, music, apps, arcade, settings), the clock, the weather, the volume and brightness
 * levels, which open their slider, a minus and a plus that move the volume one step for each tap, the WiFi and
 * Bluetooth status, and favourites: the Shortcuts card's apps. Every item is one button long but the clock, the weather
 * along the top or bottom, and the favourites. A minus, the volume and a plus next to each other are joined by a groove.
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
    /** The items a groove joins when they stand next to each other. */
    private static final List<String> JOINED = Arrays.asList("volume-down", "volume", "volume-up");

    /** The least room for the time and the date side by side, and what of it the time and the gap after it take, in units. */
    private static final float ONE_LINE = 330, TIME_W = 150;
    /** The sizes of the icons in units: a favourite, the weather, and a status. */
    private static final float APP = 56, WEATHER = 40, LINK = 26;
    /** Where the texts beside the weather's icon start, in units. */
    private static final float WEATHER_TEXT = WEATHER + 10;

    private final Context c;
    private final Nav nav;
    private final boolean wide;
    /** How far it reaches from the edge of the screen it is on, without its gap to that. */
    private final float depth;
    private TextView time, date, temp, cond;
    /** The room of the time and of the date. */
    private float timeW, dateW;
    private Reading volume, brightness;
    private WeatherIcon weather;
    private final Runnable weatherChanged = this::showWeather;
    private ImageView wifi, bt;
    /** The two levels the buttons show and the dialog changes; one of each, so the dialog and the shell agree. */
    private SliderCard.Source vol, bri;
    private SliderPopup dialog;
    private final List<ImageView> favourites = new ArrayList<ImageView>();
    /** The menu buttons, each with the screen or the app it opens as its tag. */
    private final List<Button> menu = new ArrayList<Button>();
    /** The texts are filled in only while the shell can be seen, and once when it comes up. */
    private boolean visible;

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent i) {
            refresh();
        }
    };

    /** A shell on {@code edge}, {@code w} by {@code h} units, holding {@code items}. */
    public Shell(Context c, Nav nav, String edge, List<String> items, float w, float h) {
        super(c);
        this.c = c;
        this.nav = nav;
        wide = !LayoutFile.START.equals(edge);
        depth = wide ? h : w;
        setBackground(Plate.card(Theme.style));

        float[] places = LayoutFile.places(items, wide, wide ? w : h);
        int joined = Collections.indexOfSubList(items, JOINED);
        if (joined >= 0) {
            View groove = new View(c);
            groove.setBackground(Plate.groove(Theme.style, !wide));
            put(groove, places[joined], JOINED.size() * LayoutFile.SLOT, Style.TOUCH);
        }
        for (int k = 0; k < items.size(); k++) {
            String item = items.get(k);
            for (int i = 0; i < LayoutFile.favourites(item); i++) {
                ImageView v = put(new ImageView(c), places[k] + i * LayoutFile.SLOT, LayoutFile.SLOT, Style.TOUCH);
                v.setBackground(Plate.bare(Theme.style, Style.BUTTON_CORNER));
                favourites.add(v);
            }
            if ("clock".equals(item)) clock(places, k);
            else item(item, places[k], joined >= 0 && k == joined + 1);
        }
        select(HOME);
        if (weather != null) Weather.load(c);
    }

    /** Place a view {@code len} units along the shell from {@code at}, and {@code across} units in the middle of its depth. */
    private <T extends View> T put(T v, float at, float len, float across) {
        float in = (depth - across) / 2;
        return wide ? Stage.add(this, v, at, in, len, across) : Stage.add(this, v, in, at, across, len);
    }

    /** Put up any item but the clock and the favourites; {@code low} for the volume between its minus and its plus. */
    private void item(String item, float at, boolean low) {
        if (vol == null && item.startsWith("volume")) vol = Units.get(c).volume(c);
        int i = Arrays.asList(LayoutFile.ITEMS).indexOf(item);
        if (i < DOES.length && i >= 0) {
            menu.add(button(at, ICON[i], LABEL[i], DOES[i]).quiet());
        } else if ("weather".equals(item)) {
            weather(at);
        } else if ("links".equals(item)) {
            wifi = link(R.drawable.ic_wifi, at, -1);
            bt = link(R.drawable.ic_bluetooth, at, 1);
        } else if ("volume-up".equals(item)) {
            button(at, R.drawable.ic_add, R.string.cd_volume_up, UP);
        } else if ("volume-down".equals(item)) {
            button(at, R.drawable.ic_remove, R.string.cd_volume_down, DOWN);
        } else if ("volume".equals(item)) {
            volume = level(at, R.drawable.ic_volume, R.string.volume, VOLUME, low);
        } else if ("brightness".equals(item)) {
            bri = Units.get(c).brightness((Activity) c);
            brightness = level(at, R.drawable.ic_brightness, R.string.brightness, BRIGHTNESS, false);
        }
    }

    private Button button(float at, int icon, int label, int does) {
        Button b = Button.icon(c, Theme.style, Button.Kind.BARE, c.getDrawable(icon), c.getString(label)).drawn(Style.MID);
        return tappable(put(b, at, LayoutFile.SLOT, Style.TOUCH), does);
    }

    private Reading level(float at, int icon, int label, int does, boolean low) {
        Reading r = new Reading(c, Theme.style, c.getDrawable(icon), c.getString(label), low);
        return tappable(put(r, at, LayoutFile.SLOT, Style.TOUCH), does);
    }

    /**
     * The time and the date: side by side where there is room, else the time over the date, in the middle of the room
     * between the items beside the clock, or at the end of the shell when it is the last one. Down the side, the time alone.
     */
    private void clock(float[] places, int k) {
        float w = wide ? LayoutFile.clockW(places, k) : depth;
        boolean line = w >= ONE_LINE, last = k == places.length - 1;
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(line ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        box.setGravity(wide ? line ? Gravity.CENTER_VERTICAL : Stage.start() : Gravity.CENTER_HORIZONTAL);
        timeW = wide ? line ? TIME_W : w : w - 8;
        time = Words.text(c, wide ? TurnBox.DRIVING : 28, Words.medium, Theme.INK);
        box.addView(time);
        if (wide) {
            dateW = line ? w - TIME_W : w;
            date = Words.text(c, TurnBox.OTHER, Words.regular, Theme.INK_2);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (line) at.setMarginStart(Env.px(12));
            box.addView(date, at);
        }
        FrameLayout room = put(new FrameLayout(c), places[k], wide ? w : LayoutFile.CLOCK_TALL, depth);
        room.addView(box, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL | (wide && last ? Gravity.END : Gravity.CENTER_HORIZONTAL)));
    }

    /**
     * Along the top or bottom, the icon beside the temperature over the conditions; down the side, the icon over the
     * temperature.
     */
    private void weather(float at) {
        float in = (depth - 68) / 2;
        weather = new WeatherIcon(c);
        temp = ClockCard.tempView(c, wide ? TurnBox.DRIVING : TurnBox.OTHER);
        if (wide) {
            put(weather, at, WEATHER, WEATHER);
            float w = LayoutFile.WEATHER_WIDE - WEATHER_TEXT;
            Stage.add(this, temp, at + WEATHER_TEXT, in, w, 38);
            cond = Stage.add(this, Words.text(c, TurnBox.OTHER, Words.regular, Theme.INK_2), at + WEATHER_TEXT, in + 36, w, 32);
        } else {
            put(weather, at + 2, WEATHER, WEATHER);
            put(temp, at + 44, 30, depth);
            temp.setGravity(Gravity.CENTER_HORIZONTAL);
        }
    }

    /** One of the two status icons, on this side of the middle of their item. */
    private ImageView link(int icon, float at, int side) {
        float middle = LayoutFile.SLOT / 2 + side * (LINK / 2 + 4), x = (wide ? at : (depth - LayoutFile.SLOT) / 2) + middle - LINK / 2;
        float y = wide ? (depth - LINK) / 2 : at + (LayoutFile.SLOT - LINK) / 2;
        return Stage.add(this, Shapes.icon(c, icon, Theme.INK), x, y, LINK, LINK);
    }

    /**
     * Mark {@code shown} as the current screen, so its menu button shows as current on this screen too. The arcade is
     * opened from All Apps when this shell has no button for it, so then All Apps shows as current.
     */
    public void select(int shown) {
        boolean has = false;
        for (Button b : menu) has |= b.getTag().equals(shown);
        int screen = shown == ARCADE && !has ? APPS : shown;
        for (Button b : menu) b.setSelected(b.getTag().equals(screen));
    }

    /** Make a view do {@code does} when it is tapped. */
    private <T extends View> T tappable(T v, int does) {
        v.setTag(does);
        v.setOnClickListener(this);
        return v;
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
        if (volume != null) volume.show(vol.get());
        if (brightness != null) brightness.show(bri.get());
    }

    /** Show the Shortcuts card's apps in its order ({@link ShortcutSlots#favourites}), then blank room. */
    private void showFavourites() {
        int[] slots = ShortcutSlots.favourites(Shortcuts.holds(c), favourites.size());
        for (int i = 0; i < slots.length; i++) {
            ImageView v = favourites.get(i);
            Apps.App a = Shortcuts.get(c, slots[i]);
            v.setVisibility(a != null ? VISIBLE : INVISIBLE);
            if (a == null) continue;
            ShortcutsCard.showIcon(v, a, (Style.TOUCH - APP) / 2);
            v.setContentDescription(a.label);
            tappable(v, FAVOURITE + slots[i]);
        }
    }

    private void refresh() {
        if (!visible) return;
        Date now = new Date();
        if (time != null) Words.textIn(time, Clock.time(c, now), wide ? TurnBox.DRIVING : 28, timeW);
        if (date != null) Words.textIn(date, Clock.shortDate(c, now), TurnBox.OTHER, dateW);
        if (wifi != null) Menu.links(c, wifi, bt);
        showWeather();
        if (weather != null) ClockCard.askWeather(this);
    }

    private void showWeather() {
        if (!visible || weather == null) return;
        temp.setText(ClockCard.tempText());
        if (cond != null) Words.textIn(cond, ClockCard.condText(c), TurnBox.OTHER, LayoutFile.WEATHER_WIDE - WEATHER_TEXT);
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
