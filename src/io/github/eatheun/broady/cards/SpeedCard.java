package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Typeface;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.core.NotifText;
import io.github.eatheun.broady.ui.Ui;

/**
 * The speed and destination panel: the GPS speedometer beside where the navigation app wants you
 * to be. It floats over the map, so it carries no map of its own. Tap it to open the navigation app.
 *
 * <p>The speedometer can be hidden in Settings; the panel then gives its whole width to the
 * destination.</p>
 */
public final class SpeedCard extends FrameLayout implements Loc.Listener, Nav.Listener {
    /** Where the destination and the hint end, short of the panel's right edge. */
    private static final float RIGHT = 254;
    /** The destination starts level with the pin and wraps down to the hint. */
    private static final float PLACE_Y = 28, PLACE_H = 58;
    /** What the navigation app says about the trip takes the hint's room too. */
    private static final float TRIP_H = 106;
    private final SpeedGauge gauge;
    private final TextView place, hint;
    private final float placeW, placeH, hintW;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean visible;

    /** GPS fixes can stop arriving (a tunnel, basement parking): show the speed as unknown without waiting for a new one. */
    private final Runnable stale = new Runnable() {
        @Override public void run() {
            if (gauge != null) gauge.setSpeed(Loc.get(getContext()).speedKmh());
            if (visible && gauge != null) h.postDelayed(this, 2000);
        }
    };

    public SpeedCard(Context c) {
        super(c);
        setBackground(Ui.over(21));
        float x = 122;
        if (Ui.showSpeed(c)) {
            FrameLayout well = Ui.add(this, new FrameLayout(c), 10, 12, 96, 96);
            well.setBackground(Ui.inner());
            gauge = Ui.add(well, new SpeedGauge(c), 0, 0, 96, 96);
        } else {
            gauge = null;
            x = 16;
        }
        Ui.add(this, Ui.icon(c, R.drawable.ic_pin, Ui.TEXT), x, 32, 20, 20);
        placeW = RIGHT - (x + 26);
        place = Ui.text(c, 24, Ui.medium, Ui.TEXT);
        place.setSingleLine(false);
        place.setMaxLines(2);
        Ui.add(this, place, x + 26, PLACE_Y, placeW, PLACE_H);
        placeH = Ui.boxH(place);
        place.getLayoutParams().height += Env.px(TRIP_H - PLACE_H);
        hintW = RIGHT - x;
        hint = Ui.add(this, Ui.text(c, 24, Ui.regular, Ui.TEXT2), x, 86, hintW, 48);
        hint.setSingleLine(false);
        hint.setMaxLines(2);
        Ui.pressable(this, 21);
        setOnClickListener(v -> TurnCard.open(getContext()));
        show();
    }

    private void show() {
        Context c = getContext();
        String foot, spoken;
        boolean trip = Nav.active && Nav.footer != null;
        if (Nav.active) {
            foot = trip ? NotifText.trip(Nav.footer, t -> Ui.fits(place, t, 24, placeW, TRIP_H))
                    : c.getString(R.string.nav_active_short);
            spoken = Ui.spoken(Nav.footer, c.getString(R.string.nav_active_footer));
        } else {
            boolean allowed = Media.allowed(c);
            foot = c.getString(allowed ? R.string.nav_off_short : R.string.nav_need_notif_short);
            spoken = c.getString(allowed ? R.string.nav_off_footer : R.string.nav_need_notif);
        }
        Ui.textIn(place, foot, 24, placeW, trip ? Ui.boxH(place) : placeH);
        hint.setVisibility(trip ? GONE : VISIBLE);
        Ui.textIn(hint, c.getString(R.string.nav_hint), 24, hintW, 48);
        setContentDescription(spoken);
    }

    @Override public void onLocation(Location l) {
        if (gauge != null) gauge.setSpeed(Loc.get(getContext()).speedKmh());
    }

    @Override public void onNavChanged() {
        show();
    }

    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        h.removeCallbacks(stale);
        if (v) {
            h.post(stale);
            show();
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Loc.get(getContext()).add(this);
        Nav.add(this);
        show();
    }

    @Override protected void onDetachedFromWindow() {
        Loc.get(getContext()).remove(this);
        Nav.remove(this);
        h.removeCallbacks(stale);
        super.onDetachedFromWindow();
    }
}