package io.github.eatheun.broady.cards;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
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
            showTime();
        }
    };

    public ClockCard(Context c) {
        super(c);
        setBackground(Ui.card());
        time = Ui.add(this, Ui.text(c, 100, Ui.bold, Ui.TEXT), 28, 18, 370, 108);
        time.setLetterSpacing(-0.03f);
        date = Ui.add(this, Ui.text(c, 23, Ui.medium, Ui.TEXT), 32, 126, 360, 30);
        icon = Ui.add(this, new WeatherIcon(c), 24, 166, 116, 90);
        city = Ui.add(this, Ui.text(c, 18, Ui.medium, Ui.TEXT), 158, 170, 230, 24);
        temp = Ui.add(this, Ui.text(c, 46, Ui.bold, Ui.TEXT), 156, 194, 230, 52);
        temp.setTextDirection(TEXT_DIRECTION_LTR);
        cond = Ui.add(this, Ui.text(c, 18, Ui.regular, Ui.TEXT), 158, 240, 230, 24);
        Weather.load(c);
        showTime();
        showWeather();
    }

    private void showTime() {
        Date now = new Date();
        time.setText(Clock.time(getContext(), now));
        date.setText(Clock.date(getContext(), now));
    }

    private void showWeather() {
        boolean has = Weather.temp != Weather.NO_TEMP;
        city.setText(Weather.city != null ? Weather.city : getContext().getString(R.string.weather_city));
        temp.setText(has ? Weather.temp + "°" : "--°");
        String key = Weather.descKey();
        int text = key != null ? weatherRes(key)
                : Loc.allowed(getContext()) ? R.string.weather_waiting_gps : R.string.weather_allow_location;
        Ui.textIn(cond, getContext().getString(text), 18, 230);
        icon.invalidate();
    }

    /** The weather key from {@link Weather#descKey()} to its string resource. */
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
        Weather.update(getContext(), l, Env.locale(getContext()), this::showWeather);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getContext().registerReceiver(tick, Clock.filter());
        Loc.get(getContext()).add(this);
        showTime();
    }

    @Override protected void onDetachedFromWindow() {
        getContext().unregisterReceiver(tick);
        Loc.get(getContext()).remove(this);
        super.onDetachedFromWindow();
    }
}
