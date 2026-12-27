package io.github.eatheun.broady.cards;

import android.content.Context;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.core.NotifText;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Style;

/**
 * The drive card: the GPS speedometer (which can be hidden in Settings) and the navigation panel. The panel shows a live map (LiveMap) at the GPS
 * position, with turn-by-turn instructions from Google Maps/Waze navigation notifications drawn over it. Tap it to open the navigation app.
 * The card fills the area the layout gives it: the speedometer takes the full height and the map the rest of the width.
 */
public final class DriveCard extends FrameLayout implements Loc.Listener, Nav.Listener {
    private final SpeedGauge gauge;
    private final LiveMap map;
    private final TurnPanel turn;
    /** The line at the foot of the map: the trip, or that there is no route. */
    private final TextView foot;
    private final float footW, footH;
    /** Where the car is on the card's map, and where while the turn is on it too. */
    private final float[] car, carByTurn;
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

    /** A drive card of {@code w} by {@code h} units; the layout check keeps it at least 518 by 200. */
    public DriveCard(Context c, float w, float h) {
        super(c);
        setBackground(Plate.card(Theme.style));
        // Without the speedometer the map takes the whole width of the card.
        float mapX = LayoutFile.GAP, mapH = h - 2 * LayoutFile.GAP;
        if (Choices.showSpeed(c)) {
            float box = Dial.onDriveCard(w, h);
            gauge = Stage.add(this, new SpeedGauge(c, box), mapX, (h - box) / 2, box, box);
            mapX += box + LayoutFile.GAP;
        } else {
            gauge = null;
        }
        float mapW = w - LayoutFile.GAP - mapX;

        navPanel = Stage.add(this, new FrameLayout(c), mapX, LayoutFile.GAP, mapW, mapH);
        Shapes.clip(navPanel, Style.BUTTON_CORNER);
        // The boxes on the map have shadows, which reach past them. The map has a parent that clips it.
        navPanel.setClipChildren(false);
        // The live map shows the theme's map colour until there is a position.
        map = new LiveMap(c);
        FrameLayout under = new FrameLayout(c);
        under.addView(map, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        navPanel.addView(under, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        turn = new TurnPanel(c, TurnBox.onMap(mapW, mapH), true);
        navPanel.addView(turn, Stage.at(TurnBox.AT, TurnBox.AT, 1, 1));
        car = TurnBox.car(mapW, mapH, false);
        carByTurn = TurnBox.car(mapW, mapH, true);

        foot = Words.text(c, TurnBox.OTHER, Words.medium, Theme.INK);
        foot.setBackground(Plate.small(Theme.style));
        foot.setPadding(Env.px(TurnBox.TRIP_EDGE), 0, Env.px(TurnBox.TRIP_EDGE), 0);
        SpeedCard.pinned(foot);
        footW = TurnBox.tripW(mapW);
        footH = TurnBox.tripH(mapH);
        navPanel.addView(foot, Stage.at(TurnBox.AT, TurnBox.tripY(mapH), mapW - 2 * TurnBox.AT, footH));
        foot.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);

        Shapes.pressable(navPanel, Style.BUTTON_CORNER);
        navPanel.setOnClickListener(v -> TurnCard.open(getContext()));
    }

    private void showSpeed() {
        if (visible && gauge != null) gauge.setSpeed(Loc.get(getContext()).speedKmh());
    }

    /** The texts are filled in only while the card can be seen, and once when it comes up. */
    private void showNav() {
        if (!visible) return;
        Context c = getContext();
        String text, spoken;
        boolean trip = Nav.active && Nav.footer != null;
        turn.setVisibility(Nav.active ? VISIBLE : GONE);
        map.carAt(Nav.active ? carByTurn : car);
        if (Nav.active) {
            turn.showTurn();
            if (trip && !Nav.footer.equals(tripOf)) {
                tripOf = Nav.footer;
                tripFits = NotifText.tripLine(tripOf, t -> Words.lineH(foot, led(t), TurnBox.DRIVING, footW) > 0);
            }
            text = trip ? tripFits : c.getString(R.string.nav_active_short);
            spoken = Words.spoken(Nav.primary, Nav.secondary, Nav.footer, c.getString(R.string.nav_active_footer));
        } else {
            boolean allowed = Media.allowed(c);
            text = c.getString(allowed ? R.string.nav_off_short : R.string.nav_need_notif_short);
            spoken = c.getString(allowed ? R.string.nav_off_footer : R.string.nav_need_notif);
        }
        Words.textIn(foot, trip ? led(text) : text, trip ? TurnBox.DRIVING : TurnBox.OTHER, footW, footH);
        navPanel.setContentDescription(spoken);
    }

    /** The trip with its first part, the time it takes, before the rest. */
    private static CharSequence led(String trip) {
        return Words.led(trip, NotifText.WIDE, Theme.INK_2);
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
