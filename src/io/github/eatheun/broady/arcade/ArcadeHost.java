package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;

import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Plate;

/**
 * The arcade: the list of games, or one game with its panel beside it. HomeActivity makes one when the arcade is shown
 * and takes it off when anything else is, or when Broady is hidden. Taking it off is all it takes: the game that is open
 * is then saved, exits and is let go, and nothing of the arcade is left. It knows the games only as
 * {@link ArcadeRegistry} lists them and as {@link ArcadeGame}.
 */
public final class ArcadeHost extends FrameLayout {
    private static final String TAG = "Broady";
    /** The margin around the screen of a game, and the gap between its panel and its field. */
    private static final float GAP = 16;

    private final float w, h;
    /** The width of the panel, and the size of the field beside it. */
    private final float side, wide, tall;
    private final Scores scores;
    private final Session session;
    /** The game that is open, or that opens once this is on screen; null for the list. */
    private ArcadeRegistry.Entry open;

    /** The arcade on a screen with {@code w} by {@code h} units beside its shell, with {@code game} open, or the list. */
    public ArcadeHost(Context c, float w, float h, String game) {
        super(c);
        setClipChildren(false);
        this.w = w;
        this.h = h;
        side = GamePanel.width();
        wide = w - 3 * GAP - side;
        tall = h - 2 * GAP;
        scores = new Scores(c);
        session = new Session(scores);
        open = ArcadeRegistry.find(game);
    }

    /** The id of the game that is open, or null while the list is up. */
    public String open() {
        return open == null ? null : open.id;
    }

    /** Whether a game was open, which gave way to the list. */
    public boolean back() {
        if (open == null) return false;
        show(null);
        return true;
    }

    /** Put a game up, or the list when {@code e} is null, and let go of what was up. */
    private void show(ArcadeRegistry.Entry e) {
        close();
        removeAllViews();
        ((Dialogs.Owner) getContext()).dialogs().pause();
        open = e;
        if (e == null) {
            Stage.add(this, new GameList(getContext(), w, h, wide, tall, scores, this::show), 0, 0, w, h);
            return;
        }
        ArcadeGame game = e.create();
        session.open(e.id, game, wide, tall);
        GamePanel panel = new GamePanel(getContext(), e, session, scores, side, tall, () -> show(null));
        FrameLayout card = new FrameLayout(getContext());
        card.setBackground(Plate.card(Theme.style));
        View field = game.view(getContext(), wide, tall, scores.kept(e.id), panel);
        field.setContentDescription(getContext().getString(e.name));
        Stage.add(card, field, 0, 0, wide, tall);
        Stage.add(this, panel, GAP, GAP, side, tall);
        Stage.add(this, card, 2 * GAP + side, GAP, wide, tall);
        Log.i(TAG, "arcade: opened " + e.id);
    }

    /** Let go of the open game, if there is one, and keep it to carry on with. */
    private void close() {
        if (session.game() == null) return;
        session.close();
        Log.i(TAG, "arcade: let go of " + open.id);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        show(open);
    }

    @Override protected void onDetachedFromWindow() {
        close();
        removeAllViews();
        super.onDetachedFromWindow();
    }
}
