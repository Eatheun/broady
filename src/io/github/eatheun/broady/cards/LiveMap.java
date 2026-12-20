package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.location.Location;
import android.view.View;

import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Tiles;
import io.github.eatheun.broady.ui.Ui;

/**
 * The live map in the navigation box: OpenStreetMap tiles centred on the GPS position, north at the top, with a car
 * marker that turns with the direction of travel. Before there is a GPS fix this view is transparent, so the decorative
 * map (MapDecor) behind it is what shows. A Google Maps route cannot be drawn here; DriveCard draws its turn instructions.
 */
public final class LiveMap extends View implements Loc.Listener, Tiles.Listener {
    private static final int ZOOM = 16, TILE = 256;
    /** The car position in the box (a fraction of width/height, from the start edge): slightly low and away from the instruction box. */
    private static final float CAR_X = 0.62f, CAR_Y = 0.56f;

    private final String style = Tiles.OSM;
    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG), arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint attr = new Paint(Paint.ANTI_ALIAS_FLAG), attrBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int base = Ui.dark ? 0xFF262A33 : 0xFFF2EFE9;
    private final float attrScale = Math.max(1f, Ui.fontScale);
    private final RectF dst = new RectF();
    private final Path arrowPath = new Path();
    private double lat = Double.NaN, lon;
    private float bearing;
    private boolean hasBearing;

    public LiveMap(Context c) {
        super(c);
        halo.setColor(Ui.ACCENT & 0x00FFFFFF | 0x33000000);
        ring.setColor(Ui.WHITE);
        dot.setColor(Ui.FILL_B);
        arrow.setColor(Ui.WHITE);
        attr.setColor(Ui.dark ? 0xCCFFFFFF : 0xCC333333);
        attr.setTextSize(Ui.pxf(10) * attrScale);
        attr.setTextAlign(Paint.Align.RIGHT);
        attrBg.setColor(Ui.dark ? 0x80000000 : 0x99FFFFFF);
        if (Ui.dark) tilePaint.setColorFilter(new ColorMatrixColorFilter(darkMatrix()));
    }

    /**
     * A dark map from light tiles: invert the colours, rotate the hue by 180 degrees so water stays blue and parks stay
     * green, then darken it with a slight blue-violet tint so it suits the Dark theme.
     */
    private static ColorMatrix darkMatrix() {
        ColorMatrix m = new ColorMatrix(new float[] {
            -1, 0, 0, 0, 255,
            0, -1, 0, 0, 255,
            0, 0, -1, 0, 255,
            0, 0, 0, 1, 0,
        });
        m.postConcat(new ColorMatrix(new float[] {
            -0.574f, 1.430f, 0.144f, 0, 0,
            0.426f, 0.430f, 0.144f, 0, 0,
            0.426f, 1.430f, -0.856f, 0, 0,
            0, 0, 0, 1, 0,
        }));
        m.postConcat(new ColorMatrix(new float[] {
            0.72f, 0, 0, 0, 12,
            0, 0.74f, 0, 0, 14,
            0, 0, 0.86f, 0, 26,
            0, 0, 0, 1, 0,
        }));
        return m;
    }

    public boolean hasFix() {
        return !Double.isNaN(lat);
    }

    @Override public void onLocation(Location l) {
        if (l == null) return;
        boolean moved = Double.isNaN(lat) || Math.abs(l.getLatitude() - lat) > 2e-6 || Math.abs(l.getLongitude() - lon) > 2e-6;
        // A heading from GPS only means something while moving; while stopped, keep the last heading.
        boolean turn = l.hasBearing() && l.getSpeed() > 1f && Math.abs(l.getBearing() - bearing) > 3f;
        if (!moved && !turn) return;
        lat = l.getLatitude();
        lon = l.getLongitude();
        if (l.hasBearing() && l.getSpeed() > 1f) {
            bearing = l.getBearing();
            hasBearing = true;
        }
        invalidate();
    }

    @Override public void onTile() {
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (Double.isNaN(lat)) return;
        float w = getWidth(), h = getHeight(), ts = Ui.pxf(TILE);
        int n = 1 << ZOOM;
        // Web Mercator projection: positions in tile units.
        double rad = Math.toRadians(lat);
        double tx = (lon + 180.0) / 360.0 * n;
        double ty = (1.0 - Math.log(Math.tan(rad) + 1.0 / Math.cos(rad)) / Math.PI) / 2.0 * n;
        float cx = w * (Ui.layoutRtl ? 1 - CAR_X : CAR_X), cy = h * CAR_Y;

        c.drawColor(base);
        Tiles tiles = Tiles.get(getContext());
        int x0 = (int) Math.floor(tx - cx / ts), x1 = (int) Math.floor(tx + (w - cx) / ts);
        int y0 = (int) Math.floor(ty - cy / ts), y1 = (int) Math.floor(ty + (h - cy) / ts);
        for (int y = y0; y <= y1; y++) {
            if (y < 0 || y >= n) continue;
            for (int x = x0; x <= x1; x++) {
                Bitmap b = tiles.get(style, ZOOM, ((x % n) + n) % n, y);
                if (b == null) continue;
                float left = cx + (float) ((x - tx) * ts), top = cy + (float) ((y - ty) * ts);
                dst.set(left, top, left + ts, top + ts);
                c.drawBitmap(b, null, dst, tilePaint);
            }
        }

        // The car marker: a blue circle with a white edge and an arrow for the direction of travel.
        c.drawCircle(cx, cy, Ui.pxf(24), halo);
        c.drawCircle(cx, cy, Ui.pxf(14), ring);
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

        // The required OpenStreetMap attribution, small in the top corner that the instruction box leaves free.
        float tw = attr.measureText(Tiles.ATTRIBUTION), pad = Ui.pxf(5), th = Ui.pxf(14) * attrScale;
        float right = Ui.layoutRtl ? Ui.pxf(6) + tw + pad * 2 : w - Ui.pxf(6);
        dst.set(right - tw - pad * 2, Ui.pxf(6), right, Ui.pxf(6) + th);
        c.drawRoundRect(dst, Ui.pxf(4), Ui.pxf(4), attrBg);
        c.drawText(Tiles.ATTRIBUTION, right - pad, Ui.pxf(6) + th - Ui.pxf(4) * attrScale, attr);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Loc.get(getContext()).add(this);
        Tiles.get(getContext()).add(this);
    }

    @Override protected void onDetachedFromWindow() {
        Loc.get(getContext()).remove(this);
        Tiles.get(getContext()).remove(this);
        super.onDetachedFromWindow();
    }
}
