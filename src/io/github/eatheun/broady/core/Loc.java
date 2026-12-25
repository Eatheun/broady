package io.github.eatheun.broady.core;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * GPS for the speedometer, the map, the weather, the Auto theme and search in All Apps. Only active while Broady is on
 * screen, also behind a small window (see HomeActivity.onStart/onStop). The last fix is saved on the unit, in Broady's
 * private data, so the next start has a position before GPS has one, or with GPS off; {@link MapRules#saveDue} says
 * when, and going to the background saves it too. The saved fix is used only while location is allowed, and is never a
 * speed; its provider is {@link #SAVED}, and the weather does not use it.
 */
public final class Loc implements LocationListener {
    public interface Listener {
        public void onLocation(Location l);
    }

    /** The provider of the fix saved before this start. */
    public static final String SAVED = "saved";

    private static Loc instance;

    private final Context ctx;
    private final LocationManager lm;
    private final List<Listener> listeners = new ArrayList<>();
    private Location last;
    private boolean running;
    /** Who started it last: a Home that is replaced stops only after the new one has started, and must not end its GPS. */
    private Object owner;
    /** The fix saved last, or read at start; and when it was saved in this run (elapsed ms), 0 before the first save. */
    private Location saved;
    private long savedAt;

    public static Loc get(Context c) {
        if (instance == null) instance = new Loc(c.getApplicationContext());
        return instance;
    }

    private Loc(Context c) {
        ctx = c;
        lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        SharedPreferences p = prefs();
        if (allowed(c) && p.contains("lat")) {
            Location l = new Location(SAVED);
            l.setLatitude(Double.longBitsToDouble(p.getLong("lat", 0)));
            l.setLongitude(Double.longBitsToDouble(p.getLong("lon", 0)));
            l.setTime(p.getLong("time", 0));
            last = saved = l;
            Log.i("Broady", "position: the fix saved before this start, until GPS has a new one");
        }
    }

    private SharedPreferences prefs() {
        return Prefs.get(ctx, "fix");
    }

    private void save(Location l) {
        saved = l;
        savedAt = SystemClock.elapsedRealtime();
        prefs().edit().putLong("lat", Double.doubleToRawLongBits(l.getLatitude()))
                .putLong("lon", Double.doubleToRawLongBits(l.getLongitude())).putLong("time", l.getTime()).apply();
    }

    /** Whether {@code l} is a fix from this run, not none and not the one saved before it. */
    static boolean live(Location l) {
        return l != null && !SAVED.equals(l.getProvider());
    }

    /** Whether there is a position from this run. */
    public boolean live() {
        return live(last);
    }

    public static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public void add(Listener l) {
        listeners.add(l);
        if (last != null) l.onLocation(last);
    }

    public void remove(Listener l) {
        listeners.remove(l);
    }

    public Location last() {
        return last;
    }

    @SuppressWarnings("MissingPermission")
    public void start(Object by) {
        owner = by;
        if (running || lm == null || !allowed(ctx)) return;
        running = true;
        List<String> all = lm.getAllProviders();
        try {
            if (all.contains(LocationManager.GPS_PROVIDER))
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
        } catch (RuntimeException ignored) { }
        try {
            if (all.contains(LocationManager.NETWORK_PROVIDER))
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 60_000, 100, this, Looper.getMainLooper());
        } catch (RuntimeException ignored) { }
        for (String p : lm.getProviders(true)) {
            try {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (last == null || l.getTime() > last.getTime())) last = l;
            } catch (RuntimeException ignored) { }
        }
        if (last != null) dispatch();
    }

    public void stop(Object by) {
        if (owner != by) return;
        owner = null;
        if (!running) return;
        running = false;
        try {
            lm.removeUpdates(this);
        } catch (RuntimeException ignored) { }
        if (last != null && last != saved) save(last);
    }

    /** Speed from the last GPS fix; {@link GpsSpeed#UNKNOWN} with no fix yet or one more than 4 seconds old. */
    public int speedKmh() {
        Location l = last;
        if (l == null) return GpsSpeed.UNKNOWN;
        boolean gps = LocationManager.GPS_PROVIDER.equals(l.getProvider());
        return GpsSpeed.kmh(l.hasSpeed(), gps, ageMs(l), l.getSpeed());
    }

    /** Whether the last GPS fix says the car stands still ({@link GpsSpeed#parked}); false while the speed is unknown. */
    public boolean parked() {
        Location l = last;
        return l != null && GpsSpeed.parked(l.hasSpeed(), LocationManager.GPS_PROVIDER.equals(l.getProvider()), ageMs(l),
                l.getSpeed());
    }

    private static long ageMs(Location l) {
        return (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1_000_000L;
    }

    @Override public void onLocationChanged(Location l) {
        // A network fix does not override a still recent GPS fix (so the speedometer never loses the speed for a moment).
        boolean gps = LocationManager.GPS_PROVIDER.equals(l.getProvider());
        if (!gps && last != null && LocationManager.GPS_PROVIDER.equals(last.getProvider()) && ageMs(last) < 10_000) return;
        last = l;
        if (saved == null || MapRules.saveDue(saved.getLatitude(), saved.getLongitude(), savedAt, l.getLatitude(),
                l.getLongitude(), SystemClock.elapsedRealtime())) save(l);
        dispatch();
    }

    private void dispatch() {
        for (Listener x : new ArrayList<>(listeners)) x.onLocation(last);
    }

    // Required to implement: on Android 10 and below none of the three has a built-in implementation.
    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }

    @Override public void onProviderEnabled(String provider) { }

    @Override public void onProviderDisabled(String provider) { }
}
