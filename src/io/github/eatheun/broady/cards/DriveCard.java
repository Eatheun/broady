package io.github.eatheun.broady.cards;

import android.content.Context;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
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
 * The drive card: the GPS speedometer (which can be hidden in Settings) and the navigation panel. The panel shows a live map (LiveMap) at the GPS
 * position, with turn-by-turn instructions from Google Maps/Waze navigation notifications drawn over it. Tap it to open the navigation app.
 * The card fills the area the layout gives it: the speedometer takes the full height and the map the rest of the width.
 */
public final class DriveCard extends FrameLayout implements Loc.Listener, Nav.Listener {
    private final SpeedGauge gauge;
    private final LiveMap map;
    private final TurnPanel turn;
    private final FrameLayout footer;
    private final TextView footText;
    private final float footY, footW;
    /** Where the car is on the card's map while the turn is on it too. */
    private final float[] car;
    /** The navigation panel: the map with the turn instruction, which is tapped to open the navigation app. */
    private final FrameLayout navPanel;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean visible;
    /** The trip text measured last, as the navigation app sent it, and what of it fits. */
    private String tripOf, tripFits;

    /** GPS fixes can stop arriving (a tunnel, basement parking): show the speed as unknown without waiting for a new one. */
    private final Runnable stale = new Runnable() {
        @Override public void run() {
            showSpeed();
            if (visible && gauge != null) h.postDelayed(this, 2000);
        }
    };

    /**
     * A drive card of {@code w} by {@code h} units; the layout check keeps it at least 518 by 200. {@code mapBehind} says
     * the layout has the map as well, which shows the tile provider's credit for both.
     */
    public DriveCard(Context c, float w, float h, boolean mapBehind) {
        super(c);
        setBackground(Ui.card());
        // Without the speedometer the map takes the whole width of the card.
        float mapX = 184;
        if (Ui.showSpeed(c)) {
            FrameLayout box = Ui.add(this, new FrameLayout(c), 10, 10, 164, h - 20);
            box.setBackground(Ui.inner());
            gauge = Ui.add(box, new SpeedGauge(c), 0, 0, 164, h - 20);
        } else {
            gauge = null;
            mapX = 10;
        }
        float mapW = w - 10 - mapX, mapH = h - 20;

        navPanel = Ui.add(this, new FrameLayout(c), mapX, 10, mapW, mapH);
        Ui.clip(navPanel, 20);
        // The live map shows the theme's map colour until there is a position.
        map = new LiveMap(c, mapBehind);
        navPanel.addView(map, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        float turnW = TurnBox.width(mapW), turnH = TurnBox.height(mapH);
        turn = Ui.add(navPanel, new TurnPanel(c, turnW, turnH), TurnBox.AT, TurnBox.AT, turnW, turnH);
        car = TurnBox.car(mapW, mapH);

        footY = mapH - TurnBox.TRIP_UP;
        footer = Ui.add(navPanel, new FrameLayout(c), 12, footY, mapW - 24, TurnBox.TRIP_H);
        footer.setBackground(Ui.over(TurnBox.TRIP_H / 2));
        Ui.add(footer, Ui.icon(c, R.drawable.ic_pin, Ui.TEXT), 14, 0, 22, TurnBox.TRIP_H).getLayoutParams().height =
                ViewGroup.LayoutParams.MATCH_PARENT;
        footW = mapW - 80;
        footText = Ui.text(c, TurnBox.OTHER, Ui.medium, Ui.TEXT);
        footer.addView(footText, Ui.at(44, 0, footW, TurnBox.TRIP_H));
        footText.getLayoutParams().height = ViewGroup.LayoutParams.MATCH_PARENT;
        footText.setGravity(Ui.textStart() | Gravity.CENTER_VERTICAL);

        Ui.pressable(navPanel, 20);
        navPanel.setOnClickListener(v -> TurnCard.open(getContext()));
    }

    private void showSpeed() {
        if (visible && gauge != null) gauge.setSpeed(Loc.get(getContext()).speedKmh());
    }

    /** The texts are filled in only while the card can be seen, and once when it comes up. */
    private void showNav() {
        if (!visible) return;
        Context c = getContext();
        String foot, spoken;
        boolean trip = Nav.active && Nav.footer != null;
        turn.setVisibility(Nav.active ? VISIBLE : GONE);
        map.carAt(Nav.active ? car : null);
        if (Nav.active) {
            turn.showTurn();
            if (trip && !Nav.footer.equals(tripOf)) {
                tripOf = Nav.footer;
                tripFits = NotifText.trip(tripOf, t -> Ui.lineH(footText, t, TurnBox.DRIVING, footW) > 0);
            }
            foot = trip ? tripFits : c.getString(R.string.nav_active_short);
            spoken = Ui.spoken(Nav.primary, Nav.secondary, Nav.footer, c.getString(R.string.nav_active_footer));
        } else {
            boolean allowed = Media.allowed(c);
            foot = c.getString(allowed ? R.string.nav_off_short : R.string.nav_need_notif_short);
            spoken = c.getString(allowed ? R.string.nav_off_footer : R.string.nav_need_notif);
        }
        if (Ui.textIn(footText, foot, trip ? TurnBox.DRIVING : TurnBox.OTHER, footW)) {
            float line = Ui.lineH(footText, foot, footText.getTextSize() / Env.s, footW);
            TurnPanel.place(footer, footY, TurnBox.tripH(line));
        }
        navPanel.setContentDescription(spoken);
    }

    @Override public void onLocation(Location l) {
        showSpeed();
    }

    @Override public void onNavChanged() {
        showNav();
    }

    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        h.removeCallbacks(stale);
        if (v) {
            stale.run();
            showNav();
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
