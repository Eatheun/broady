package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.ui.Ui;

/** The mini player at the bottom of All Apps and of the arcade's list of games. */
public final class MiniPlayer extends FrameLayout implements Media.Listener {
    /** The room for the title and the artist. */
    private static final float TEXT_W = 470;
    private final ImageView art;
    private final TextView title, artist;
    private final Controls controls;

    public MiniPlayer(Context c) {
        super(c);
        setBackground(Ui.card());
        art = Ui.add(this, new ImageView(c), 14, 10, 70, 70);
        Ui.clip(art, 12);
        title = Ui.add(this, Ui.text(c, 24, Ui.bold, Ui.TEXT), 102, 16, TEXT_W, 32);
        artist = Ui.add(this, Ui.text(c, 24, Ui.regular, Ui.TEXT2), 102, 52, TEXT_W, 32);
        float cw = Controls.width(76, 38, 50);
        controls = Ui.add(this, new Controls(c, 76, 38, 50), 719 - cw / 2f, 7, cw, 76);
        View sep = new View(c);
        sep.setBackgroundColor(Ui.LINE);
        Ui.add(this, sep, 930, 20, 1.5f, 50);
        setOnClickListener(v -> {
            Media m = Media.get(c);
            Apps.App a = m.has() ? Apps.get(c).find(m.pkg()) : null;
            if (a != null) Apps.get(c).launch(c, a);
            else Media.openPlayer(c);
        });
        show();
    }

    private void show() {
        Context c = getContext();
        Media m = Media.get(c);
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
        Ui.textIn(title, m.has() ? MediaCard.track(c, m, Apps.get(c).find(m.pkg())) : c.getString(R.string.media_nothing_playing),
                24, TEXT_W);
        Ui.textIn(artist, a != null ? a : m.has() ? "" : c.getString(R.string.media_tap_to_open), 24, TEXT_W);
        setContentDescription(Ui.spoken(title.getText(), artist.getText(), c.getString(R.string.cd_open_player)));
        controls.setPlaying(m.playing());
    }

    @Override public void onMediaChanged() {
        show();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Media.get(getContext()).add(this);
        show();
    }

    @Override protected void onDetachedFromWindow() {
        Media.get(getContext()).remove(this);
        super.onDetachedFromWindow();
    }
}
