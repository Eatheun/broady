package io.github.eatheun.kit;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.NinePatch;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The soft shadow around one kind of part. It is drawn once, as a small picture whose edges stretch around a part of any
 * size, so it looks the same on every Android from 7. The picture holds strength only, a byte for each pixel, and its
 * middle, which the part covers, is not drawn.
 */
final class Shadow {
    private final NinePatch picture;
    private final int reach;
    private final Paint paint = new Paint();
    private final Rect around = new Rect();

    /**
     * @param radius of the part's corners, in pixels
     * @param layers one after the other: how far down a layer falls, its blur, both in units, and its strength
     */
    Shadow(Style style, int radius, int colour, float... layers) {
        reach = style.px(reach(layers));
        int edge = reach + radius + 1, size = 2 * edge + 1;
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ALPHA_8);
        b.setDensity(Bitmap.DENSITY_NONE);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < layers.length; i += 3) {
            // A blur of n has a deviation of n / 2, and Android asks for the radius that gives that deviation.
            float blur = Math.max(.5f, (style.exact(layers[i + 1]) / 2 - .5f) / .57735f);
            p.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
            p.setAlpha(Math.round(layers[i + 2] * 255));
            float down = style.exact(layers[i]);
            c.drawRoundRect(reach, reach + down, size - reach, size - reach + down, radius, radius, p);
        }
        picture = new NinePatch(b, stretch(edge, size));
        paint.setColor(colour);
    }

    void draw(Canvas c, RectF part) {
        around.set(Math.round(part.left) - reach, Math.round(part.top) - reach, Math.round(part.right) + reach,
                Math.round(part.bottom) + reach);
        picture.draw(c, around, paint);
    }

    /** How far past its part a shadow of these layers can be seen, in units. */
    static float reach(float[] layers) {
        float most = 0;
        for (int i = 0; i < layers.length; i += 3) most = Math.max(most, layers[i] + layers[i + 1]);
        return most;
    }

    /** What Android's own tools write for a stretching picture: one row and one column stretch, the middle is left out. */
    private static byte[] stretch(int edge, int size) {
        ByteBuffer b = ByteBuffer.allocate(84).order(ByteOrder.nativeOrder());
        b.put((byte) 1).put((byte) 2).put((byte) 2).put((byte) 9);
        for (int i = 0; i < 7; i++) b.putInt(0);
        for (int i = 0; i < 2; i++) b.putInt(edge).putInt(size - edge);
        for (int i = 0; i < 9; i++) b.putInt(i == 4 ? 0 : 1);
        return b.array();
    }
}
