package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.GpsSpeed;
import io.github.eatheun.broady.ui.Ui;

/** Speedometer: a ring with a gap at the bottom, filled blue up to 140 km/h, with a large number in the
 *  middle ({@link Dial}), or a dash in an empty ring while the speed is not known. The number reads in km/h or mph per the Settings choice; the ring always fills by the same physical speed. */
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
        p.setStrokeWidth(Ui.pxf(Dial.LINE));
        p.setColor(color);
        return p;
    }

    public void setSpeed(int s) {
        if (s == speed) return;
        speed = s;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        boolean known = speed != GpsSpeed.UNKNOWN;
        String shown = known ? String.valueOf(mph ? Math.round(speed * KMH_TO_MPH) : speed) : "\u2013";
        num.setTextSize(100);
        Dial d = new Dial(Math.min(getWidth(), getHeight()) / Env.s, 62 * Ui.fontScale, num.measureText(shown) / 100,
                unit.measureText(unitLabel) / Env.s, 24 * Ui.fontScale);
        float r = Ui.pxf(d.r);
        oval.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(oval, d.start, d.sweep, false, track);
        float sweep = known ? d.sweep * Math.min(1f, speed / MAX) : 0;
        if (sweep > 0) c.drawArc(oval, d.start, sweep, false, fill);
        num.setTextSize(Ui.pxf(d.size));
        c.drawText(shown, cx, cy + Ui.pxf(d.numY), num);
        c.drawText(unitLabel, cx, cy + Ui.pxf(d.unitY), unit);
    }
}
