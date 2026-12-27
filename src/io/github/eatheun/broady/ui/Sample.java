package io.github.eatheun.broady.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import java.util.function.ToIntFunction;

import io.github.eatheun.kit.Colours;
import io.github.eatheun.kit.Style;
import io.github.eatheun.kit.Tile;

/**
 * A small picture of Home in one layout and one palette, by day or by night and in the contrast that is set: the map,
 * and on it the panels, the cards and the shell where the layout has them. Bars stand for texts, so it is the same in
 * every language. It is drawn from the layout whenever its view is, and no image of it is kept.
 */
public final class Sample extends Drawable {
    private static final float PLATE = Style.BUTTON_CORNER, COVER = Style.SMALL_CORNER;
    /** A bar that stands for a text, and the parts of the cards, in units. */
    private static final float BAR = 28, LINE = 6, MARK = 64, KEY = 76, PLAY = 76;
    /** How far the shadow of a card reaches under it, and how strong it is by day and by night, of 255. */
    private static final int SHADOW = 12, SHADOW_DAY = 0x29, SHADOW_NIGHT = 0x73;

    private final LayoutFile layout;
    /** Whether x is measured from the right. */
    private final boolean mirrored;
    private final ToIntFunction<String> colours;
    private final Pen pen = new Pen();
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** The size of the screen the layout is for, in units. */
    private final float wide, high;
    /** Pixels to a unit, and how much further apart things are across and down, so that the picture is filled. */
    private float unit, across, down;

    /** @param layout may be null for a Home that no layout loads for, which is empty */
    private Sample(LayoutFile layout, boolean mirrored, Palette palette) {
        this.layout = layout;
        this.mirrored = mirrored;
        colours = palette.look(Theme.dark, Theme.contrast);
        boolean grid = layout == null || layout.format == LayoutFile.GRID;
        wide = grid ? Stage.screenW : Stage.W;
        high = grid ? Stage.screenH : Stage.H;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
    }

    /**
     * A tile to pick this layout, or this palette, by: the picture over its name.
     *
     * @param mirrored whether Home shows the layout mirrored, from left to right
     * @param of what it is one of, which a screen reader says first
     */
    public static Tile tile(Context c, LayoutFile layout, boolean mirrored, Palette palette, int of, String name,
            boolean picked) {
        Tile t = new Tile(c, Theme.style, new Sample(layout, mirrored, palette), name);
        t.setSelected(picked);
        t.setContentDescription(Words.spoken(c.getString(of), name));
        return t;
    }

    /** The height of a tile {@code width} units wide whose picture has the shape of the screen. */
    public static float tileHeight(float width) {
        return Tile.height(width, Stage.screenH / Stage.screenW);
    }

    @Override protected void onBoundsChange(Rect b) {
        unit = Math.min(b.width() / wide, b.height() / high);
        across = b.width() / wide / unit;
        down = b.height() / high / unit;
    }

    @Override public void draw(Canvas c) {
        boolean map = layout != null && layout.map;
        c.save();
        c.clipRect(getBounds());
        c.translate(getBounds().left, getBounds().top);
        c.scale(unit, unit);
        box(c, 0, 0, wide * across, high * down, 0, map ? Palette.MAP : Colours.GROUND);
        if (map) roads(c);
        if (layout != null) {
            for (LayoutFile.Card panel : layout.panels) plain(c, panel, Colours.GROUND);
            for (LayoutFile.Card card : layout.cards()) {
                if (card.id.equals("map")) plain(c, card, Palette.MAP);
                else card(c, card);
            }
            shell(c);
        }
        c.restore();
    }

    private int in(String colour) {
        return colours.applyAsInt(colour);
    }

    private void box(Canvas c, float x, float y, float w, float h, float corner, String colour) {
        pen.box(c, x, y, w, h, corner, in(colour));
    }

    /** Where a part of the layout is in the picture. */
    private RectF place(LayoutFile.Card at) {
        float x = mirrored ? wide - at.x - at.w : at.x;
        return new RectF(x * across, at.y * down, (x + at.w) * across, (at.y + at.h) * down);
    }

    private void plain(Canvas c, LayoutFile.Card at, String colour) {
        RectF r = place(at);
        box(c, r.left, r.top, r.width(), r.height(), 0, colour);
    }

    /** Three roads, in the widest part the panels leave of the map. */
    private void roads(Canvas c) {
        float[] free = layout.free(wide);
        float from = free[0], room = free[1];
        Matrix m = new Matrix();
        m.setScale(room / Stage.W * across, high / Stage.H * down);
        m.postTranslate((mirrored ? wide - from - room : from) * across, 0);
        stroke.setColor(in(Colours.WELL));
        Path road = new Path();
        road.moveTo(480, -20);
        road.cubicTo(600, 250, 720, 400, 760, 740);
        road(c, road, m, 34);
        road.moveTo(-20, 446);
        road.cubicTo(400, 403, 800, 504, 1300, 432);
        road(c, road, m, 20);
        road.moveTo(900, -20);
        road.lineTo(1010, 740);
        road(c, road, m, 14);
    }

