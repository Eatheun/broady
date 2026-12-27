package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.Arrays;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Style;

/** The mini player at the bottom of All Apps and of the arcade's list of games: a card, and all of it opens the player. */
public final class MiniPlayer extends LinearLayout implements Media.Listener {
    /** The cover, what is free before it and around its icon without one, and what is free after the keys. */
    private static final float COVER = 64, BEFORE = 12, AROUND_ICON = 18, AFTER = 16;
    /** What is free on both sides of the words. */
    private static final float GAP = 16;
    /** The keys as {@link Controls} takes them: the round one, the icons beside it, and how far those are from it. */
    private static final float PLAY = 76, ICON = 32, APART = 34;
    private final ImageView art;
    private final Label title, artist;
    private final Controls controls;
    private boolean visible;
    /** What it shows now ({@link MediaCard#now}). */
    private Object[] shown;

    public MiniPlayer(Context c) {
        super(c);
        Style style = Theme.style;
        setGravity(Gravity.CENTER_VERTICAL);
        setClipChildren(false);
        setBackground(Plate.card(style));
        setPaddingRelative(Env.px(BEFORE), 0, Env.px(AFTER), 0);
        art = new ImageView(c);
        Shapes.clip(art, Style.SMALL_CORNER);
        addView(art, new LayoutParams(Env.px(COVER), Env.px(COVER)));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(VERTICAL);
        title = new Label(c, style, Label.Kind.STRONG, Style.TEXT, "");
        artist = new Label(c, style, Label.Kind.QUIET, Style.TEXT, "");
        words.addView(title);
        words.addView(artist);
        LayoutParams p = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        p.setMarginStart(Env.px(GAP));
        p.setMarginEnd(Env.px(GAP));
        addView(words, p);
        controls = new Controls(c, PLAY, ICON, APART);
        addView(controls, new LayoutParams(Env.px(Controls.width(PLAY, ICON, APART)), Env.px(PLAY)));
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
            MediaCard.placeholderArt(art, AROUND_ICON);
        }
        String by = m.has() ? m.artist() : null;
        title.setText(m.has() ? MediaCard.track(c, m, app) : c.getString(R.string.media_nothing_playing));
        artist.setText(by != null ? by : m.has() ? "" : c.getString(R.string.media_tap_to_open));
        artist.setVisibility(artist.length() == 0 ? GONE : VISIBLE);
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
