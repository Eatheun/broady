package io.github.eatheun.broady.core;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewParent;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * One app's icon. It is kept as a PNG copy, a small fraction of its pixels' size, made when the app list is read. The
 * pixels are decoded from it once a view shows the icon, and {@link #letGo} frees them when Broady is hidden or the
 * screen that showed the icon is left. The decode runs on a background thread, so the first draw can show nothing for a
 * frame and then redraws when the pixels are ready. Views show it through {@link #drawable}, never as a bitmap of their
 * own, so letting go needs nothing from them. PNG is lossless, so the icon looks the same afterwards. Used on the
 * main thread, except {@link #of}, which the app list loader calls on its own thread before the icon is handed over.
 */
public final class AppIcon {
    /** As BitmapDrawable paints, so an icon looks as it did when views showed the bitmap itself. */
    private static final int PAINT = Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG;
    /** One decoder, so a screen full of icons decodes in turn instead of forking a thread per icon. */
    private static final ExecutorService DECODER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "app-icons");
        t.setDaemon(true);
        return t;
    });
    /** The main thread, where a finished decode asks the views to draw again. */
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** The PNG copy; null in the unlikely case that none could be made, and then the pixels stay. */
    private final byte[] png;
    private final int size, density;
    private Bitmap pixels;
    private boolean decoding, decodeTried;
    /** Bumped by {@link #letGo}, so a decode that finishes after the icon was let go again does not keep its pixels. */
    private int generation;
    /** The live drawables for this icon, so a finished decode can ask each of them to draw again. */
    private final Set<Shown> showns = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<Shown, Boolean>()));

    private AppIcon(byte[] png, Bitmap drawn) {
        this.png = png;
        size = drawn.getWidth();
        density = drawn.getDensity();
        pixels = drawn;
    }

    /** The icon drawn into this square bitmap, which it frees. Off the main thread: it PNG-encodes the icon. */
    static AppIcon of(Bitmap drawn) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        AppIcon i = new AppIcon(drawn.compress(Bitmap.CompressFormat.PNG, 100, out) ? out.toByteArray() : null, drawn);
        i.letGo();
        return i;
    }

    /** The two show the same picture. */
    boolean same(AppIcon o) {
        return o != null && png != null && Arrays.equals(png, o.png);
    }

    /** A drawable for one view: each view needs its own, as a drawable has one size and one owner. */
    public Drawable drawable(Resources res) {
        Shown s = new Shown(res.getDisplayMetrics().densityDpi);
        showns.add(s);
        // Ahead of the first draw, which then often finds the pixels ready.
        if (!Apps.hidden()) pixels();
        return s;
    }

    /** A view in a window, seen or not, has this icon and is not on {@code screen}. */
    boolean usedOutside(View screen) {
        for (Shown s : showns.toArray(new Shown[0])) {
            if (!(s.getCallback() instanceof View)) continue;
            View v = (View) s.getCallback();
            ViewParent p = v.getParent();
            while (p != null && p != screen) p = p.getParent();
            if (p == null && v.isAttachedToWindow()) return true;
        }
        return false;
    }

    /**
     * Free the pixels; true when there were any. A decode still on its way is dropped when it finishes. Nothing
     * outside this class holds the pixels, and a frame Android still has to draw keeps its own reference until it is
     * done.
     */
    synchronized boolean letGo() {
        if (png == null) return false;
        generation++;
        decodeTried = false;
        if (pixels == null) return false;
        pixels.recycle();
        pixels = null;
        return true;
    }

    /** The pixels, or null while a background decode is on its way; the draw then draws nothing and waits for the redraw. */
    private synchronized Bitmap pixels() {
        if (pixels != null || png == null || decodeTried || decoding) return pixels;
        decoding = true;
        final int gen = generation;
        final byte[] copy = png;
        DECODER.execute(() -> {
            Bitmap b = BitmapFactory.decodeByteArray(copy, 0, copy.length);
            synchronized (AppIcon.this) {
                decoding = false;
                if (gen == generation) {
                    decodeTried = true;
                    pixels = b;
                } else if (b != null) {
                    b.recycle();
                }
            }
            MAIN.post(() -> {
                for (Shown s : showns.toArray(new Shown[0])) s.invalidateSelf();
            });
        });
        return null;
    }

    /** The icon as a view shows it, the same size and paint as a BitmapDrawable of its pixels. */
    private final class Shown extends Drawable {
        private final Paint paint = new Paint(PAINT);
        private final int shown;

        Shown(int targetDensity) {
            shown = scaled(size, density, targetDensity);
        }

        @Override public void draw(Canvas c) {
            Bitmap b = pixels();
            if (b != null) c.drawBitmap(b, null, getBounds(), paint);
        }

        @Override public int getIntrinsicWidth() {
            return shown;
        }

        @Override public int getIntrinsicHeight() {
            return shown;
        }

        @Override public void setAlpha(int alpha) {
            if (alpha == paint.getAlpha()) return;
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override public int getAlpha() {
            return paint.getAlpha();
        }

        @Override public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** A size in pixels at one density, at another, rounded as Bitmap.getScaledWidth does. */
    private static int scaled(int px, int from, int to) {
        if (from == Bitmap.DENSITY_NONE || to == Bitmap.DENSITY_NONE || from == to) return px;
        return (px * to + (from >> 1)) / from;
    }
}
