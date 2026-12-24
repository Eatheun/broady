package io.github.eatheun.broady.cards;

import android.app.PendingIntent;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.ui.Ui;

/**
 * The turn panel: the next instruction from the navigation app, floating over the map. Tap it to
 * open the app that gave the instruction.
 */
public final class TurnCard extends FrameLayout implements Nav.Listener {
    private final ImageView icon;
    private final TextView big, small;

    public TurnCard(Context c) {
        super(c);
        setBackground(Ui.over(18));
        icon = Ui.add(this, new ImageView(c), 14, 16, 48, 48);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        big = Ui.add(this, Ui.text(c, 24, Ui.bold, Ui.TEXT), 72, 8, 178, 32);
        small = Ui.text(c, 24, Ui.medium, Ui.TEXT2);
        small.setSingleLine(false);
        small.setMaxLines(2);
        Ui.add(this, small, 72, 40, 178, 58);
        Ui.pressable(this, 18);
        setOnClickListener(v -> open(getContext()));
        show();
    }

    private void show() {
        Context c = getContext();
        if (!Nav.active) {
            setVisibility(View.GONE);
            setContentDescription(getContext().getString(R.string.nav_off_footer));
            return;
        }
        setVisibility(View.VISIBLE);
        if (Nav.icon != null) {
            icon.setImageBitmap(Nav.icon);
        } else {
            icon.setImageResource(R.drawable.ic_turn);
        }
        // The turn icon from Maps/Waze is tinted blue so it matches the theme.
        icon.setImageTintList(ColorStateList.valueOf(Ui.ACCENT));
        Ui.textIn(big, Nav.primary, 24, 178);
        Ui.textIn(small, Nav.secondary != null ? Nav.secondary : "", 24, 178, Ui.boxH(small));
        setContentDescription(Ui.spoken(Nav.primary, Nav.secondary, Nav.footer,
                c.getString(R.string.nav_active_footer)));
    }

    /** Open the app that gave the instruction, or a maps app when there is none. */
    static void open(Context c) {
        if (Nav.active && Nav.open != null) {
            try {
                Nav.open.send();
                return;
            } catch (PendingIntent.CanceledException ignored) { }
        }
        if (!Apps.get(c).launchAny(c, Apps.MAPS))
            Toast.makeText(c, c.getString(R.string.toast_no_nav_app), Toast.LENGTH_SHORT).show();
    }

    @Override public void onNavChanged() {
        show();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Nav.add(this);
        show();
    }

    @Override protected void onDetachedFromWindow() {
        Nav.remove(this);
        super.onDetachedFromWindow();
    }
}