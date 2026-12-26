package io.github.eatheun.broady.cards;

import android.content.Context;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import io.github.eatheun.broady.R;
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
    private final SpeedGauge gauge;
    private final View pin;
    private final TextView place, hint, trip;
    private final float placeW, hintW, tripH;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean visible;
    /** The trip text shown last, as the navigation app sent it: a new distance to the turn leaves it as it is. */
    private String tripOf;

    /** GPS fixes can stop arriving (a tunnel, basement parking): show the speed as unknown without waiting for a new one. */
    private final Runnable stale = new Runnable() {
        @Override public void run() {
            showSpeed();
            if (visible && gauge != null) h.postDelayed(this, 2000);
        }
    };

    /** A speed card of {@code w} by {@code h} units; the layout check keeps it at least 264 by 140. */
    public SpeedCard(Context c, float w, float h) {
        super(c);
        setBackground(Ui.over(21));
        float x = 16;
        if (Ui.showSpeed(c)) {
            float box = Dial.box(w, h);
            FrameLayout well = Ui.add(this, new FrameLayout(c), 10, (h - box) / 2, box, box);
            well.setBackground(Ui.inner());
            gauge = Ui.add(well, new SpeedGauge(c), 0, 0, box, box);
            x = 10 + box + 12;
        } else {
            gauge = null;
        }
        // Without a trip: the pin and up to two lines beside it, and the hint under them, in the middle of the height.
        float top = (h - 140) / 2;
        pin = Ui.add(this, Ui.icon(c, R.drawable.ic_pin, Ui.TEXT), x, top + 32, 20, 20);
        hintW = w - x - 10;
        placeW = hintW - 26;
        place = Ui.text(c, TurnBox.OTHER, Ui.medium, Ui.TEXT);
        place.setSingleLine(false);
        place.setMaxLines(2);
        Ui.add(this, place, x + 26, top + 28, placeW, 58);
        hint = Ui.add(this, Ui.text(c, TurnBox.OTHER, Ui.regular, Ui.TEXT2), x, top + 86, hintW, 48);
        hint.setSingleLine(false);
        hint.setMaxLines(2);
        // What the navigation app says about the trip takes the room of all three.
        tripH = h - 24;
        trip = Ui.text(c, TurnBox.DRIVING, Ui.medium, Ui.TEXT);
        trip.setSingleLine(false);
        trip.setGravity(Ui.textStart() | Gravity.CENTER_VERTICAL);
        addView(trip, Ui.at(x, 12, hintW, tripH));
        Ui.pressable(this, 21);
        setOnClickListener(v -> TurnCard.open(getContext()));
    }

    private void showSpeed() {
        if (visible && gauge != null) gauge.setSpeed(Loc.get(getContext()).speedKmh());
    }

    /** The texts are filled in only while the card can be seen, and once when it comes up. */
    private void show() {
        if (!visible) return;
        Context c = getContext();
        boolean on = Nav.active && Nav.footer != null, allowed = Nav.active || Media.allowed(c);
        trip.setVisibility(on ? VISIBLE : GONE);
        pin.setVisibility(on ? GONE : VISIBLE);
        place.setVisibility(on ? GONE : VISIBLE);
        hint.setVisibility(on ? GONE : VISIBLE);
        if (on && !Nav.footer.equals(tripOf)) {
            tripOf = Nav.footer;
            Ui.textIn(trip, NotifText.tripLines(Nav.footer, t -> Ui.fits(trip, t, TurnBox.DRIVING, hintW, tripH)),
                    TurnBox.DRIVING, hintW, tripH, true);
        }
        if (!on) {
            Ui.textIn(place, c.getString(Nav.active ? R.string.nav_active_short : allowed ? R.string.nav_off_short
                    : R.string.nav_need_notif_short), TurnBox.OTHER, placeW, Ui.boxH(place));
            Ui.textIn(hint, c.getString(R.string.nav_hint), TurnBox.OTHER, hintW, 48);
        }
        setContentDescription(Nav.active ? Ui.spoken(Nav.footer, c.getString(R.string.nav_active_footer))
                : c.getString(allowed ? R.string.nav_off_footer : R.string.nav_need_notif));
    }

    @Override public void onLocation(Location l) {
        showSpeed();
    }

    @Override public void onNavChanged() {
        show();
    }

    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        h.removeCallbacks(stale);
        if (v) {
            stale.run();
            show();
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Loc.get(getContext()).add(this);
        Nav.add(this);
    }

    @Override protected void onDetachedFromWindow() {
        Loc.get(getContext()).remove(this);
        Nav.remove(this);
        h.removeCallbacks(stale);
        super.onDetachedFromWindow();
    }
}
