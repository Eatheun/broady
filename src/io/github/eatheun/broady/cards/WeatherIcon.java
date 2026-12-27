package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Region;
import android.view.View;

import io.github.eatheun.broady.core.Weather;
import io.github.eatheun.broady.ui.Theme;

/** The weather icons, drawn as the app's other icons are: lines of one weight in one colour, on a 24x24 grid. */
public final class WeatherIcon extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public WeatherIcon(Context c) {
        super(c);
        // The weather text already says what this shows; the icon is decoration.
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(Theme.INK_2);
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        c.translate((getWidth() - 24 * s) / 2, (getHeight() - 24 * s) / 2);
        c.scale(s, s);
        Weather.Result w = Weather.now();
        int k = w != null ? Weather.kind(w.code) : Weather.NONE;
        if (k == Weather.SUN) {
            sky(c, w.day, 12, 12, 1);
            return;
        }
        // The cloud sits high when something falls from it, and low when the sun or the moon is behind it.
        boolean falls = k == Weather.RAIN || k == Weather.STORM || k == Weather.SNOW || k == Weather.FOG;
        Path cloud = cloud(falls ? -4 : k == Weather.PARTLY ? 2 : 0);
        c.drawPath(cloud, p);
        if (k == Weather.PARTLY) {
            c.clipPath(cloud, Region.Op.DIFFERENCE);
            sky(c, w.day, 8.5f, 8, 0.8f);
        } else if (k == Weather.STORM) {
            c.drawLines(new float[] {13, 15, 10.5f, 18.5f, 10.5f, 18.5f, 13.5f, 18.5f, 13.5f, 18.5f, 11, 22}, p);
        } else if (k == Weather.FOG) {
            c.drawLines(new float[] {5, 18, 19, 18, 8, 21.5f, 16, 21.5f}, p);
        } else if (falls) {
            // Rain falls in lines, snow in dots.
            float dx = k == Weather.SNOW ? 0 : 1, dy = k == Weather.SNOW ? 0.1f : 3;
            for (int x = 8; x <= 16; x += 4) c.drawLine(x, 18, x - dx, 18 + dy, p);
        }
    }

    /** The sun by day and the moon by night, about a centre, at a part of its full size. */
    private void sky(Canvas c, boolean day, float x, float y, float size) {
        if (day) {
            c.drawCircle(x, y, 4 * size, p);
            for (int i = 0; i < 8; i++) {
                float cos = (float) Math.cos(Math.PI / 4 * i) * size, sin = (float) Math.sin(Math.PI / 4 * i) * size;
                c.drawLine(x + cos * 7.5f, y + sin * 7.5f, x + cos * 9.5f, y + sin * 9.5f, p);
            }
        } else {
            Path moon = circle(x, y, 8 * size);
            moon.op(circle(x + 5 * size, y - 4 * size, 7 * size), Path.Op.DIFFERENCE);
            c.drawPath(moon, p);
        }
    }

    /** The outline of a cloud, {@code dy} below the middle of the grid. */
    private static Path cloud(float dy) {
        Path cloud = circle(7, 13.5f + dy, 4.5f);
        cloud.op(circle(12, 11 + dy, 5.5f), Path.Op.UNION);
        cloud.op(circle(17, 14 + dy, 4), Path.Op.UNION);
        Path base = new Path();
        base.addRect(7, 13 + dy, 17, 18 + dy, Path.Direction.CW);
        cloud.op(base, Path.Op.UNION);
        return cloud;
    }

    private static Path circle(float x, float y, float r) {
        Path path = new Path();
        path.addCircle(x, y, r, Path.Direction.CW);
        return path;
    }
}
