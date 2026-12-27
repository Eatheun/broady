package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Arrays;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.MediaProgress;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;

/**
 * The player card: cover, app, title, artist, progress and controls. Progress only ticks while it is visible and
 * playing: with each GPS fix, so that it is drawn in the same frame as the speed and the map, or once a second by itself
 * while none comes.
 */
public final class MediaCard extends FrameLayout implements Media.Listener, Loc.Listener {
    private final ImageView art, appIcon, heart;
    private final TextView appName, status, title, artist, pos, dur;
    private final Bar bar;
    private final Controls controls;
    /** The smallest card that shows everything. */
    private static final float FULL_W = 400, FULL_H = 260;
    /** Room for a time such as 10:00:00 at the largest text size; the smallest full card fits two. */
    private static final float TIME_W = 112;
    /** What a larger text size gives a time, so that hours keep clear of the play button on the lowest full card. */
    private static final float TIME_FIT = 100;
    /** The width of a line that stops before the like button, and of one across the whole column. */
    private final float textW, colW;
    private final Handler h = new Handler(Looper.getMainLooper());
    /** The player icon and name are refreshed when an app is installed or removed. */
    private final Apps.Listener appsListener = this::onApps;
    private boolean visible;
    /** What the card shows now ({@link #now}), and the position of the player's progress when it was last drawn. */
    private Object[] shown;
    private long shownPos;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            showProgress();
            next(1000);
        }
    };

    /**
     * A media card filling its area of {@code w} by {@code h} units, at least the 330 by 220 the layout guards. From
     * {@link #FULL_W} by {@link #FULL_H} it shows the cover, the player's state and the elapsed times; below that it is
     * the compact card, with the title, artist, progress and controls only, so the 76-unit controls and 24-unit text
     * still fit.
     */
    public MediaCard(Context c, float w, float h) {
        super(c);
        setBackground(Shapes.card());
        boolean full = w >= FULL_W && h >= FULL_H;
        float colX = full ? 132 : 16, top = full ? 72 : 40;
        textW = w - 84 - colX;
        colW = w - 24 - colX;
        art = Stage.add(this, new ImageView(c), 10, 10, 110, 110);
        Shapes.clip(art, 14);
        appIcon = Stage.add(this, new ImageView(c), colX, 8, 24, 24);
        appIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        appName = Stage.add(this, Words.text(c, 24, Words.medium, Theme.INK), colX + 32, 4, textW - 32, 32);
        status = Stage.add(this, Words.text(c, 24, Words.regular, Theme.INK_2), colX, 38, textW, 32);
        heart = Stage.add(this, Shapes.icon(c, R.drawable.ic_heart, Theme.INK), w - 84, 4, 76, 76);
        heart.setPadding(Env.px(20), Env.px(20), Env.px(20), Env.px(20));
        heart.setContentDescription(c.getString(R.string.cd_like));
        Shapes.pressable(heart, -1);
        heart.setOnClickListener(v -> Media.get(c).like());
        title = Stage.add(this, Words.text(c, 24, Words.bold, Theme.INK), colX, top, textW, 32);
        artist = Stage.add(this, Words.text(c, 24, Words.regular, Theme.INK_2), colX, top + 34, textW, 32);
        bar = Stage.add(this, new Bar(c), colX, top + 68, colW, 8);
        // The progress runs left to right in every language, so the elapsed time is always on the left.
        boolean rtl = Stage.rtl;
        pos = Stage.add(this, Words.text(c, 24, Words.regular, Theme.INK_2),
                rtl ? colX + colW - TIME_W : colX, top + 80, TIME_W, 32);
        dur = Stage.add(this, Words.text(c, 24, Words.regular, Theme.INK_2),
                rtl ? colX : colX + colW - TIME_W, top + 80, TIME_W, 32);
        if (!full) {
            art.setVisibility(View.GONE);
            status.setVisibility(View.GONE);
            pos.setVisibility(View.GONE);
            dur.setVisibility(View.GONE);
        }
        (rtl ? pos : dur).setGravity(Gravity.END);
        float cw = Controls.width(76, 30, 12);
        // As far from the bottom edge as the cover is from the top.
        controls = Stage.add(this, new Controls(c, 76, 30, 12), colX, h - 86, cw, 76);
        setOnClickListener(v -> open());
    }

    private void open() {
        Context c = getContext();
        if (!Media.allowed(c)) {
            Env.start(c, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            return;
        }
        Media m = Media.get(c);
        Apps.App a = m.has() ? Apps.get(c).find(m.pkg()) : null;
        if (a != null) Apps.get(c).launch(c, a);
        else Media.openPlayer(c);
    }

    /** What a player card shows of {@code m}, apart from the position, which some players report each second. */
    static Object[] now(Context c, Media m, Apps.App app) {
        PlaybackState.CustomAction like = m.likeAction();
        return new Object[] {app, m.has(), m.title(), m.artist(), m.art(), m.playing(), Media.allowed(c), m.pkg(),
            like == null ? null : like.getAction() + " " + like.getIcon()};
    }

    /** Filled in only while the card can be seen, and only when something on it changes. */
    private void show() {
        if (!visible) return;
        Context c = getContext();
        Media m = Media.get(c);
        Apps.App app = m.has() ? Apps.get(c).find(m.pkg()) : Media.player(c);
        Object[] now = now(c, m, app);
        if (Arrays.equals(now, shown)) {
            // While it plays, the next tick shows the position; only a jump is shown at once.
            if (!m.playing() || Math.abs(m.position() - shownPos) > 1500) showProgress();
            return;
        }
        shown = now;
        if (app != null && app.icon != null) {
            appIcon.setImageTintList(null);
            appIcon.setBackground(null);
            appIcon.setPadding(0, 0, 0, 0);
            appIcon.setImageDrawable(app.icon.drawable(getResources()));
        } else {
            appIcon.setImageResource(R.drawable.ic_music);
            appIcon.setImageTintList(ColorStateList.valueOf(Theme.ON_ACCENT));
            appIcon.setBackground(Shapes.accent(-1));
            int pad = Env.px(5);
            appIcon.setPadding(pad, pad, pad, pad);
        }
        heart.setVisibility(View.GONE);
        boolean allowed = Media.allowed(c);
        if (!allowed) {
            say(c.getString(R.string.media_player), c.getString(R.string.media_allow_notif_short),
                    c.getString(R.string.media_tap_to_show_short));
            placeholderArt(art, 38);
        } else if (!m.has()) {
            say(c.getString(R.string.media_nothing_playing), c.getString(R.string.media_no_music),
                    c.getString(R.string.media_tap_to_open));
            placeholderArt(art, 38);
        } else {
            String a = m.artist();
            say(c.getString(m.playing() ? R.string.media_now_playing : R.string.media_paused),
                    track(c, m, app), a != null ? a : "");
            Bitmap b = m.art();
            if (b != null) {
                art.setImageTintList(null);
                art.setScaleType(ImageView.ScaleType.CENTER_CROP);
                art.setPadding(0, 0, 0, 0);
                art.setBackground(null);
                art.setImageBitmap(b);
            } else {
                placeholderArt(art, 38);
            }
            showLike(m);
        }
        showName(app != null ? app.label : c.getString(R.string.media_music));
        setContentDescription(Words.spoken(appName.getText(), status.getText(),
                allowed ? title.getText() : c.getString(R.string.media_allow_notif),
                allowed ? artist.getText() : c.getString(R.string.media_tap_to_show),
                c.getString(R.string.cd_open_player)));
        controls.setPlaying(m.playing());
        showProgress();
        next(1000);
    }

    /** Move the progress in {@code ms}, when it can be seen moving. */
    private void next(long ms) {
        h.removeCallbacks(tick);
        if (visible && Media.get(getContext()).playing()) h.postDelayed(tick, ms);
    }

    private void onApps() {
        shown = null;
        show();
    }

    /** Show the player's name, over the like button's place too while that is hidden. Call it after {@link #showLike}. */
    private void showName(String name) {
        float w = (heart.getVisibility() == View.VISIBLE ? textW : colW) - 32;
        ViewGroup.LayoutParams lp = appName.getLayoutParams();
        if (lp.width != Env.px(w)) {
            lp.width = Env.px(w);
            appName.setLayoutParams(lp);
        }
        Words.textIn(appName, name, 24, w);
    }

    /** Show the player's state, the track and who it is by. */
    private void say(String state, String track, String by) {
        Words.textIn(status, state, 24, textW);
        Words.titled(title, track, artist, by, 24, textW);
    }

    /** The "like" icon comes from the playing app, so the liked or not-liked state matches that app. */
    private void showLike(Media m) {
        PlaybackState.CustomAction a = m.likeAction();
        if (a == null) return;
        heart.setVisibility(View.VISIBLE);
        Drawable d = null;
        try {
            if (a.getIcon() != 0) d = getContext().getPackageManager().getResourcesForApplication(m.pkg()).getDrawable(a.getIcon(), null);
        } catch (PackageManager.NameNotFoundException | RuntimeException ignored) { }
        if (d != null) heart.setImageDrawable(d);
        else heart.setImageResource(R.drawable.ic_heart);
        heart.setImageTintList(ColorStateList.valueOf(Theme.INK));
    }

    /** The title of the track of {@code m}, or the name of its player, {@code app}, when it has none. */
    static String track(Context c, Media m, Apps.App app) {
        String t = m.title();
        return t != null ? t : app != null ? app.label
                : c.getString(m.playing() ? R.string.media_playing : R.string.media_music);
    }

    /** A track with no cover: the music icon, {@code pad} units in from the edges of a plain square. */
    static void placeholderArt(ImageView art, float pad) {
        art.setBackgroundColor(Theme.WELL_2);
        art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int px = Env.px(pad);
        art.setPadding(px, px, px, px);
        art.setImageResource(R.drawable.ic_music);
        art.setImageTintList(ColorStateList.valueOf(Theme.INK_2));
    }

    private void showProgress() {
        Media m = Media.get(getContext());
        long d = m.has() ? m.duration() : 0, p = m.has() ? m.position() : 0;
        shownPos = p;
        bar.set(d > 0 ? p / (float) d : 0f);
        Words.textIn(pos, MediaProgress.time(p), 24, TIME_FIT);
        Words.textIn(dur, d > 0 ? MediaProgress.time(d) : "", 24, TIME_FIT);
    }

    @Override public void onMediaChanged() {
        show();
    }

    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        show();
        if (v) showProgress();
        next(1000);
    }

    @Override public void onLocation(Location l) {
        if (!visible || !Media.get(getContext()).playing()) return;
        showProgress();
        next(1500);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Media.get(getContext()).add(this);
        Apps.get(getContext()).add(appsListener);
        Loc.get(getContext()).add(this);
    }

    @Override protected void onDetachedFromWindow() {
        Media.get(getContext()).remove(this);
        Apps.get(getContext()).remove(appsListener);
        Loc.get(getContext()).remove(this);
        h.removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    /** The track progress line. */
    public static final class Bar extends View {
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float value;

        public Bar(Context c) {
            super(c);
            // The position and duration text already carry the progress; the line is decoration.
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            track.setColor(Theme.WELL);
            fill.setColor(Theme.ACCENT);
        }

        public void set(float v) {
            v = Math.max(0f, Math.min(1f, v));
            if (v == value) return;
            value = v;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = h / 2f;
            c.drawRoundRect(0, 0, w, h, r, r, track);
            if (value > 0) c.drawRoundRect(0, 0, Math.max(h, w * value), h, r, r, fill);
        }
    }
}
