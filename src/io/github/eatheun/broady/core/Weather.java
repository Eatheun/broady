package io.github.eatheun.broady.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;

/**
 * Current weather from Open-Meteo (free, no API key) and the city name from the Geocoder. Refreshed at most every
 * 30 minutes or when moving more than 10 km; the last result is kept so it shows immediately after the head unit starts,
 * until it is {@link #MAX_AGE} old.
 */
public final class Weather {
    public static final int NONE = -1, SUN = 0, PARTLY = 1, CLOUD = 2, FOG = 3, RAIN = 4, STORM = 5, SNOW = 6;
    /** Weather older than this is no longer the weather now, so nothing shows it. */
    static final long MAX_AGE = 3 * 60 * 60_000L;
    /** The time a whole request gets, the city name with it, however slowly the answers come in. */
    private static final int LIMIT = 20_000;

    /** One answer: the weather at one place at one time, with the name of that place, or null when it has none. */
    public static final class Result {
        public final String city;
        public final int temp, code;
        public final boolean day;
        final long at;
        final double lat, lon;

        Result(String city, int temp, int code, boolean day, long at, double lat, double lon) {
            this.city = city;
            this.temp = temp;
            this.code = code;
            this.day = day;
            this.at = at;
            this.lat = lat;
            this.lon = lon;
        }
    }

    /** The last answer, of any age; volatile because a custom card reads it off the main thread. */
    private static volatile Result last;
    private static final List<Runnable> listeners = new ArrayList<>();
    private static long lastTry;
    private static boolean busy, loaded;
    /** The last lookup of a city name, which may still run. */
    private static FutureTask<String> naming;

    private Weather() { }

    private static SharedPreferences prefs(Context c) {
        return Prefs.get(c, "weather");
    }

    public static void load(Context c) {
        if (loaded) return;
        loaded = true;
        SharedPreferences p = prefs(c);
        long at = p.getLong("at", 0);
        if (at == 0) return;
        last = new Result(p.getString("city", null), p.getInt("temp", 0), p.getInt("code", -1), p.getBoolean("day", true), at,
                Double.longBitsToDouble(p.getLong("lat", 0)), Double.longBitsToDouble(p.getLong("lon", 0)));
    }

    /** The weather to show, or null when there is none or it is too old. */
    public static Result now() {
        return at(System.currentTimeMillis());
    }

    /** {@link #now} at a given time. A result from well ahead of the clock has no known age, so it counts as too old. */
    static Result at(long now) {
        Result r = last;
        return r != null && Math.abs(now - r.at) < MAX_AGE ? r : null;
    }

    /** {@code l} runs on the UI thread each time a request ends, whichever place on screen asked for it. */
    public static void add(Runnable l) {
        listeners.add(l);
    }

    public static void remove(Runnable l) {
        listeners.remove(l);
    }