    private void road(Canvas c, Path road, Matrix m, float width) {
        road.transform(m);
        stroke.setStrokeWidth(width);
        c.drawPath(road, stroke);
        road.rewind();
    }

    /** The shell as a card with a gap to the edges of the screen, and the mark behind its first button. */
    private void shell(Canvas c) {
        LayoutFile.Card at = layout.shell != null ? layout.shell
                : new LayoutFile.Card(LayoutFile.TOP, 0, 0, wide, LayoutFile.TOP_DEPTH);
        float gap = LayoutFile.GAP;
        RectF r = place(at);
        boolean start = LayoutFile.START.equals(at.id);
        // Only the side to the cards has no gap of its own: the cards keep one to it.
        if (!LayoutFile.BOTTOM.equals(at.id)) r.top += gap;
        if (!LayoutFile.TOP.equals(at.id)) r.bottom -= gap;
        if (!start || !mirrored) r.left += gap;
        if (!start || mirrored) r.right -= gap;
        plate(c, r);
        float in = (Math.min(r.width(), r.height()) - MARK) / 2, first = mirrored ? r.right - gap - MARK : r.left + gap;
        box(c, start ? r.left + in : first, r.top + (start ? gap : in), MARK, MARK, PLATE, Colours.SOFT);
    }

    private void card(Canvas c, LayoutFile.Card at) {
        RectF r = place(at);
        plate(c, r);
        c.save();
        c.translate(r.left, r.top);
        float w = r.width(), h = r.height(), middle = h / 2;
        switch (at.id) {
            case "turn":
                box(c, 24, middle - 44, 88, 88, PLATE, Colours.ACCENT);
                words(c, 136, middle, w);
                break;
            case "speed":
            case "drive":
                float ring = Math.min(92, h / 3);
                dial(c, ring + 36, middle, ring);
                words(c, 2 * ring + 72, middle, w);
                break;
            case "media":
                float cover = Math.min(h - 32, w * .3f);
                box(c, 16, 16, cover, cover, COVER, Colours.SOFT);
                words(c, cover + 40, 72, w);
                box(c, (w - PLAY) / 2, h - 26 - PLAY, PLAY, PLAY, PLAY / 2, Colours.ACCENT);
                break;
            case "shortcuts":
                for (int i = 0; i < 4; i++) {
                    float x = w / 2 + (i % 2 == 0 ? -85 : 85), y = middle + (i < 2 ? -55 : 55);
                    box(c, x - KEY / 2, y - KEY / 2, KEY, KEY, PLATE, Colours.WELL_2);
                }
                break;
            default:
                words(c, 24, middle, w);
        }
        c.restore();
    }

    /** An empty card: with its shadow, or in high contrast with a line around it. */
    private void plate(Canvas c, RectF r) {
        float w = r.width(), h = r.height(), corner = Style.CARD_CORNER;
        if (Theme.contrast) {
            pen.framed(c, r.left, r.top, w, h, corner, in(Colours.CARD), in(Colours.LINE), LINE);
            return;
        }
        int shadow = Theme.alpha(in(Colours.SHADOW), Theme.dark ? SHADOW_NIGHT : SHADOW_DAY);
        pen.box(c, r.left, r.top + SHADOW, w, h, corner, shadow);
        pen.box(c, r.left, r.top, w, h, corner, in(Colours.CARD));
    }

    /**
     * Two texts from {@code x}, a longer one over a quiet one, around the height {@code y} of a card {@code w} wide.
     */
    private void words(Canvas c, float x, float y, float w) {
        float room = Math.min(190, w - x - 24);
        if (room < BAR) return;
        box(c, x, y - 41, room, BAR, BAR / 2, Colours.INK);
        box(c, x, y + 13, room * .65f, BAR, BAR / 2, Colours.INK_2);
    }

    /** The ring of the speed, with a part of it filled. */
    private void dial(Canvas c, float x, float y, float r) {
        stroke.setStrokeWidth(r * .26f);
        stroke.setColor(in(Colours.WELL));
        c.drawCircle(x, y, r, stroke);
        stroke.setColor(in(Colours.ACCENT));
        c.drawArc(x - r, y - r, x + r, y + r, 135, 115, false, stroke);
    }

    @Override public void setAlpha(int alpha) { }

    @Override public void setColorFilter(ColorFilter f) { }

    @Override public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
