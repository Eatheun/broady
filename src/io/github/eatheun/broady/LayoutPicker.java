package io.github.eatheun.broady;

import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;

import java.util.Map;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Sample;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.ScrollMark;

/**
 * The pick of a Home layout, on the first-run card and in Settings: a tile for each curated layout, then for each in
 * the layouts folder in Broady's folder, that fits this window, with its name and a picture of it in the colours in
 * use, and the one Home uses marked. Tiles past the picker's width are scrolled to, and a bar under them shows there
 * are more. While there is a layout.json in Broady's folder, that file decides, so there is one tile, for the layout
 * Home uses, and nothing to tap. The files are read when the picker is built, the folder's off the main thread, and it
 * is built only while it is on screen.
 */
final class LayoutPicker extends HorizontalScrollView implements Runnable {
    private static final float GAP = 16;
    /**
     * Room around the tiles for their shadows, in units: the picker reaches this far past them on every side. What it
     * reaches under goes on top of it, as the picker takes every touch in this room.
     */
    static final float AROUND = 32;
    /** The gap between the tiles and the bar that says that there are more, in units. */
    private static final float MARK_GAP = 5;

    private final HomeActivity act;
    private final FrameLayout tiles;
    private final ScrollMark more = new ScrollMark(Theme.style);
    private final float tileW, tileH;
    private final int w, h;
    private final float scale;
    /** The tile of the layout Home uses, or the first one: in sight when tiles are added. */
    private View mark;
    private float next = AROUND;
    private int laidOut;
    /** The folder's layouts, by what a pick of one takes; null until they are read. */
    private Map<String, LayoutFile> folder;

    /** How wide a tile is when this many of them are {@code room} units wide. */
    static float tileWidth(float room, int inSight) {
        return (room + GAP) / inSight - GAP;
    }

    /** The height of the picker in units, with the room around tiles of this width. */
    static float height(float tileW) {
        return Sample.tileHeight(tileW) + 2 * AROUND;
    }

    /** The picker for a window of {@code w} by {@code h} pixels, with tiles this wide and high, in units. */
    LayoutPicker(HomeActivity a, int w, int h, float tileW, float tileH) {
        super(a);
        act = a;
        this.tileW = tileW;
        this.tileH = tileH;
        this.w = w;
        this.h = h;
        scale = Env.s;
        tiles = new FrameLayout(a);
        tiles.setClipChildren(false);
        tiles.setClipToPadding(false);
        // So that the last tile has its room too.
        tiles.setPaddingRelative(0, 0, Env.px(AROUND), 0);
        addView(tiles);
        setHorizontalScrollBarEnabled(false);
        LayoutFile used = Look.layout(a, w, h);
        if (used == null) return;
        if (Look.hasOwnLayout(a)) {
            tile(used, Look.used()).setClickable(false);
            return;
        }
        for (String pick : Look.CURATED) offer(Look.read(a, pick, w, h, scale), pick);
        new Thread(this, "layouts").start();
    }

    /** Read the folder's layouts, off the main thread, and then offer them, on it. */
    @Override public void run() {
        if (folder == null) {
            folder = Look.folder(act, w, h, scale);
            act.runOnUiThread(this);
        } else {
            for (String pick : folder.keySet()) offer(folder.get(pick), pick);
        }
    }

    /** A tile that puts this layout on Home, when it fits this window. */
    private void offer(LayoutFile f, String pick) {
        if (f.error == null) tile(f, pick).setOnClickListener(v -> act.changeLayout(pick));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (tiles.getWidth() == laidOut) return;
        laidOut = tiles.getWidth();
        scrollTo(mark.getRight() + Env.px(AROUND) - getWidth(), 0);
    }

    /** The bar stands right under the tiles, and not at the end of the room around them, where something else may be. */
    @Override protected void dispatchDraw(Canvas c) {
        c.clipRect(getScrollX(), 0, getScrollX() + getWidth(), getHeight());
        super.dispatchDraw(c);
        int around = Env.px(AROUND);
        more.drawAcross(c, getScrollX() + around, getWidth() - 2 * around,
                Env.px(AROUND + tileH + MARK_GAP), tiles.getWidth(), getWidth(), getScrollX());
    }

    private View tile(LayoutFile f, String pick) {
        boolean used = pick.equals(Look.used());
        View tile = Sample.tile(act, f, act.mirrors(f), Look.palette(act), R.string.settings_layout_title,
                f.title(pick), used);
        Stage.add(tiles, tile, next, AROUND, tileW, tileH);
        next += tileW + GAP;
        if (used || mark == null) mark = tile;
        return tile;
    }
}
