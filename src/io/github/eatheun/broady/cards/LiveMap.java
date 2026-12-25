package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.location.Location;
import android.util.Log;
import android.view.View;

import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.MapRules;
import io.github.eatheun.broady.core.TileSource;
import io.github.eatheun.broady.core.Tiles;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Ui;

/**
 * The live map: north at the top, centred on the position, with a car marker that turns with the direction of travel.
 * It is filled with the theme's map colour, which is all it shows before there is a position. The position is the last
 * fix, saved from the run before until GPS has a new one, so the marker is there from the start.
 *
 * <p>Tiles come only from the owner's tile source in tiles.json ({@link TileSource}), drawn muted in the theme's
 * {@code map} and {@code map-ink} colours ({@link MapRules#muted}), with the provider's attribution. Broady ships no
 * source: without one the map is a plain backdrop with the position, and nothing fetches tiles at all.
 *
 * <p>It draws again only when the picture changes: the first position, a turn of the marker, a tile that arrives, or,
 * with tiles, a move of at least a whole pixel. A parked car draws no map frames. A Google Maps route cannot be drawn
 * here; the turn panel shows its instructions.
 */
public final class LiveMap extends View implements Loc.Listener, Tiles.Listener {
    private static final int ZOOM = 16, TILE = 256;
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
    private final float attrScale = Math.max(1f, Ui.fontScale);
    private final RectF dst = new RectF();
    private final Path arrowPath = new Path();
    /** The position drawn, in tiles from the map's north-west corner at ZOOM; and whether there is one. */
    private double x, y;
    private boolean hasFix;
    private float bearing;
    private boolean hasBearing;
    /** Where the car is drawn, in units from the start edge and the top, or null for its usual place. */
    private float[] car;

    public LiveMap(Context c) {
        super(c);
        source = Look.tiles(c);
        tiles = source == null ? null : Tiles.get(c, source);
        halo.setColor(Ui.alpha(Ui.ACCENT, 0x33));
        ring.setColor(Ui.ON_ACCENT);
        dot.setColor(Ui.FILL_B);
        arrow.setColor(Ui.ON_ACCENT);
        attr.setColor(Ui.TEXT2);
        attr.setTextSize(Ui.pxf(10) * attrScale);
        attr.setTextAlign(Paint.Align.RIGHT);
        attrBg.setColor(Ui.OVER_B);
        if (tiles != null) tilePaint.setColorFilter(new ColorMatrixColorFilter(MapRules.muted(Ui.MAP, Ui.MAP_INK)));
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
        boolean moved = tiles != null && MapRules.moved(x, y, nx, ny, Ui.pxf(TILE));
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
        return MapRules.tilesHeld(getWidth(), getHeight(), Ui.pxf(TILE));
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        if (tiles != null) tiles.fit();
    }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(Ui.MAP);
        if (TRACING) Log.d(TRACE, hasFix ? "map drawn at a position" : "map drawn with no position");
        if (!hasFix) return;
        float w = getWidth(), h = getHeight(), ts = Ui.pxf(TILE);
        float cx = car == null ? w * MapRules.CAR_X : Ui.pxf(car[0]), cy = car == null ? h * MapRules.CAR_Y : Ui.pxf(car[1]);
        if (Ui.layoutRtl) cx = w - cx;

        if (tiles != null) {
            int n = 1 << ZOOM;
            int x0 = (int) Math.floor(x - cx / ts), x1 = (int) Math.floor(x + (w - cx) / ts);
            int y0 = (int) Math.floor(y - cy / ts), y1 = (int) Math.floor(y + (h - cy) / ts);
            for (int ty = y0; ty <= y1; ty++) {
                if (ty < 0 || ty >= n) continue;
                for (int tx = x0; tx <= x1; tx++) {
                    Bitmap b = tiles.get(ZOOM, ((tx % n) + n) % n, ty);
                    if (b == null) continue;
                    float left = cx + (float) ((tx - x) * ts), top = cy + (float) ((ty - y) * ts);
                    dst.set(left, top, left + ts, top + ts);
                    c.drawBitmap(b, null, dst, tilePaint);
                }
            }
        }

        // The car marker: a blue circle with a white edge and an arrow for the direction of travel.
        c.drawCircle(cx, cy, Ui.pxf(24), halo);
        c.drawCircle(cx, cy, Ui.pxf(MapRules.CAR_RADIUS), ring);
        c.drawCircle(cx, cy, Ui.pxf(11), dot);
        if (hasBearing) {
            float r = Ui.pxf(7);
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
            c.drawCircle(cx, cy, Ui.pxf(4), arrow);
        }

        // The provider's attribution, small in the top corner that the instruction box leaves free.
        if (tiles == null || source.attribution.isEmpty()) return;
        float tw = attr.measureText(source.attribution), pad = Ui.pxf(5), th = Ui.pxf(14) * attrScale;
        float right = Ui.layoutRtl ? Ui.pxf(6) + tw + pad * 2 : w - Ui.pxf(6);
        dst.set(right - tw - pad * 2, Ui.pxf(6), right, Ui.pxf(6) + th);
        c.drawRoundRect(dst, Ui.pxf(4), Ui.pxf(4), attrBg);
        c.drawText(source.attribution, right - pad, Ui.pxf(6) + th - Ui.pxf(4) * attrScale, attr);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Loc.get(getContext()).add(this);
        if (tiles != null) tiles.add(this);
    }

    @Override protected void onDetachedFromWindow() {
        Loc.get(getContext()).remove(this);
        if (tiles != null) tiles.remove(this);
        super.onDetachedFromWindow();
    }
}
