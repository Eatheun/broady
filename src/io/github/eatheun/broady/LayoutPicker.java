package io.github.eatheun.broady;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Ui;

/**
 * The pick of a Home layout, on the first-run card and in Settings: a tile for each curated layout that fits this
 * window, with its name and a small drawing of it, and the one Home uses marked. While there is a layout.json in Broady's
 * folder, that file decides, so there is one tile, for the layout Home uses, and nothing to tap. The files are read
 * when the picker is built, and it is built only while it is on screen.
 */
final class LayoutPicker extends FrameLayout {
    private static final float PREVIEW_W = 208, TILE_W = PREVIEW_W + 16, GAP = 12;
    /** The width of the three tiles, in units. */
    static final float WIDTH = 3 * TILE_W + 2 * GAP;

    private final HomeActivity act;
    private final boolean menuAtEnd;

    /** The height of a tile in units, for a window as wide and high as this one. */
    static float height() {
        return PREVIEW_W * Ui.screenH / Ui.screenW + 56;
    }

    /**
     * The picker for a Home built at {@code w} by {@code h} pixels; {@code menuAtEnd} says the menu position puts a start
     * shell at the end edge.
     */
    LayoutPicker(HomeActivity a, int w, int h, boolean menuAtEnd) {
        super(a);
        act = a;
        this.menuAtEnd = menuAtEnd;
        LayoutFile used = Look.layout(a, w, h);
        if (used == null) return;
        if (Look.hasOwnLayout(a)) {
            tile(0, used, Look.ownLayout() ? Look.LAYOUT_NAME : used.name, true);
            return;
        }
        float x = 0;
        for (int i = 0; i < Look.CURATED.length; i++) {
            LayoutFile f = Look.curated(a, i, w, h);
            if (f.error != null) continue;
            final int k = i;
            View tile = tile(x, f, f.name, f.name.equals(used.name));
            Ui.pressable(tile, 16);
            tile.setOnClickListener(v -> act.changeLayout(k));
            x += TILE_W + GAP;
        }
    }

    /**
     * A layout drawn to scale and in Home's order: the map in the map colour, the panels and shell in their colours, every
     * other card as a card, mirrored when Home is. A format 2 layout fills the screen; a format 1 layout, the stage,
     * under the shell Home puts across its top.
     */
    private View tile(float x, LayoutFile f, String name, boolean used) {
        boolean grid = f.format == LayoutFile.GRID;
        float ph = height() - 56, k = grid ? PREVIEW_W / Ui.screenW : Math.min(PREVIEW_W / Ui.W, ph / Ui.H);
        FrameLayout tile = Ui.add(this, new FrameLayout(act), x, 0, TILE_W, ph + 56);
        tile.setBackground(used ? Ui.accent(16) : Ui.field(16));
        tile.setSelected(used);
        tile.setContentDescription(Ui.spoken(act.getString(R.string.settings_layout_title), name));
        FrameLayout preview = Ui.add(tile, new FrameLayout(act), 8, 8, PREVIEW_W, ph);
        preview.setBackground(Ui.round(Ui.WINDOW, 8));
        Ui.clip(preview, 8);
        float mirror = f.mirrored(menuAtEnd) ? Ui.screenW : 0;
        if (grid) {
            if (f.map) box(preview, f.area, k, mirror, Ui.MAP);
            for (LayoutFile.Card c : f.panels) box(preview, c, k, mirror, Ui.WINDOW);
        }
        for (LayoutFile.Card c : f.cards()) box(preview, c, k, mirror, "map".equals(c.id) ? Ui.MAP : Ui.CARD_T);
        if (grid) box(preview, f.shell, k, mirror, Ui.SIDE_A);
        else Ui.add(preview, new View(act), 0, 0, PREVIEW_W, LayoutFile.TOP_DEPTH * k).setBackgroundColor(Ui.SIDE_A);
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
