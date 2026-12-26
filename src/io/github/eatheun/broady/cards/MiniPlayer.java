package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Arrays;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Ui;

/** The mini player at the bottom of All Apps and of the arcade's list of games. */
public final class MiniPlayer extends FrameLayout implements Media.Listener {
    /** The card's width on the 1280x720 stage. A wider one keeps the shares of it that the controls and the line have. */
    private static final float STAGE_W = Ui.W - 2 * LayoutFile.GAP;
    private static final float TEXT_X = 102;
    /** The room for the title and the artist: up to the controls. */
    private final float textW;
    private final ImageView art;
    private final TextView title, artist;
    private final Controls controls;
    private boolean visible;
    /** What it shows now ({@link MediaCard#now}). */
    private Object[] shown;

    /** The mini player on a card {@code w} units wide. */
    public MiniPlayer(Context c, float w) {
        super(c);
        setBackground(Ui.card());
        art = Ui.add(this, new ImageView(c), 14, 10, 70, 70);
        Ui.clip(art, 12);
        float k = Math.max(1, w / STAGE_W), cw = Controls.width(76, 38, 50), controlsX = 719 * k - cw / 2;
        textW = controlsX - 2 - TEXT_X;
        title = Ui.add(this, Ui.text(c, 24, Ui.bold, Ui.TEXT), TEXT_X, 16, textW, 32);
        artist = Ui.add(this, Ui.text(c, 24, Ui.regular, Ui.TEXT2), TEXT_X, 52, textW, 32);
        controls = Ui.add(this, new Controls(c, 76, 38, 50), controlsX, 7, cw, 76);
        View sep = new View(c);
        sep.setBackgroundColor(Ui.LINE);
        Ui.add(this, sep, 930 * k, 20, 1.5f, 50);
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
        Bitmap b = m.has() ? m.art() : null;
        if (b != null) {
            art.setImageTintList(null);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.setPadding(0, 0, 0, 0);
            art.setBackground(null);
            art.setImageBitmap(b);
        } else {
            MediaCard.placeholderArt(art, 18);
        }
        String a = m.has() ? m.artist() : null;
        Ui.textIn(title, m.has() ? MediaCard.track(c, m, app) : c.getString(R.string.media_nothing_playing),
                24, textW);
        Ui.textIn(artist, a != null ? a : m.has() ? "" : c.getString(R.string.media_tap_to_open), 24, textW);
        setContentDescription(Ui.spoken(title.getText(), artist.getText(), c.getString(R.string.cd_open_player)));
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
