package io.github.eatheun.broady.core;

import android.app.PendingIntent;
import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;

/** The last turn instruction from a Google Maps/Waze navigation notification (filled in by NotifListener). */
public final class Nav {
    public interface Listener {
        public void onNavChanged();
    }

    public static boolean active;
    public static String primary, secondary, footer;
    public static Bitmap icon;
    /** The icon is a full picture, such as an arrow on a solid background, and not a shape on a clear one. */
    public static boolean picture;
    public static PendingIntent open;

    private static final List<Listener> listeners = new ArrayList<>();

    private Nav() { }

    public static void add(Listener l) {
        listeners.add(l);
    }

    public static void remove(Listener l) {
        listeners.remove(l);
    }

    /** True when the instruction now held is already this one, so a repost needs no redraw. */
    public static boolean unchanged(String p, String s, String f, Bitmap i) {
        return active && NotifText.same(primary, p) && NotifText.same(secondary, s) && NotifText.same(footer, f)
                && (icon == i || icon != null && i != null && icon.sameAs(i));
    }

    public static void set(String p, String s, String f, Bitmap i, PendingIntent o) {
        active = true;
        primary = p;
        secondary = s;
        footer = f;
        icon = i;
        picture = i != null && filled(i);
        open = o;
        changed();
    }

    public static void clear() {
        if (!active) return;
        active = false;
        primary = secondary = footer = null;
        icon = null;
        picture = false;
        open = null;
        changed();
    }

    private static boolean filled(Bitmap b) {
        try {
            return filled(b.getWidth(), b.getHeight(), b::getPixel);
        } catch (IllegalStateException e) {
            // The pixels of a bitmap kept in graphics memory cannot be read: an arrow, as nearly all are.
            return false;
        }
    }

    /**
     * True when more than 6 in 10 of the pixels of a picture {@code w} by {@code h} are not see-through, looked up at 16
     * by 16 places. An arrow covers far less, and a square or a disc behind one more; in one colour it would be a blot.
     */
    static boolean filled(int w, int h, IntBinaryOperator pixel) {
        int solid = 0;
        for (int i = 0; i < 256; i++) {
            if (pixel.applyAsInt((i % 16 * 2 + 1) * w / 32, (i / 16 * 2 + 1) * h / 32) >>> 24 >= 128) solid++;
        }
        return solid > 256 * 6 / 10;
    }

    /** Tell the cards to show the route anew: another instruction, or notification access given or taken away. */
    static void changed() {
        for (Listener l : new ArrayList<>(listeners)) l.onNavChanged();
    }
}