    /**
     * Ask for the weather at {@code l} if it is due; {@code lang} is the language for the city name. Only a live fix is
     * sent: the one {@link Loc} saved before this start is not.
     */
    public static void update(Context c, Location l, final Locale lang) {
        load(c);
        if (busy || !Loc.live(l)) return;
        long now = System.currentTimeMillis();
        boolean moved = last == null || distance(l) > 10_000;
        if (!due(now, moved, lastTry)) return;
        lastTry = now;
        busy = true;
        final Context app = c.getApplicationContext();
        final double la = l.getLatitude(), lo = l.getLongitude();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            Result r = null;
            long start = System.nanoTime();
            try {
                String url = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,weather_code,is_day&timezone=auto", la, lo);
                JSONObject cur = new JSONObject(get(url, LIMIT)).getJSONObject("current");
                int temp = (int) Math.round(cur.getDouble("temperature_2m")), code = cur.getInt("weather_code");
                long left = LIMIT - (System.nanoTime() - start) / 1_000_000;
                r = new Result(name(() -> geocode(app, lang, la, lo), left), temp, code, cur.optInt("is_day", 1) == 1,
                        System.currentTimeMillis(), la, lo);
            } catch (Exception ignored) { }
            final Result got = r;
            main.post(() -> {
                busy = false;
                if (ended(got)) save(app);
            });
        }, "weather").start();
    }

    /**
     * Whether a request may start at {@code now}, when the last one started at {@code tried}, or 0 for none. Weather under
     * 30 minutes old is asked for again only once the car has {@code moved} to another city. Attempts, for example with no
     * internet, are 5 minutes apart, or 1 minute after such a move or while there is no weather to show.
     */
    static boolean due(long now, boolean moved, long tried) {
        boolean fresh = last != null && last.at <= now && now - last.at < 30 * 60_000L;
        if (!moved && fresh) return false;
        long gap = moved || at(now) == null ? 60_000L : 5 * 60_000L;
        return tried == 0 || Math.abs(now - tried) >= gap;
    }

    /**
     * A request ended with {@code got}, or null when it failed. The name and the weather of a place change only together,
     * so a failure changes nothing, and a result without a name shows none. Returns whether there is something new to save.
     */
    static boolean ended(Result got) {
        if (got != null) last = got;
        for (Runnable l : new ArrayList<>(listeners)) l.run();
        return got != null;
    }

    private static void save(Context c) {
        Result r = last;
        prefs(c).edit().putString("city", r.city).putInt("temp", r.temp).putInt("code", r.code).putBoolean("day", r.day)
                .putLong("at", r.at).putLong("lat", Double.doubleToLongBits(r.lat))
                .putLong("lon", Double.doubleToLongBits(r.lon)).apply();
    }

    private static float distance(Location l) {
        float[] r = new float[1];
        Location.distanceBetween(last.lat, last.lon, l.getLatitude(), l.getLongitude(), r);
        return r[0];
    }

    /**
     * The name {@code lookup} finds, or null when it fails or takes longer than {@code ms}. Android cannot stop a lookup
     * that hangs, so while one still runs no other starts, and there is no name.
     */
    static String name(Callable<String> lookup, long ms) {
        if (naming != null && !naming.isDone()) return null;
        naming = new FutureTask<>(lookup);
        new Thread(naming, "weather city").start();
        try {
            return naming.get(ms, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    private static String geocode(Context c, Locale lang, double la, double lo) {
        if (!Geocoder.isPresent()) return null;
        try {
            List<Address> list = new Geocoder(c, lang).getFromLocation(la, lo, 1);
            if (list == null || list.isEmpty()) return null;
            Address a = list.get(0);
            String n = a.getLocality();
            if (TextUtils.isEmpty(n)) n = a.getSubAdminArea();
            if (TextUtils.isEmpty(n)) n = a.getAdminArea();
            if (TextUtils.isEmpty(n)) return null;
            return n.replaceFirst("^(Kota|Kabupaten|Kab\\.|Kecamatan)\\s+", "");
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * The reply from {@code url}, which must be complete {@code limit} ms from now. The timeouts of the connection only
     * limit each wait for a few more bytes, so a reply that drips in would hold the request for as long as it likes.
     */
    static String get(String url, int limit) throws Exception {
        final long end = System.nanoTime() + limit * 1_000_000L;
        final HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(limit / 2);
        con.setReadTimeout(limit / 2);
        Thread stop = new Thread(() -> {
            try {
                Thread.sleep(limit);
                con.disconnect();
            } catch (InterruptedException done) { }
        }, "weather limit");
        stop.start();
        try (InputStream in = con.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            while (true) {
                int n = in.read(buf);
                // Checked after the last read too: a connection closed at the limit can look like the end of the reply.
                if (System.nanoTime() - end >= 0) throw new IOException("the reply took too long");
                if (n <= 0) return out.toString("UTF-8");
                out.write(buf, 0, n);
            }
        } finally {
            stop.interrupt();
            con.disconnect();
        }
    }

    /** WMO weather code to icon shape. */
    public static int kind(int c) {
        if (c < 0) return NONE;
        if (c <= 1) return SUN;
        if (c == 2) return PARTLY;
        if (c == 3) return CLOUD;
        if (c == 45 || c == 48) return FOG;
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return SNOW;
        if (c >= 95) return STORM;
        if (c >= 51) return RAIN;
        return CLOUD;
    }

    /** WMO weather code to a stable key; the interface turns the key into a translated string. */
    public static String descKey(int c) {
        if (c < 0) return null;
        if (c == 0) return "clear";
        if (c == 1) return "clear";
        if (c == 2) return "partly";
        if (c == 3) return "cloudy";
        if (c == 45 || c == 48) return "fog";
        if (c >= 51 && c <= 57) return "drizzle";
        if (c == 61 || c == 80) return "rain_light";
        if (c == 63 || c == 81) return "rain_moderate";
        if (c == 65 || c == 82) return "rain_heavy";
        if (c == 66 || c == 67) return "rain";
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return "snow";
        if (c >= 95) return "thunder";
        return "cloudy";
    }
}
