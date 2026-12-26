package io.github.eatheun.broady.cards;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Date;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Weather;
import io.github.eatheun.broady.ui.Ui;

/** The top-left card: the large clock, the date, and the weather at the current location. */
public final class ClockCard extends FrameLayout implements Loc.Listener {
    private final TextView time, date, city, temp, cond;
    private final WeatherIcon icon;

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            refresh();
        }
    };
    private final Runnable weatherChanged = this::showWeather;
    private boolean visible;

    public ClockCard(Context c) {
        super(c);
        setBackground(Ui.card());
        time = Ui.add(this, Ui.text(c, 100, Ui.bold, Ui.TEXT), 28, 18, 370, 108);
        time.setLetterSpacing(-0.03f);
        date = Ui.add(this, Ui.text(c, 24, Ui.medium, Ui.TEXT), 32, 126, 360, 36);
        icon = Ui.add(this, new WeatherIcon(c), 24, 166, 116, 90);
        city = Ui.add(this, Ui.text(c, 24, Ui.medium, Ui.TEXT), 158, 170, 230, 32);
        temp = Ui.add(this, tempView(c, 46), 156, 194, 230, 52);
        cond = Ui.add(this, Ui.text(c, 24, Ui.regular, Ui.TEXT), 158, 240, 230, 32);
        Weather.load(c);
    }

    /** The texts are filled in only while the card can be seen, and once when it comes up. */
    private void refresh() {
        if (!visible) return;
        showTime();
        showWeather();
        askWeather(this);
    }

    private void showTime() {
        Date now = new Date();
        Ui.textIn(time, Clock.time(getContext(), now), 100, 370);
        Ui.textIn(date, Clock.date(getContext(), now), 24, 360);
    }

    private void showWeather() {
        if (!visible) return;
        Weather.Result w = Weather.now();
        Ui.textIn(city, w != null && w.city != null ? w.city : getContext().getString(R.string.weather_city), 24, 230);
        Ui.textIn(temp, tempText(), 46, 230);
        Ui.textIn(cond, condText(getContext()), 24, 230);
        icon.invalidate();
    }

    /** Ask for the weather at the last position, if it is due, while {@code v}, which shows it, is on screen. */
    static void askWeather(View v) {
        Context c = v.getContext();
        if (v.isShown()) Weather.update(c, Loc.get(c).last(), Env.locale(c));
    }

    /** A view for the temperature. It reads left to right in every language, so a minus sign stays in front. */
    static TextView tempView(Context c, float size) {
        TextView t = Ui.text(c, size, Ui.bold, Ui.TEXT);
        t.setTextDirection(TEXT_DIRECTION_LTR);
        return t;
    }

    /** The temperature, or "--°" while there is none to show. */
    static String tempText() {
        Weather.Result w = Weather.now();
        return w != null ? w.temp + "°" : "--°";
    }

    /** What the weather is, or why there is none: location is off, there is no fix, or the weather itself did not come. */
    static String condText(Context c) {
        Weather.Result w = Weather.now();
        String key = w != null ? Weather.descKey(w.code) : null;
        return c.getString(key != null ? weatherRes(key) : !Loc.allowed(c) ? R.string.weather_allow_location
                : Loc.get(c).live() ? R.string.weather_none : R.string.weather_waiting_gps);
    }

    /** The weather key from {@link Weather#descKey} to its string resource. */
    private static int weatherRes(String key) {
        switch (key) {
            case "clear": return R.string.weather_clear;
            case "partly": return R.string.weather_partly;
            case "fog": return R.string.weather_fog;
            case "drizzle": return R.string.weather_drizzle;
            case "rain_light": return R.string.weather_rain_light;
            case "rain_moderate": return R.string.weather_rain_moderate;
            case "rain_heavy": return R.string.weather_rain_heavy;
            case "rain": return R.string.weather_rain;
            case "snow": return R.string.weather_snow;
            case "thunder": return R.string.weather_thunder;
            default: return R.string.weather_cloudy;
        }
    }

    @Override public void onLocation(Location l) {
        askWeather(this);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getContext().registerReceiver(tick, Clock.filter());
        Weather.add(weatherChanged);
        Loc.get(getContext()).add(this);
    }

    /** What the card says may be old by the time it is on screen again, such as after location was allowed elsewhere. */
    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        refresh();
    }

    @Override protected void onDetachedFromWindow() {
        getContext().unregisterReceiver(tick);
        Weather.remove(weatherChanged);
        Loc.get(getContext()).remove(this);
        super.onDetachedFromWindow();
    }
}
