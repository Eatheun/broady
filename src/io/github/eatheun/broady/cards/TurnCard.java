package io.github.eatheun.broady.cards;

import android.app.PendingIntent;
import android.content.Context;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.ui.Words;

/**
 * The turn card: the next instruction from the navigation app, floating over the map. Tap it to open the app that gave
 * the instruction. Without a route it is hidden.
 */
public final class TurnCard extends TurnPanel implements Nav.Listener {
    private boolean visible;

    /** A turn card of {@code w} by {@code h} units; the layout check keeps it at least 264 by 100. */
    public TurnCard(Context c, float w, float h) {
        super(c, TurnBox.card(w, h), false);
        setOnClickListener(v -> open(getContext()));
        show();
    }

    /** Without a route the card is hidden; its texts are filled in only while it can be seen. */
    private void show() {
        setVisibility(Nav.active ? View.VISIBLE : View.GONE);
        if (!Nav.active || !visible) return;
        showTurn();
        setContentDescription(Words.spoken(Nav.primary, Nav.secondary, Nav.footer,
                getContext().getString(R.string.nav_active_footer)));
    }

    /**
     * Open the app that gave the instruction, or a maps app when there is none; without notification access, Android's
     * page for that.
     */
    static void open(Context c) {
        if (Media.askAccess(c)) return;
        if (Nav.active && Nav.open != null) {
            try {
                Nav.open.send();
                return;
            } catch (PendingIntent.CanceledException ignored) { }
        }
        if (!Apps.get(c).launchAny(c, Apps.MAPS))
            Messages.say(c, c.getString(R.string.toast_no_nav_app));
    }

    @Override public void onNavChanged() {
        show();
    }

    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        if (v) show();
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
