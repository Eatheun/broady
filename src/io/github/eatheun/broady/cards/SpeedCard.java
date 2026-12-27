package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.core.NotifText;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Plate;

/**
 * The speed and destination panel: the GPS speedometer beside where the navigation app wants you
 * to be. It floats over the map, so it carries no map of its own. Tap it to open the navigation app.
 *
 * <p>The speedometer can be hidden in Settings; the panel then gives its whole width to the
 * destination.</p>
 */
public final class SpeedCard extends FrameLayout implements Loc.Listener, Nav.Listener {
    private final SpeedGauge gauge;
    /** What the card shows without a trip: that there is none, and what a tap does. */
    private final LinearLayout idle;
    private final TextView place, hint, trip;
    private final float textW, tripH;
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
        setBackground(Plate.card(Theme.style));
        setClipChildren(false);
        float x = 24;
        if (Choices.showSpeed(c)) {
            float box = Dial.onSpeedCard(w, h, Words.scale);
            gauge = Stage.add(this, new SpeedGauge(c, box), Dial.EDGE, (h - box) / 2, box, box);
            x = Dial.textX(w, h, Words.scale);
        } else {
            gauge = null;
        }
        textW = w - x - (w < 300 ? 4 : 8);
        tripH = h - 24;
        idle = Stage.add(this, new LinearLayout(c), x, 0, textW, h);
        idle.setOrientation(LinearLayout.VERTICAL);
        idle.setGravity(Gravity.CENTER_VERTICAL);
        place = Words.text(c, TurnBox.OTHER, Words.medium, Theme.INK);
        place.setSingleLine(false);
        pinned(place);
        idle.addView(place);
        hint = Words.text(c, TurnBox.OTHER, Words.regular, Theme.INK_2);
        hint.setSingleLine(false);
        hint.setPadding(0, Env.px(TurnBox.PIN_GAP), 0, 0);
        idle.addView(hint);
        trip = Words.text(c, TurnBox.DRIVING, Words.medium, Theme.INK);
        trip.setSingleLine(false);
        trip.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);
        addView(trip, Stage.at(x, 12, textW, tripH));
        setOnClickListener(v -> TurnCard.open(getContext()));
    }

    /** Put the pin of a destination before a text. */
    static void pinned(TextView t) {
        Drawable pin = t.getContext().getDrawable(R.drawable.ic_pin).mutate();
        pin.setTint(Theme.INK);
        pin.setBounds(0, 0, Env.px(TurnBox.PIN), Env.px(TurnBox.PIN));
        t.setCompoundDrawablesRelative(pin, null, null, null);
        t.setCompoundDrawablePadding(Env.px(TurnBox.PIN_GAP));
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
        idle.setVisibility(on ? GONE : VISIBLE);
        if (on && !Nav.footer.equals(tripOf)) {
            tripOf = Nav.footer;
            String lines = NotifText.tripLines(Nav.footer, t -> Words.fits(trip, t, TurnBox.DRIVING, textW, tripH));
            Words.textIn(trip, Words.led(lines, "\n", Theme.INK), TurnBox.DRIVING, textW, tripH, true);
        }
        if (!on) {
            // Two lines each, as far as the card has the height.
            float half = Math.max(58, tripH / 2 - TurnBox.PIN_GAP);
            Words.textIn(place, c.getString(Nav.active ? R.string.nav_active_short : allowed ? R.string.nav_off_short
                    : R.string.nav_need_notif_short), TurnBox.OTHER, textW - TurnBox.PIN - TurnBox.PIN_GAP, half);
            Words.textIn(hint, c.getString(R.string.nav_hint), TurnBox.OTHER, textW,
                    tripH - half - TurnBox.PIN_GAP);
        }
        setContentDescription(Nav.active ? Words.spoken(Nav.footer, c.getString(R.string.nav_active_footer))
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
