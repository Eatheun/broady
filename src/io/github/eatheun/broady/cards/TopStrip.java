package io.github.eatheun.broady.cards;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.location.Location;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Date;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Weather;
import io.github.eatheun.broady.units.Units;
import io.github.eatheun.broady.ui.Ui;

/**
 * The strip across the top of Home: the menu, the clock and date, the weather, and the link status.
 *
 * <p>Design A puts the menu here instead of down the side, because on a wide head unit the side of
 * the screen is the furthest place from a driving thumb. All Apps and Settings keep their side menu;
 * this strip is Home only.</p>
 */
public final class TopStrip extends FrameLayout implements Loc.Listener {

    /** The screens the menu can go to, matching what the side menu offers. */
    public interface Nav {
        void go(int screen);
    }

    private static final int HOME = 0, APPS = 1, SETTINGS = 2;

    /** Where each menu button sits, and the gap between them. */
    private static final float[] SLOT_X = {25f, 87f, 149f, 211f, 273f};

    private final ImageView[] icons = new ImageView[SLOT_X.length];
    private final FrameLayout[] boxes = new FrameLayout[SLOT_X.length];
    private final TextView time, date, temp, cond;
    private final WeatherIcon weather;
    private final ImageView wifi, bt;
    private final TextView volValue, briValue;
    /** The two levels the buttons show and the dialog changes; one of each, so the dialog and the strip agree. */
    private final SliderCard.Source vol, bri;
    private LevelDialog dialog;
    private final Runnable levels = () -> {
        showLevels();
        if (dialog != null) dialog.pull();
    };
    private final Context c;

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent i) {
            refresh();
        }
    };

    public TopStrip(Context c, final Nav nav) {
        super(c);
        this.c = c;
        vol = Units.get(c).volume(c);
        bri = Units.get(c).brightness((Activity) c);

        button(c, 0, R.drawable.ic_home, c.getString(R.string.nav_home), v -> nav.go(HOME));
        button(c, 1, R.drawable.ic_pin, c.getString(R.string.nav_maps), v -> launch(Apps.MAPS));
        button(c, 2, R.drawable.ic_music, c.getString(R.string.nav_music), v -> {
            if (!Media.openPlayer(getContext()))
                Toast.makeText(getContext(), getContext().getString(R.string.toast_no_music_player), Toast.LENGTH_SHORT).show();
        });
        button(c, 3, R.drawable.ic_grid, c.getString(R.string.nav_apps), v -> nav.go(APPS));
        button(c, 4, R.drawable.ic_gear, c.getString(R.string.nav_settings), v -> nav.go(SETTINGS));
        select(HOME);

        View line = new View(c);
        line.setBackgroundColor(Ui.LINE);
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        Ui.add(this, line, 390, 16, 1.5f, 42);

        time = Ui.add(this, Ui.text(c, 34, Ui.medium, Ui.TEXT), 414, 12, 200, 40);
        date = Ui.add(this, Ui.text(c, 14, Ui.regular, Ui.TEXT2), 416, 50, 200, 20);

        weather = Ui.add(this, new WeatherIcon(c), 640, 18, 58, 44);
        temp = Ui.add(this, Ui.text(c, 28, Ui.bold, Ui.TEXT), 706, 14, 150, 34);
        cond = Ui.add(this, Ui.text(c, 14, Ui.regular, Ui.TEXT2), 706, 48, 180, 20);

        volValue = levelButton(c, 900, 108, R.drawable.ic_volume, c.getString(R.string.volume), 56, true);
        briValue = levelButton(c, 1014, 116, R.drawable.ic_brightness, c.getString(R.string.brightness), 68, false);
        showLevels();

        wifi = Ui.add(this, Ui.icon(c, R.drawable.ic_wifi, Ui.TEXT), 1144, 25, 24, 24);
        bt = Ui.add(this, Ui.icon(c, R.drawable.ic_bluetooth, Ui.TEXT), 1180, 25, 24, 24);

        Weather.load(c);
        refresh();
    }

    private void button(Context c, int slot, int res, String label, View.OnClickListener onClick) {
        FrameLayout box = Ui.add(this, new FrameLayout(c), SLOT_X[slot] - 13, 11, 52, 52);
        icons[slot] = Ui.add(box, Ui.icon(c, res, Ui.TEXT2), 13, 13, 26, 26);
        box.setOnClickListener(onClick);
        box.setContentDescription(label);
        Ui.pressable(box, 22);
        boxes[slot] = box;
    }

    void select(int screen) {
        for (int i = 0; i < SLOT_X.length; i++) {
            boolean on = i == 0 ? screen == HOME : i == 3 ? screen == APPS : i == 4 ? screen == SETTINGS : false;
            boxes[i].setSelected(on);
            boxes[i].setBackground(on ? Ui.glass(22, Ui.SELECT_T, Ui.SELECT_B) : null);
            icons[i].setImageTintList(ColorStateList.valueOf(on ? Ui.SELECT_FG : Ui.TEXT2));
        }
    }

    /** One top-strip button that opens the level dialog for volume or brightness. */
    private TextView levelButton(Context c, float x, float w, int res, String label, float valueW, final boolean volume) {
        FrameLayout box = Ui.add(this, new FrameLayout(c), x, 11, w, 52);
        Ui.add(box, Ui.icon(c, res, Ui.TEXT2), 14, 13, 26, 26);
        TextView v = Ui.add(box, Ui.text(c, 20, Ui.medium, Ui.TEXT), 48, 14, valueW, 26);
        box.setContentDescription(label);
        Ui.pressable(box, 22);
        box.setOnClickListener(ev -> open(volume));
        return v;
    }

    private void open(boolean volume) {
        dialog = LevelDialog.show((Activity) getContext(), volume, volume ? vol : bri);
        dialog.setOnDismissListener(d -> {
            dialog = null;
            showLevels();
        });
    }

    private void showLevels() {
        volValue.setText(Math.round(vol.get() * 100) + "%");
        briValue.setText(Math.round(bri.get() * 100) + "%");
    }

    private void launch(String[] pkgs) {
        if (!Apps.get(getContext()).launchAny(getContext(), pkgs))
            Toast.makeText(getContext(), getContext().getString(R.string.toast_app_not_installed), Toast.LENGTH_SHORT).show();
    }

    @SuppressWarnings("deprecation")
    private void refresh() {
        time.setText(Clock.time(c, new Date()));
        date.setText(Clock.date(c, new Date()));
        showWeather();
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        boolean wifiOn = ni != null && ni.isConnected() && ni.getType() == ConnectivityManager.TYPE_WIFI;
        wifi.setImageTintList(ColorStateList.valueOf(wifiOn ? Ui.TEXT : Ui.OFF));
        boolean btOn = false;
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            btOn = ba != null && ba.isEnabled();
        } catch (RuntimeException ignored) { }
        bt.setImageTintList(ColorStateList.valueOf(btOn ? Ui.TEXT : Ui.OFF));
    }

    private void showWeather() {
        boolean has = Weather.temp != Weather.NO_TEMP;
        temp.setText(has ? Weather.temp + "°" : "--°");
        String key = Weather.descKey();
        int text = key != null ? ClockCard.weatherRes(key)
                : Loc.allowed(c) ? R.string.weather_waiting_gps : R.string.weather_allow_location;
        cond.setText(c.getString(text));
        weather.invalidate();
    }

    @Override public void onLocation(Location l) {
        Weather.update(c, l, Env.locale(c), this::showWeather);
    }

    @SuppressWarnings("deprecation")
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter f = Clock.filter();
        f.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        c.registerReceiver(rx, f);
        Loc.get(c).add(this);
        vol.watch(levels);
        bri.watch(levels);
        refresh();
        showLevels();
    }

    @Override protected void onDetachedFromWindow() {
        c.unregisterReceiver(rx);
        Loc.get(c).remove(this);
        vol.unwatch();
        bri.unwatch();
        if (dialog != null) dialog.dismiss();
        super.onDetachedFromWindow();
    }
}