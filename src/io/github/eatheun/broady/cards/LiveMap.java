package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.location.Location;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;

import java.util.Arrays;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.MapRules;
import io.github.eatheun.broady.core.TileSource;
import io.github.eatheun.broady.core.Tiles;
import io.github.eatheun.broady.core.TilesCache;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;

/**
 * The live map: north at the top, centred on the position, with a car marker that turns with the direction of travel.
 * It is filled with the theme's map colour, which is all it shows before there is a position. The position is the last
 * fix, saved from the run before until GPS has a new one, so the marker is there from the start.
 *
 * <p>Tiles come only from the owner's tile source in tiles.json ({@link TileSource}), drawn muted in the theme's
 * {@code map} and {@code map-ink} colours ({@link MapRules#muted}), with the provider's attribution. Broady ships no
 * source: without one the map is a plain backdrop with the position, and nothing fetches tiles at all.
 *
 * <p>It draws again only when the picture changes (docs/ARCHITECTURE.md says when), so a parked car draws no map frames.
 * A Google Maps route cannot be drawn here; the turn panel shows its instructions.
 */
public final class LiveMap extends View implements Loc.Listener, Tiles.Listener, ViewTreeObserver.OnGlobalLayoutListener {
    private static final int ZOOM = 16, TILE = 256;
    /**
     * The height of the provider's credit, and what it keeps from the sides and from the top and bottom of the map, clear
     * of a round corner. It fits the strip between the cards of Home and the edge of the screen, and the one under the trip
     * line of the drive card ({@link TurnBox#FOOT}).
     */
    private static final float CREDIT_H = 12, CREDIT_SIDE = 10, CREDIT_GAP = 2;
    /** With {@code adb shell setprop log.tag.BroadyMap DEBUG} before Broady starts, each map frame is logged; CI counts them. */
    private static final String TRACE = "BroadyMap";
    private static final boolean TRACING = Log.isLoggable(TRACE, Log.DEBUG);

