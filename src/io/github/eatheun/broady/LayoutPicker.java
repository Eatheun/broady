package io.github.eatheun.broady;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import java.util.Map;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Ui;

/**
 * The pick of a Home layout, on the first-run card and in Settings: a tile for each curated layout, then for each in the
 * layouts folder in Broady's folder, that fits this window, with its name and a small drawing of it, and the one Home
 * uses marked. Tiles past the picker's width are scrolled to, and a bar under them shows there are more. While there is
 * a layout.json in Broady's folder, that file decides, so there is one tile, for the layout Home uses, and nothing to
 * tap. The files are read when the picker is built, the folder's off the main thread, and it is built only while it is
 * on screen.
 */
final class LayoutPicker extends HorizontalScrollView implements Runnable {
    private static final float PREVIEW_W = 208, TILE_W = PREVIEW_W + 16, GAP = 12;
    /** The height in units of the scroll bar under the tiles. */
    static final float BAR = 8;

    private final HomeActivity act;
    private final boolean menuAtEnd;
    private final FrameLayout tiles;
    /** The tile of the layout Home uses, or the first one: in sight when tiles are added. */
    private View mark;
    private float next, scale;
    private int laidOut, w, h;
    /** The folder's layouts, by what a pick of one takes; null until they are read. */
    private Map<String, LayoutFile> more;

    /** The width in units of the whole tiles that fit in {@code room} units. */
    static float width(float room) {
        return (float) Math.floor((room + GAP) / (TILE_W + GAP)) * (TILE_W + GAP) - GAP;
    }

    /** The height of a drawing in units, for a window as wide and high as this one. */
    private static float previewH() {
        return PREVIEW_W * Ui.screenH / Ui.screenW;
    }

    /** The height in units of the tiles and the scroll bar under them. */
    static float height() {
        return previewH() + 56 + BAR;
    }

    /**
     * The picker for a Home built at {@code w} by {@code h} pixels; {@code menuAtEnd} says the menu position puts a start
     * shell at the end edge.
     */
    LayoutPicker(HomeActivity a, int w, int h, boolean menuAtEnd) {
        super(a);
        act = a;
        this.menuAtEnd = menuAtEnd;
        tiles = new FrameLayout(a);
        addView(tiles);
        setPadding(0, 0, 0, Env.px(BAR));
        setScrollBarStyle(SCROLLBARS_OUTSIDE_OVERLAY);
        setScrollbarFadingEnabled(false);
        LayoutFile used = Look.layout(a, w, h);
        if (used == null) return;
        if (Look.hasOwnLayout(a)) {
            tile(used, Look.used());
            return;
        }
        this.w = w;
        this.h = h;
        scale = Env.s;
        for (String pick : Look.CURATED) offer(Look.read(a, pick, w, h, scale), pick);
        new Thread(this, "layouts").start();
    }

    /** Read the folder's layouts, off the main thread, and then offer them, on it. */
    @Override public void run() {
        if (more == null) {
            more = Look.folder(act, w, h, scale);
            act.runOnUiThread(this);
        } else {
            for (String pick : more.keySet()) offer(more.get(pick), pick);
        }
    }

    /** A tile that puts this layout on Home, when it fits this window. */
    private void offer(LayoutFile f, String pick) {
        if (f.error != null) return;
        View tile = tile(f, pick);
        Ui.pressable(tile, 16);
        tile.setOnClickListener(v -> act.changeLayout(pick));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (tiles.getWidth() == laidOut) return;
        laidOut = tiles.getWidth();
        scrollTo(mark.getRight() - getWidth(), 0);
    }

    /**
     * The next tile, a layout drawn to scale and in Home's order: the map and the panels in their colours, and the shell
     * and every other card in theirs by day. By night those are nearly the map's, and in high contrast by day they are
     * the panels', so both are then drawn in the faintest text colour, which stands out from the map and the panels. The
     * drawing is mirrored when Home is. A format 2 layout fills the screen; a format 1 layout, the stage, under the
     * shell Home puts across its top.
     */
    private View tile(LayoutFile f, String pick) {
        boolean grid = f.format == LayoutFile.GRID, used = pick.equals(Look.used());
        String name = f.title(pick);
        float ph = previewH(), k = grid ? PREVIEW_W / Ui.screenW : Math.min(PREVIEW_W / Ui.W, ph / Ui.H);
        FrameLayout tile = Ui.add(tiles, new FrameLayout(act), next, 0, TILE_W, ph + 56);
        next += TILE_W + GAP;
        if (used || mark == null) mark = tile;
        tile.setBackground(used ? Ui.accent(16) : Ui.field(16));
        tile.setSelected(used);
        tile.setContentDescription(Ui.spoken(act.getString(R.string.settings_layout_title), name));
        FrameLayout preview = Ui.add(tile, new FrameLayout(act), 8, 8, PREVIEW_W, ph);
        preview.setBackground(Ui.round(Ui.WINDOW, 8));
        Ui.clip(preview, 8);
        float mirror = f.mirrored(menuAtEnd) ? Ui.screenW : 0;
        boolean strong = Ui.dark || Ui.contrast;
        int card = strong ? Ui.TEXT3 : Ui.CARD_T, shell = strong ? Ui.TEXT3 : Ui.SIDE_A;
        if (grid) {
            if (f.map) box(preview, f.area, k, mirror, Ui.MAP);
            for (LayoutFile.Card c : f.panels) box(preview, c, k, mirror, Ui.WINDOW);
        }
        for (LayoutFile.Card c : f.cards()) box(preview, c, k, mirror, "map".equals(c.id) ? Ui.MAP : card);
        if (grid) box(preview, f.shell, k, mirror, shell);
        else Ui.add(preview, new View(act), 0, 0, PREVIEW_W, LayoutFile.TOP_DEPTH * k).setBackgroundColor(shell);
        TextView t = Ui.add(tile, Ui.text(act, 24, Ui.medium, used ? Ui.ON_ACCENT : Ui.TEXT), 8, ph + 14, PREVIEW_W, 32);
        t.setGravity(Gravity.CENTER);
        Ui.textIn(t, name, 24, PREVIEW_W);
        return tile;
    }

    /** One part of a drawing, at {@code k} of its size, flat in one colour; {@code mirror} is the width to mirror in, or 0. */
    private void box(FrameLayout preview, LayoutFile.Card c, float k, float mirror, int color) {
        float x = mirror > 0 ? mirror - c.x - c.w : c.x;
        Ui.add(preview, new View(act), x * k, c.y * k, c.w * k, c.h * k).setBackgroundColor(color);
    }
}
