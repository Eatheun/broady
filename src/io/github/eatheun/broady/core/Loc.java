package io.github.eatheun.broady.core;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/** GPS for the speedometer and the weather. Only active while home is in front (see HomeActivity.onResume/onPause). */
public final class Loc implements LocationListener {
    public interface Listener {
        public void onLocation(Location l);
    }

    private static Loc instance;

    private final Context ctx;
    private final LocationManager lm;
    private final List<Listener> listeners = new ArrayList<>();
    private Location last;
    private boolean running;

    public static Loc get(Context c) {
        if (instance == null) instance = new Loc(c.getApplicationContext());
        return instance;
    }

    private Loc(Context c) {
        ctx = c;
        lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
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
    public void start() {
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

    public void stop() {
        if (!running) return;
        running = false;
        try {
            lm.removeUpdates(this);
        } catch (RuntimeException ignored) { }
    }

    /** Speed from the last GPS fix; 0 when there is no fix yet or the fix is more than 4 seconds old. */
    public int speedKmh() {
        Location l = last;
        if (l == null) return 0;
        boolean gps = LocationManager.GPS_PROVIDER.equals(l.getProvider());
        return GpsSpeed.kmh(l.hasSpeed(), gps, ageMs(l), l.getSpeed());
    }

    private static long ageMs(Location l) {
        return (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1_000_000L;
    }

    @Override public void onLocationChanged(Location l) {
        // A network fix does not override a still recent GPS fix (so the speedometer never drops to 0 for a moment).
        boolean gps = LocationManager.GPS_PROVIDER.equals(l.getProvider());
        if (!gps && last != null && LocationManager.GPS_PROVIDER.equals(last.getProvider()) && ageMs(last) < 10_000) return;
        last = l;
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
