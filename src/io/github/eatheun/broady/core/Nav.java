package io.github.eatheun.broady.core;

import android.app.PendingIntent;
import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.List;

/** The last turn instruction from a Google Maps/Waze navigation notification (filled in by NotifListener). */
public final class Nav {
    public interface Listener {
        public void onNavChanged();
    }

    public static boolean active;
    public static String primary, secondary, footer;
    public static Bitmap icon;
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
    public static boolean unchanged(String p, String s, String f) {
        return active && NotifText.same(primary, p) && NotifText.same(secondary, s) && NotifText.same(footer, f);
    }

    /** Store a new instruction. A repost of the text already held updates the icon and opener silently and wakes nobody. */
    public static void set(String p, String s, String f, Bitmap i, PendingIntent o) {
        boolean textChanged = !unchanged(p, s, f);
        active = true;
        primary = p;
        secondary = s;
        footer = f;
        icon = i;
        open = o;
        if (textChanged) changed();
    }

    public static void clear() {
        if (!active) return;
        active = false;
        primary = secondary = footer = null;
        icon = null;
        open = null;
        changed();
    }

    private static void changed() {
        for (Listener l : new ArrayList<>(listeners)) l.onNavChanged();
    }
}
