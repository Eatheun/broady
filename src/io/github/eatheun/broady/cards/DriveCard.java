package io.github.eatheun.broady.cards;

import android.app.PendingIntent;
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
import android.widget.Toast;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.Sidebar;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.ui.Ui;

/**
 * The top-right card: the GPS speedometer (which can be hidden in Settings) and the navigation panel. The panel shows a live map (LiveMap) at the GPS
 * position, with turn-by-turn instructions from Google Maps/Waze navigation notifications drawn over it. Tap it to open the navigation app.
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

    /** GPS fixes can stop arriving (a tunnel, basement parking): drop to 0 without waiting for a new fix. */
    private final Runnable stale = new Runnable() {
        @Override public void run() {
            if (gauge != null) gauge.setSpeed(Loc.get(getContext()).speedKmh());
            if (visible && gauge != null) h.postDelayed(this, 2000);
        }
    };

    public DriveCard(Context c) {
        super(c);
        setBackground(Ui.card());
        // Without the speedometer the map takes the whole width of the card.
        float mapX = 184;
        if (Ui.showSpeed(c)) {
            FrameLayout box = Ui.add(this, new FrameLayout(c), 10, 10, 164, 250);
            box.setBackground(Ui.inner());
            gauge = Ui.add(box, new SpeedGauge(c), 0, 0, 164, 250);
        } else {
            gauge = null;
            mapX = 10;
        }
        float mapW = 694 - mapX;

        navPanel = Ui.add(this, new FrameLayout(c), mapX, 10, mapW, 250);
        Ui.clip(navPanel, 20);
        navPanel.addView(new MapDecor(c), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // The live map covers the decorative map as soon as there is a GPS fix.
        navPanel.addView(new LiveMap(c), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        turnBox = Ui.add(navPanel, new FrameLayout(c), 12, 12, 300, 104);
        turnBox.setBackground(Ui.over(18));
        turnIcon = Ui.add(turnBox, new ImageView(c), 14, 19, 66, 66);
        turnIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        turnBig = Ui.add(turnBox, Ui.text(c, 30, Ui.bold, Ui.TEXT), 92, 14, 196, 36);
        turnSmall = Ui.text(c, 17, Ui.medium, Ui.TEXT);
        turnSmall.setSingleLine(false);
        turnSmall.setMaxLines(2);
        Ui.add(turnBox, turnSmall, 92, 54, 196, 42);

        FrameLayout footer = Ui.add(navPanel, new FrameLayout(c), 12, 196, mapW - 24, 42);
        footer.setBackground(Ui.over(21));
        Ui.add(footer, Ui.icon(c, R.drawable.ic_pin, Ui.TEXT), 14, 10, 22, 22);
        footW = mapW - 80;
        footText = Ui.add(footer, Ui.text(c, 17, Ui.medium, Ui.TEXT), 44, 0, footW, 42);
        footText.setGravity(Ui.textStart() | Gravity.CENTER_VERTICAL);

        Ui.pressable(navPanel, 20);
        navPanel.setOnClickListener(v -> openNav());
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
            turnBig.setText(Nav.primary);
            turnSmall.setText(Nav.secondary != null ? Nav.secondary : "");
            String tap = c.getString(R.string.nav_active_footer);
            foot = Nav.footer != null ? Nav.footer : tap;
            spoken = Ui.spoken(Nav.primary, Nav.secondary, Nav.footer, tap);
        } else {
            turnBox.setVisibility(View.GONE);
            foot = c.getString(Media.allowed(c) ? R.string.nav_off_footer : R.string.nav_need_notif);
            spoken = foot;
        }
        Ui.textIn(footText, foot, 17, footW);
        navPanel.setContentDescription(spoken);
    }

    private void openNav() {
        Context c = getContext();
        if (Nav.active && Nav.open != null) {
            try {
                Nav.open.send();
                return;
            } catch (PendingIntent.CanceledException ignored) { }
        }
        if (!Apps.get(c).launchAny(c, Sidebar.MAPS))
            Toast.makeText(c, c.getString(R.string.toast_no_nav_app), Toast.LENGTH_SHORT).show();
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
