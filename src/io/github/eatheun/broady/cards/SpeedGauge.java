package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.GpsSpeed;
import io.github.eatheun.broady.ui.Ui;

/** Speedometer: a 270 degree ring (a gap at the bottom) filled blue up to 140 km/h, with a large number in the
 *  middle, or a dash in an empty ring while the speed is not known. The number reads in km/h or mph per the Settings choice; the ring always fills by the same physical speed. */
public final class SpeedGauge extends View {
    private static final float MAX = 140f;
    /** Miles per kilometre, for a speed shown in mph. */
    public static final float KMH_TO_MPH = 0.621371f;

    private final Paint track = stroke(Ui.TRACK), fill = stroke(Ui.ACCENT);
    private final Paint num = new Paint(Paint.ANTI_ALIAS_FLAG), unit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final boolean mph;
    private final String unitLabel;
    /** The speed in km/h; the ring fills by it and the number is shown in the chosen unit. */
    private int speed = GpsSpeed.UNKNOWN;

    public SpeedGauge(Context c) {
        super(c);
        // The gauge draws on a canvas and keeps its left-to-right shape in a right-to-left layout.
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        mph = !Ui.speedKmh(c);
        unitLabel = c.getString(mph ? R.string.unit_mph : R.string.unit_kmh);
        num.setTypeface(Ui.bold);
        num.setColor(Ui.TEXT);
        num.setTextAlign(Paint.Align.CENTER);
        unit.setTypeface(Ui.medium);
        unit.setTextSize(Ui.pxf(24) * Ui.fontScale);
        unit.setColor(Ui.TEXT2);
        unit.setTextAlign(Paint.Align.CENTER);
    }

    private static Paint stroke(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Ui.pxf(12));
        p.setColor(color);
        return p;
    }

    public void setSpeed(int s) {
        if (s == speed) return;
        speed = s;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), sw = Ui.pxf(12);
        float r = Math.min(w, h) / 2f - sw, cx = w / 2f, cy = h / 2f;
        oval.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(oval, 135, 270, false, track);
        boolean known = speed != GpsSpeed.UNKNOWN;
        float sweep = known ? 270f * Math.min(1f, speed / MAX) : 0;
        if (sweep > 0) c.drawArc(oval, 135, sweep, false, fill);
        String shown = known ? String.valueOf(mph ? Math.round(speed * KMH_TO_MPH) : speed) : "\u2013";
        // Three digits at the large text size are wider than the inside of the ring, so the number stops growing there,
        // and never grows wider than the gauge.
        float size = Ui.pxf(62) * Ui.fontScale;
        num.setTextSize(size);
        num.setTextSize(size * Math.min(1f, Math.min(Ui.pxf(110), w) / num.measureText(shown)));
        c.drawText(shown, cx, cy + Ui.pxf(18), num);
        c.drawText(unitLabel, cx, Math.min(cy + Ui.pxf(48), h - unit.descent()), unit);
    }
}
