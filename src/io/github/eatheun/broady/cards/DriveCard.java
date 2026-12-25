package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.res.ColorStateList;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.eatheun.broady.R;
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
    private final FrameLayout turnBox;
    private final ImageView turnIcon;
    private final TextView turnBig, turnSmall, footText;
    private final float footW;
    /** The navigation panel: the map with the turn instruction, which is tapped to open the navigation app. */
    private final FrameLayout navPanel;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean visible;

    /** GPS fixes can stop arriving (a tunnel, basement parking): show the speed as unknown without waiting for a new one. */
    private final Runnable stale = new Runnable() {
        @Override public void run() {
            if (gauge != null) gauge.setSpeed(Loc.get(getContext()).speedKmh());
            if (visible && gauge != null) h.postDelayed(this, 2000);
        }
    };

    /** A drive card of {@code w} by {@code h} units; the layout check keeps it at least 518 by 200. */
    public DriveCard(Context c, float w, float h) {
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
        float mapW = w - 10 - mapX;

        navPanel = Ui.add(this, new FrameLayout(c), mapX, 10, mapW, h - 20);
        Ui.clip(navPanel, 20);
        // The live map shows the theme's map colour until there is a position.
        navPanel.addView(new LiveMap(c), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TurnBox turn = new TurnBox(h);
        turnBox = Ui.add(navPanel, new FrameLayout(c), 12, TurnBox.Y, 300, turn.h);
        turnBox.setBackground(Ui.over(18));
        turnIcon = Ui.add(turnBox, new ImageView(c), 14, 19, 66, 66);
        turnIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        turnBig = Ui.add(turnBox, Ui.text(c, 30, Ui.bold, Ui.TEXT), 92, turn.titleY, 196, TurnBox.TITLE_H);
        turnSmall = Ui.text(c, 24, Ui.medium, Ui.TEXT);
        turnSmall.setSingleLine(false);
        turnSmall.setMaxLines(2);
        Ui.add(turnBox, turnSmall, 92, turn.textY, 196, turn.textH);

        FrameLayout footer = Ui.add(navPanel, new FrameLayout(c), 12, h - 74, mapW - 24, 42);
        footer.setBackground(Ui.over(21));
        Ui.add(footer, Ui.icon(c, R.drawable.ic_pin, Ui.TEXT), 14, 10, 22, 22);
        footW = mapW - 80;
        footText = Ui.add(footer, Ui.text(c, 24, Ui.medium, Ui.TEXT), 44, 0, footW, 42);
        footText.setGravity(Ui.textStart() | Gravity.CENTER_VERTICAL);

        Ui.pressable(navPanel, 20);
        navPanel.setOnClickListener(v -> TurnCard.open(getContext()));
        showNav();
    }

    private void showNav() {
        Context c = getContext();
        String foot, spoken;
        if (Nav.active) {
            turnBox.setVisibility(View.VISIBLE);
            if (Nav.icon != null) {
                turnIcon.setImageBitmap(Nav.icon);
            } else {
                turnIcon.setImageResource(R.drawable.ic_turn);
            }
            // The turn icon from Maps/Waze is tinted blue so it matches the theme.
            turnIcon.setImageTintList(ColorStateList.valueOf(Ui.ACCENT));
            Ui.textIn(turnBig, Nav.primary, 30, 196);
            Ui.textIn(turnSmall, Nav.secondary != null ? Nav.secondary : "", 24, 196, Ui.boxH(turnSmall));
            foot = Nav.footer != null ? NotifText.trip(Nav.footer, t -> Ui.fits(footText, t, 24, footW, 42))
                    : c.getString(R.string.nav_active_short);
            spoken = Ui.spoken(Nav.primary, Nav.secondary, Nav.footer, c.getString(R.string.nav_active_footer));
        } else {
            turnBox.setVisibility(View.GONE);
            boolean allowed = Media.allowed(c);
            foot = c.getString(allowed ? R.string.nav_off_short : R.string.nav_need_notif_short);
            spoken = c.getString(allowed ? R.string.nav_off_footer : R.string.nav_need_notif);
        }
        Ui.textIn(footText, foot, 24, footW);
        navPanel.setContentDescription(spoken);
    }

    @Override public void onLocation(Location l) {
        if (gauge != null) gauge.setSpeed(Loc.get(getContext()).speedKmh());
    }

    @Override public void onNavChanged() {
        showNav();
    }

    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        h.removeCallbacks(stale);
        if (v) {
            h.post(stale);
            showNav();
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Loc.get(getContext()).add(this);
        Nav.add(this);
        showNav();
    }

    @Override protected void onDetachedFromWindow() {
        Loc.get(getContext()).remove(this);
        Nav.remove(this);
        h.removeCallbacks(stale);
        super.onDetachedFromWindow();
    }
}
