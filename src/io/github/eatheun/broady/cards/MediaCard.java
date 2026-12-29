package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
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
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Level;
import io.github.eatheun.kit.Picture;
import io.github.eatheun.kit.Plate;

/**
 * The player card: cover, app, title, artist, progress and controls, where {@link MediaBox} puts them. Progress only ticks
 * while it is visible and playing: with each GPS fix, so that it is drawn in the same frame as the speed and the map, or
 * once a second by itself while none comes.
 */
public final class MediaCard extends FrameLayout implements Media.Listener, Loc.Listener {
    /** The size of every text on the card, and the most a larger text size gives a time: 10:00:00 then has room twice. */
    private static final float TEXT = 24, TIME_W = 112;

    private final MediaBox at;
    private final Picture cover;
    private final ImageView appIcon;
    private final TextView appName, status, title, artist, pos, dur;
    private final Level line;
    private final Controls controls;
    private final Button like;
    private final Handler h = new Handler(Looper.getMainLooper());
    /** The player icon and name are refreshed when an app is installed or removed. */
    private final Apps.Listener appsListener = this::onApps;
    private boolean visible;
    /** What the card shows now ({@link #now}), and the position of the player's progress when it was last drawn. */
    private Object[] shown;
    private long shownPos;
    /** How many letters the times had when the line between them got its place. */
    private int timeLetters = -1;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            showProgress();
            next(1000);
        }
    };

    /** A media card filling its area of {@code w} by {@code h} units, at least the 320 by 220 the layout guards. */
    public MediaCard(Context c, float w, float h) {
        super(c);
        setBackground(Plate.card(Theme.style));
        at = new MediaBox(w, h, Words.scale);
        FrameLayout raised = Stage.raised(this);
        cover = Stage.add(raised, new Picture(c, Theme.style, c.getDrawable(R.drawable.ic_music)), MediaBox.EDGE, at.coverY,
                at.cover, at.cover);
        appIcon = Stage.add(this, new ImageView(c), at.textX, at.textY + (at.line - MediaBox.ICON) / 2, MediaBox.ICON,
                MediaBox.ICON);
        appIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        appName = words(0, false, Theme.INK_2);
        status = at.full ? words(1, false, Theme.INK_2) : null;
        title = words(at.lines - 2, true, Theme.INK);
        artist = words(at.lines - 1, false, Theme.INK_2);
        line = Level.line(c, Theme.style);
        // The progress runs left to right in every language, so the elapsed time is always on the left.
        line.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        Stage.add(this, line, at.barX, at.barY - MediaBox.LINE / 2, at.barW, MediaBox.LINE);
        pos = at.full ? time(Gravity.LEFT) : null;
        dur = at.full ? time(Gravity.RIGHT) : null;
        controls = Stage.add(raised, new Controls(c), at.keysX(false), at.keysY, at.keysW(false), Controls.HEIGHT);
        like = Button.icon(c, Theme.style, Button.Kind.BARE, c.getDrawable(R.drawable.ic_heart), c.getString(R.string.cd_like))
                .quiet();
        Stage.add(this, like, at.likeX, at.likeY, Controls.HEIGHT, Controls.HEIGHT);
        like.setVisibility(View.GONE);
        like.setOnClickListener(v -> Media.get(c).like());
        setOnClickListener(v -> open());
    }

    /** One of the lines beside the cover, counted from the top; the first one has the icon of the player before it. */
    private TextView words(int n, boolean strong, int colour) {
        TextView t = Words.text(getContext(), TEXT, strong ? Words.medium : Words.regular, colour);
        float in = n == 0 ? MediaBox.NAME : 0;
        // A little higher than the line, for scripts with tall letters.
        addView(t, Stage.at(at.textX + in, at.textY + n * at.line - 4, at.textW(false) - in, at.line + 8));
        t.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);
        return t;
    }

    private TextView time(int side) {
        TextView t = Words.text(getContext(), TEXT, Words.regular, Theme.INK_2);
        addView(t, Stage.at(at.barX, at.barY - 18, at.barW, 36));
        t.setGravity(side | Gravity.CENTER_VERTICAL);
        return t;
    }

    private void open() {
        Context c = getContext();
        if (Media.askAccess(c)) return;
        Media m = Media.get(c);
        Apps.App a = m.has() ? Apps.get(c).find(m.pkg()) : null;
        if (a != null) Apps.get(c).launch(c, a);
        else Media.openPlayer(c);
    }

    /** What a player card shows of {@code m}, apart from the position, which some players report each second. */
    static Object[] now(Context c, Media m, Apps.App app) {
        PlaybackState.CustomAction like = m.likeAction();
        return new Object[] {app, m.has(), m.title(), m.artist(), m.art(), m.playing(), m.paused(), Media.allowed(c),
            m.pkg(), like == null ? null : like.getAction() + " " + like.getIcon()};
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
        boolean own = app != null && app.icon != null, allowed = Media.allowed(c);
        appIcon.setImageDrawable(own ? app.icon.drawable(getResources()) : c.getDrawable(R.drawable.ic_music));
        appIcon.setImageTintList(own ? null : ColorStateList.valueOf(Theme.INK_2));
        showLike(m, allowed && m.has() ? m.likeAction() : null);
        String state, track, by;
        if (!allowed) {
            state = c.getString(R.string.media_player);
            track = c.getString(R.string.media_allow_notif_short);
            by = c.getString(R.string.media_tap_to_show_short);
        } else if (!m.has()) {
            state = c.getString(R.string.media_nothing_playing);
            track = c.getString(R.string.media_no_music);
            by = c.getString(R.string.media_tap_to_open);
        } else {
            state = m.playing() ? c.getString(R.string.media_now_playing)
                    : m.paused() ? c.getString(R.string.media_paused) : "";
            track = track(c, m, app);
            by = m.artist() == null ? "" : m.artist();
        }
        cover.show(allowed && m.has() ? m.art() : null);
        float w = at.textW(like.getVisibility() == VISIBLE);
        String name = app != null ? app.label : c.getString(R.string.media_music);
        Words.textIn(appName, name, TEXT, w - MediaBox.NAME);
        if (status != null) {
            Words.textIn(status, state, TEXT, w);
            // With no state to name, the other lines close up around the middle, as the three of a low card stand. By whole
            // pixels, as letters between two of them are drawn with pieces missing.
            int gap = state.isEmpty() ? Env.px(at.line) : 0, down = gap / 2, up = down - gap;
            appIcon.setTranslationY(down);
            appName.setTranslationY(down);
            title.setTranslationY(up);
            artist.setTranslationY(up);
        }
        Words.titled(title, track, artist, by, TEXT, w);
        setContentDescription(Words.spoken(name, status == null ? "" : state,
                allowed ? track : c.getString(R.string.media_allow_notif),
                allowed ? by : c.getString(R.string.media_tap_to_show), c.getString(R.string.cd_open_player)));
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

    /**
     * Show the button to like the track, or none when the player has no such action. Its icon comes from the player, so
     * the liked or not-liked state matches it. What shares a line with the button makes room for it.
     */
    private void showLike(Media m, PlaybackState.CustomAction a) {
        boolean on = a != null;
        if (on) {
            Drawable d = null;
            try {
                if (a.getIcon() != 0) {
                    d = getContext().getPackageManager().getResourcesForApplication(m.pkg()).getDrawable(a.getIcon(), null);
                }
            } catch (PackageManager.NameNotFoundException | RuntimeException ignored) { }
            like.icon(d != null ? d : getContext().getDrawable(R.drawable.ic_heart));
        }
        if (on == (like.getVisibility() == VISIBLE)) return;
        like.setVisibility(on ? VISIBLE : GONE);
        controls.setLayoutParams(Stage.at(at.keysX(on), at.keysY, at.keysW(on), Controls.HEIGHT));
        for (TextView t : new TextView[] {appName, status, title, artist}) {
            if (t == null) continue;
            t.getLayoutParams().width = Env.px(at.textW(on) - (t == appName ? MediaBox.NAME : 0));
            t.requestLayout();
        }
    }

    /** The title of the track of {@code m}, or the name of its player, {@code app}, when it has none. */
    static String track(Context c, Media m, Apps.App app) {
        String t = m.title();
        return t != null ? t : app != null ? app.label
                : c.getString(m.playing() ? R.string.media_playing : R.string.media_music);
    }

    private void showProgress() {
        Media m = Media.get(getContext());
        long d = m.has() ? m.duration() : 0, p = m.has() ? m.position() : 0;
        shownPos = p;
        line.show(d > 0 ? p / (float) d : 0);
        if (!at.full) return;
        String now = MediaProgress.time(p), all = d > 0 ? MediaProgress.time(d) : "";
        Words.textIn(pos, now, TEXT, TIME_W);
        Words.textIn(dur, all, TEXT, TIME_W);
        // The elapsed time gets the room of the whole one, so the line only moves for a song with one more digit.
        int letters = 10 * all.length() + Math.max(now.length(), all.length());
        if (letters == timeLetters) return;
        timeLetters = letters;
        float before = Math.max(Words.width(pos), Words.width(dur)) + MediaBox.GAP;
        float after = all.isEmpty() ? 0 : Words.width(dur) + MediaBox.GAP;
        line.setLayoutParams(Stage.at(at.barX + (Stage.rtl ? after : before), at.barY - MediaBox.LINE / 2,
                at.barW - before - after, MediaBox.LINE));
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
}
