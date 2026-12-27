package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.GpsSpeed;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Level;
import io.github.eatheun.kit.Plate;

/**
 * Speedometer: a ring that is full at 140 km/h around a disc with the speed in large digits ({@link Dial}), or a dash and
 * an empty ring while the speed is not known. The number reads in km/h or mph per the Settings choice; the ring always
 * fills by the same physical speed. A new speed draws the ring and the number, and nothing around them.
 */
public final class SpeedGauge extends FrameLayout {
    /** Miles per kilometre, for a speed shown in mph. */
    public static final float KMH_TO_MPH = 0.621371f;

    private final Level ring;
    private final Face face;
    private final boolean mph;
    private int speed = GpsSpeed.UNKNOWN;

    /** A speedometer {@code box} units wide and high. */
    public SpeedGauge(Context c, float box) {
        super(c);
        setClipChildren(false);
        mph = !Choices.speedKmh(c);
        ring = Level.ring(c, Theme.style, Dial.line(box));
        addView(ring, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        face = new Face(c, box, c.getString(mph ? R.string.unit_mph : R.string.unit_kmh));
        int disc = Env.px(face.dial.disc);
        addView(face, new LayoutParams(disc, disc, Gravity.CENTER));
    }

    /** @param kmh the speed, or {@link GpsSpeed#UNKNOWN} */
    public void setSpeed(int kmh) {
        if (kmh == speed) return;
        speed = kmh;
        boolean known = kmh != GpsSpeed.UNKNOWN;
        ring.show(known ? Dial.filled(kmh) : 0);
        face.show(known ? String.valueOf(mph ? Math.round(kmh * KMH_TO_MPH) : kmh) : Face.NONE);
    }

    /** The disc with the number and its unit. */
    private static final class Face extends View {
        static final String NONE = "\u2013";
        private final Paint num = paint(Theme.INK), unit = paint(Theme.INK_2);
        private final float box, unitW;
        private final String unitText;
        private Dial dial;
        private String shown;

        Face(Context c, float box, String unitText) {
            super(c);
            this.box = box;
            this.unitText = unitText;
            setBackground(Plate.disc(Theme.style));
            num.setTypeface(Words.medium);
            unit.setTypeface(Words.regular);
            unitW = widthOf(unitText, unit);
            show(NONE);
        }

        private static Paint paint(int colour) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(colour);
            p.setTextAlign(Paint.Align.CENTER);
            return p;
        }

        /** The width of a text at size 1. */
        private static float widthOf(String text, Paint p) {
            p.setTextSize(100);
            return p.measureText(text) / 100;
        }

        void show(String text) {
            shown = text;
            dial = new Dial(box, widthOf(text, num), unitW, Words.scale);
            num.setTextSize(Env.pxf(dial.size));
            unit.setTextSize(Env.pxf(dial.unit));
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            c.drawText(shown, x, y + Env.pxf(dial.numY), num);
            c.drawText(unitText, x, y + Env.pxf(dial.unitY), unit);
        }
    }
}
