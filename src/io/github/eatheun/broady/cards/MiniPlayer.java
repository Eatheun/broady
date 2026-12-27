package io.github.eatheun.broady.cards;

import android.content.Context;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Arrays;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Picture;

/** The mini player at the bottom of All Apps and of the arcade's list of games. */
public final class MiniPlayer extends FrameLayout implements Media.Listener {
    /** The card's width on the 1280x720 stage. A wider one keeps the share of it that the controls have. */
    private static final float STAGE_W = Stage.W - 2 * LayoutFile.GAP;
    private static final float TEXT_X = 102, CONTROLS_W = 290;
    /** The room for the title and the artist: up to the controls. */
    private final float textW;
    private final Picture art;
    private final TextView title, artist;
    private final Controls controls;
    private boolean visible;
    /** What it shows now ({@link MediaCard#now}). */
    private Object[] shown;

    /** The mini player on a card {@code w} units wide. */
    public MiniPlayer(Context c, float w) {
        super(c);
        setBackground(Shapes.card());
        // The cover has a shadow, which reaches past it.
        setClipChildren(false);
        art = Stage.add(this, new Picture(c, Theme.style, c.getDrawable(R.drawable.ic_music)), 14, 10, 70, 70);
        float k = Math.max(1, w / STAGE_W), controlsX = 719 * k - CONTROLS_W / 2;
        textW = controlsX - 2 - TEXT_X;
        title = Stage.add(this, Words.text(c, 24, Words.bold, Theme.INK), TEXT_X, 16, textW, 32);
        artist = Stage.add(this, Words.text(c, 24, Words.regular, Theme.INK_2), TEXT_X, 52, textW, 32);
        controls = Stage.add(this, new Controls(c), controlsX, 7, CONTROLS_W, Controls.HEIGHT);
        setOnClickListener(v -> {
            Media m = Media.get(c);
            Apps.App a = m.has() ? Apps.get(c).find(m.pkg()) : null;
            if (a != null) Apps.get(c).launch(c, a);
            else Media.openPlayer(c);
        });
    }

    /** Filled in only while it can be seen, and only when something on it changes. */
    private void show() {
        if (!visible) return;
        Context c = getContext();
        Media m = Media.get(c);
        Apps.App app = m.has() ? Apps.get(c).find(m.pkg()) : null;
        Object[] now = MediaCard.now(c, m, app);
        if (Arrays.equals(now, shown)) return;
        shown = now;
        art.show(m.has() ? m.art() : null);
        String a = m.has() ? m.artist() : null;
        Words.titled(title, m.has() ? MediaCard.track(c, m, app) : c.getString(R.string.media_nothing_playing),
                artist, a != null ? a : m.has() ? "" : c.getString(R.string.media_tap_to_open), 24, textW);
        setContentDescription(Words.spoken(title.getText(), artist.getText(), c.getString(R.string.cd_open_player)));
        controls.setPlaying(m.playing());
    }

    @Override public void onMediaChanged() {
        show();
    }

    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        show();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Media.get(getContext()).add(this);
    }

    @Override protected void onDetachedFromWindow() {
        Media.get(getContext()).remove(this);
        super.onDetachedFromWindow();
    }
}