    private final TileSource source;
    /** The tiles of the source, or null when there is none. */
    private final Tiles tiles;
    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG), arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint attr = new Paint(Paint.ANTI_ALIAS_FLAG), attrBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float attrScale = Math.max(1f, Words.scale);
    /** The provider's credit, or empty when there is none; its size, and where nothing covers it. */
    private final String credit;
    private final float creditW, creditH;
    private float[] creditAt = {0, 0};
    private final RectF dst = new RectF();
    private final Path arrowPath = new Path();
    /** The position drawn, in tiles from the map's north-west corner at ZOOM; and whether there is one. */
    private double x, y;
    private boolean hasFix;
    private float bearing;
    private boolean hasBearing;
    /** Where the car is drawn, in units from the start edge and the top, or null for its usual place. */
    private float[] car;
    /** The tiles of the last frame, by row. */
    private long[] keys = {};

    public LiveMap(Context c) {
        super(c);
        source = Look.tiles(c);
        tiles = source == null ? null : Tiles.get(c, source);
        halo.setColor(Theme.alpha(Theme.ACCENT, 0x33));
        // White or near it, by day and by night, so the car stands out from the roads.
        ring.setColor(Theme.dark ? Theme.INK : Theme.ON_ACCENT);
        dot.setColor(Theme.ACCENT_2);
        arrow.setColor(Theme.ON_ACCENT);
        attr.setColor(Theme.INK_2);
        attr.setTextSize(Env.pxf(10) * attrScale);
        attrBg.setColor(Theme.CARD_2);
        credit = tiles == null ? "" : source.attribution;
        creditW = attr.measureText(credit) + 2 * Env.pxf(5);
        creditH = Env.pxf(CREDIT_H);
        if (tiles != null) tilePaint.setColorFilter(new ColorMatrixColorFilter(MapRules.muted(Theme.MAP, Theme.MAP_INK)));
    }

    /** Draw the car at a place in units from the start edge and the top, clear of what lies on the map; null: as usual. */
    void carAt(float[] at) {
        if (at == car) return;
        car = at;
        invalidate();
    }

    @Override public void onLocation(Location l) {
        if (l == null) return;
        double nx = MapRules.tileX(l.getLongitude(), ZOOM), ny = MapRules.tileY(l.getLatitude(), ZOOM);
        // A heading from GPS only means something while moving; while stopped, keep the last heading.
        boolean moving = l.hasBearing() && l.getSpeed() > 1f;
        boolean turn = moving && (!hasBearing || Math.abs(l.getBearing() - bearing) > 3f);
        // Without tiles a move changes nothing on screen: the marker stays where it is on the plain backdrop.
        boolean moved = tiles != null && MapRules.moved(x, y, nx, ny, Env.pxf(TILE));
        if (hasFix && !moved && !turn) return;
        hasFix = true;
        x = nx;
        y = ny;
        if (moving) {
            bearing = l.getBearing();
            hasBearing = true;
        }
        invalidate();
    }

    @Override public void onTile() {
        invalidate();
    }

    @Override public int tilesHeld() {
        return MapRules.tilesHeld(getWidth(), getHeight(), Env.pxf(TILE));
    }

    @Override public int tilesDrawn() {
        return keys.length;
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        if (tiles != null) tiles.fit();
    }

    /** The screen was laid out: a card or a box over the map may have come, gone or moved, so the credit's place may. */
    @Override public void onGlobalLayout() {
        if (!isShown() || getWidth() == 0) return;
        // What is over the map is beside it in its parent, or, when it fills that alone, beside the parent.
        View v = this;
        float left = 0, top = 0;
        ViewParent p = getParent();
        while (p instanceof ViewGroup && ((ViewGroup) p).getChildCount() == 1) {
            left += v.getLeft();
            top += v.getTop();
            v = (View) p;
            p = v.getParent();
        }
        if (!(p instanceof ViewGroup)) return;
        left += v.getLeft();
        top += v.getTop();
        ViewGroup group = (ViewGroup) p;
        float[] over = new float[4 * group.getChildCount()];
        int n = 0;
        for (int i = group.indexOfChild(v) + 1; i < group.getChildCount(); i++) {
            View o = group.getChildAt(i);
            if (o.getVisibility() != VISIBLE) continue;
            over[n++] = o.getLeft() - left;
            over[n++] = o.getTop() - top;
            over[n++] = o.getRight() - left;
            over[n++] = o.getBottom() - top;
        }
        float r = Env.pxf(MapRules.CAR_RADIUS), cx = carX(), cy = carY();
        over[n++] = cx - r;
        over[n++] = cy - r;
        over[n++] = cx + r;
        over[n++] = cy + r;
        float[] at = MapRules.credit(getWidth(), getHeight(), creditW, creditH, Env.pxf(CREDIT_SIDE),
                Env.pxf(CREDIT_GAP), Stage.rtl, Arrays.copyOf(over, n));
        if (Arrays.equals(at, creditAt)) return;
        creditAt = at;
        invalidate();
    }

    private float carX() {
        float at = car == null ? getWidth() * MapRules.CAR_X : Env.pxf(car[0]);
        return Stage.rtl ? getWidth() - at : at;
    }

    private float carY() {
        return car == null ? getHeight() * MapRules.CAR_Y : Env.pxf(car[1]);
    }

    @Override protected void onDraw(Canvas c) {
        if (TRACING) Log.d(TRACE, hasFix ? "map drawn at a position" : "map drawn with no position");
        float cx = carX(), cy = carY();
        c.drawColor(Theme.MAP);
        if (!hasFix) return;
        if (tiles != null) drawTiles(c, cx, cy);

        // The car marker: a disc in the accent with an edge and an arrow for the direction of travel.
        c.drawCircle(cx, cy, Env.pxf(34), halo);
        c.drawCircle(cx, cy, Env.pxf(MapRules.CAR_RADIUS), ring);
        c.drawCircle(cx, cy, Env.pxf(MapRules.CAR_RADIUS - 4), dot);
        if (hasBearing) {
            float r = Env.pxf(9);
            arrowPath.reset();
            arrowPath.moveTo(0, -r);
            arrowPath.lineTo(r * 0.75f, r * 0.8f);
            arrowPath.lineTo(0, r * 0.4f);
            arrowPath.lineTo(-r * 0.75f, r * 0.8f);
            arrowPath.close();
            c.save();
            c.translate(cx, cy);
            c.rotate(bearing);
            c.drawPath(arrowPath, arrow);
            c.restore();
        } else {
            c.drawCircle(cx, cy, Env.pxf(6), arrow);
        }

        // The provider's credit, small, where nothing covers it.
        if (credit.isEmpty()) return;
        dst.set(creditAt[0], creditAt[1], creditAt[0] + creditW, creditAt[1] + creditH);
        c.drawRoundRect(dst, Env.pxf(4), Env.pxf(4), attrBg);
        c.drawText(credit, dst.left + Env.pxf(5), dst.bottom - Env.pxf(3), attr);
    }

    /** The tiles around the car; then ask for what is not there yet. */
    private void drawTiles(Canvas c, float cx, float cy) {
        float ts = Env.pxf(TILE);
        int n = 1 << ZOOM;
        int x0 = (int) Math.floor(x - cx / ts), cols = (int) Math.floor(x + (getWidth() - cx) / ts) - x0 + 1;
        int y0 = (int) Math.floor(y - cy / ts), rows = (int) Math.floor(y + (getHeight() - cy) / ts) - y0 + 1;
        // The map ends at the top and the bottom of the world.
        rows = Math.min(rows, n - y0);
        if (y0 < 0) {
            rows += y0;
            y0 = 0;
        }
        int count = cols * Math.max(0, rows);
        if (keys.length != count) keys = new long[count];
        boolean ask = false;
        for (int i = 0; i < count; i++) {
            keys[i] = TilesCache.key(ZOOM, Math.floorMod(x0 + i % cols, n), y0 + i / cols);
            Tiles.Held t = tiles.get(keys[i]);
            ask |= t == null || t.old;
            if (t == null) continue;
            float left = cx + (float) ((x0 + i % cols - x) * ts), top = cy + (float) ((y0 + i / cols - y) * ts);
            dst.set(left, top, left + ts, top + ts);
            c.drawBitmap(t.picture, null, dst, tilePaint);
        }
        if (!ask) return;
        int[] order = MapRules.nearestLast(cols, rows, x - x0, y - y0);
        long[] wanted = new long[count];
        for (int i = 0; i < count; i++) wanted[i] = keys[order[i]];
        tiles.ask(wanted);
    }

    /** Only a map that can be seen is told of tiles, and only for one are they fetched. */
    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (tiles == null) return;
        if (visible) {
            tiles.add(this);
            invalidate();
        } else {
            tiles.remove(this);
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Loc.get(getContext()).add(this);
        if (!credit.isEmpty()) getViewTreeObserver().addOnGlobalLayoutListener(this);
    }

    @Override protected void onDetachedFromWindow() {
        Loc.get(getContext()).remove(this);
        if (tiles != null) tiles.remove(this);
        getViewTreeObserver().removeOnGlobalLayoutListener(this);
        super.onDetachedFromWindow();
    }
}
