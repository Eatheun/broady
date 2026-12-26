package io.github.eatheun.broady.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.LruCache;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Map tiles from the owner's {@link TileSource}; Broady ships none, and nothing here runs until one is set. It
 * fetches the way tile providers ask: a clear User-Agent, caching, no bulk download up front, asking only whether an old
 * tile changed, and leaving a server that refuses alone. Kept in memory are as many as the maps on screen can draw and
 * one row more ({@link #fit}), RGB_565 and at most 256 px a side, and tiles downloaded over https are in a disk cache too
 * (at most about 40 MB), so a road driven often is not downloaded again; tiles kept in Broady's folder are read from
 * there. A tile older than 7 days is shown at once and asked for again behind it. One thread reads the disk and two ask
 * the server, so neither a slow server nor one slow reply stops the map; the newest request goes first because the car
 * keeps moving. A tile that failed may be asked for again once 30 s have passed ({@link TilesCache} has the longer
 * waits), the next time the map draws, or, with a source on the internet, at once when a network comes up or gains
 * internet.
 *
 * <p>While no map can be seen nothing is fetched, and while Broady is hidden nothing is kept in memory ({@link #letGo}):
 * the map asks for its tiles again when it is next drawn, and they come back from the disk cache or Broady's folder.
 */
public final class Tiles {
    public interface Listener {
        public void onTile();

        /** How many tiles to keep in memory for this map. */
        public int tilesHeld();

        /** How many of them it draws now. */
        public int tilesDrawn();
    }

    /** A tile in memory. */
    public static final class Held {
        public final Bitmap picture;
        /** It is out of date: a newer one is still to be asked for. */
        public boolean old;

        Held(Bitmap picture, boolean old) {
            this.picture = picture;
            this.old = old;
        }
    }

    private static final String TAG = "Broady";
    /** The largest tile file, in bytes: downloaded, and in Broady's folder, where the owner chose it. */
    private static final int MAX_WEB = 1 << 20, MAX_LOCAL = 8 << 20;
    /** While more tiles are on their way, the maps draw the ones that came this often, in milliseconds. */
    private static final int TELL_MS = 150;
    private static final String AGENT = "Broady/0.3.0 (+https://github.com/Eatheun/broady)";

    private static Tiles instance;
    /** Broady is hidden, from {@link #letGo} until {@link #shown}. Main thread only. */
    private static boolean hidden;

    private final Context ctx;
    /** The disk cache, set by the thread that reads it, so the main thread never looks at the disk. */
    private volatile File dir;
    /** Broady's folder, kept because Android is asked for it across processes; null until storage is there. */
    private File own;
    private final Handler main = new Handler(Looper.getMainLooper());
    /** Counted in tiles, not bytes: with room for fewer than a map draws, each one loaded would push out another. */
    private final LruCache<Long, Held> mem = new LruCache<>(1);
    private final TilesCache cache = new TilesCache();
    private final List<Listener> listeners = new ArrayList<>();
    private boolean telling;
    private final Runnable tell = this::tell;
    /** The kinds of failure logged in this run. */
    private final Set<String> logged = new HashSet<>();
    private boolean watching;
    /** The source the map uses now; a tile asked for under another one is not kept. */
    private volatile TileSource source;

    /** The tiles of this source; the first call starts the threads, so call it only once there is a source. */
    public static Tiles get(Context c, TileSource s) {
        if (instance == null) instance = new Tiles(c.getApplicationContext());
        instance.use(s);
        return instance;
    }

    private void use(TileSource s) {
        TileSource before = source;
        if (!s.same(before)) {
            synchronized (cache) {
                cache.reset();
                source = s;
            }
            if (before != null && !before.id.equals(s.id)) mem.evictAll();
        }
        if (!s.local) watch();
    }

    /** Delete the tile cache of the builds before tile sources, cacheDir/tiles, on its own thread; it needs no source. */
    public static void dropOld(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            File old = new File(app.getCacheDir(), "tiles");
            File[] files = old.listFiles();
            if (files == null) return;
            for (File f : files) f.delete();
            old.delete();
        }, "tiles-old").start();
    }

    private Tiles(Context c) {
        ctx = c;
        start(this::readDisk);
    }

    private static void start(Runnable work) {
        Thread t = new Thread(work, "tiles");
        t.setDaemon(true);
        t.start();
    }

    /**
     * For a source on the internet: start the threads that ask it. Once a network comes up, and again the first time it
     * gains internet, the tiles that failed are asked for again: the listeners draw once and ask for them.
     */
    private void watch() {
        if (watching) return;
        watching = true;
        for (int i = 0; i < 2; i++) start(this::askServer);
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return;
        cm.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
            private Network validated;

            @Override public void onAvailable(Network n) {
                retry();
            }

            @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) {
                if (n.equals(validated) || !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return;
                validated = n;
                retry();
            }
        });
    }

    private void retry() {
        boolean any;
        synchronized (cache) {
            any = cache.retry(SystemClock.elapsedRealtime());
        }
        if (any) main.post(tell);
    }

    /** The maps draw what came since they were last told, and ask for what they still miss. */
    private void tell() {
        main.removeCallbacks(tell);
        telling = false;
        for (Listener l : new ArrayList<>(listeners)) l.onTile();
    }

    /**
     * Broady is hidden: free the tiles in memory, drop the requests, and drop any tile that finishes loading before it
     * is shown again. Nothing is started for this when there was no map. Returns how many tiles let go.
     */
    public static int letGo() {
        hidden = true;
        if (instance == null) return 0;
        synchronized (instance.cache) {
            instance.cache.clear();
        }
        return instance.free(0);
    }

    /** Memory is short while Broady is in front: keep only the tiles the maps draw now. Returns how many let go. */
    public static int trim() {
        if (instance == null) return 0;
        int n = 0;
        for (Listener l : instance.listeners) n += l.tilesDrawn();
        return instance.free(n);
    }

    /** Free the tiles in memory but the {@code keep} drawn last. */
    private int free(int keep) {
        int over = Math.max(0, mem.size() - keep), left = over;
        for (Map.Entry<Long, Held> e : mem.snapshot().entrySet()) {
            if (left-- <= 0) break;
            mem.remove(e.getKey());
            // The map takes its tiles from here at each draw and keeps none, and a frame Android still has to draw keeps
            // its own reference, so the pixels can be freed now rather than when the garbage collector next runs.
            e.getValue().picture.recycle();
        }
        return over;
    }

    /** Broady can be seen again: tiles are kept in memory once more. */
    public static void shown() {
        hidden = false;
    }

    /** This map can be seen now: it is told of tiles, and memory has room for them. */
    public void add(Listener l) {
        if (listeners.contains(l)) return;
        listeners.add(l);
        fit();
    }

    /** This map is gone or cannot be seen. When it was the last one, nothing more is fetched until one is seen. */
    public void remove(Listener l) {
        if (!listeners.remove(l)) return;
        fit();
        if (!listeners.isEmpty()) return;
        synchronized (cache) {
            cache.clear();
        }
    }

    /** Make room in memory and in the queue for the tiles of every map on screen; each calls this once its size is known. */
    public void fit() {
        int n = 0;
        for (Listener l : listeners) n += l.tilesHeld();
        // No map has a size yet, as while Home is built again: the tiles in memory are about to be drawn.
        if (n == 0) return;
        mem.resize(n + 1);
        synchronized (cache) {
            cache.fit(n + 1);
        }
    }

    /** A tile from memory by its {@link TilesCache#key}, or null when it is not there. */
    public Held get(long key) {
        return mem.get(key);
    }

    /**
     * Fetch these of the tiles that are not in memory or old there, the last one first. They are asked for together, so
     * none is begun before all are in the queue; the maps are told as they come.
     */
    public void ask(long[] keys) {
        long now = SystemClock.elapsedRealtime();
        synchronized (cache) {
            boolean any = false;
            for (long key : keys) {
                Held h = mem.get(key);
                if (h == null || h.old) any |= cache.request(key, h != null, now);
            }
            if (any) cache.notifyAll();
        }
    }

    /** The next tile to look for on the disk, or to ask the server for; waits until there is one. */
    private TilesCache.Tile next(boolean web) throws InterruptedException {
        synchronized (cache) {
            while (true) {
                TilesCache.Tile t = web ? cache.web() : cache.disk();
                if (t != null) return t;
                cache.wait();
            }
        }
    }

    private void readDisk() {
        dir = new File(ctx.getCacheDir(), "maptiles");
        try {
            while (true) {
                TilesCache.Tile t = next(false);
                TileSource s = source;
                if (s.local) {
                    try {
                        loaded(t, s, decode(read(new File(own(), s.tile(t.key)), MAX_LOCAL)), false);
                    } catch (Exception e) {
                        failed(t, e);
                    }
                    continue;
                }
                File f = file(s, t.key);
                Bitmap b = saved(f);
                boolean fresh = b != null && TilesCache.fresh(f.lastModified(), System.currentTimeMillis());
                // Shown before the server is asked, so the copy it has can never be put over a newer one.
                if (b != null) loaded(t, s, b, !fresh);
                if (fresh) continue;
                synchronized (cache) {
                    cache.missing(t, b != null, SystemClock.elapsedRealtime());
                    cache.notifyAll();
                }
            }
        } catch (InterruptedException end) { }
    }

    private void askServer() {
        try {
            while (true) {
                TilesCache.Tile t = next(true);
                TileSource s = source;
                File f = file(s, t.key);
                long date = f.lastModified(), now = System.currentTimeMillis();
                // The date the unit had when the copy was read may have been wrong, and be right by now.
                boolean current = t.old && TilesCache.fresh(date, now);
                try {
                    if (!current) {
                        if (!online()) {
                            failed(t, null);
                            continue;
                        }
                        long end = System.nanoTime() + Fetch.TOTAL_MS * 1_000_000L;
                        byte[] data = t.download.load(s.tile(t.key), AGENT, 8000, MAX_WEB, end, t.old && date < now ? date : 0);
                        if (data != null) {
                            if (!TileImage.whole(data)) throw new Fetch.Failed("a tile was cut off", 0, 0);
                            Bitmap b = decode(data);
                            save(f, data);
                            loaded(t, s, b, false);
                            continue;
                        }
                        f.setLastModified(now);
                    }
                    loaded(t, s, null, false);
                } catch (Exception e) {
                    failed(t, e);
                }
            }
        } catch (InterruptedException end) { }
    }

    /**
     * Show this tile. {@code old} says a newer one is still to come, so it stays in the queue; without a picture the one
     * shown is up to date after all.
     */
    private void loaded(TilesCache.Tile t, TileSource s, Bitmap b, boolean old) {
        boolean last;
        synchronized (cache) {
            if (!old) cache.done(t);
            last = cache.idle();
        }
        main.post(() -> {
            boolean gone = hidden || !s.id.equals(source.id);
            if (b == null) {
                Held h = gone ? null : mem.get(t.key);
                if (h != null) h.old = false;
            } else if (gone) {
                b.recycle();
            } else {
                mem.put(t.key, new Held(b, old));
                t.shown = true;
                // One frame for the tiles that come close together, not one for each.
                if (last) tell();
                else if (!telling) telling = main.postDelayed(tell, TELL_MS);
            }
        });
    }

    /** This tile is given up for now. The first failure of each kind in a run is logged, never with the address or key. */
    private void failed(TilesCache.Tile t, Exception e) {
        Fetch.Failed why = e instanceof Fetch.Failed ? (Fetch.Failed) e : null;
        boolean wanted;
        synchronized (cache) {
            long now = SystemClock.elapsedRealtime();
            wanted = cache.refused(t, why == null ? 0 : why.code, why == null ? 0 : why.waitMs, now);
        }
        if (!wanted || e == null) return;
        // Android's own messages can hold the address.
        String kind = why != null ? why.getMessage() : e.getClass().getSimpleName();
        synchronized (logged) {
            if (logged.add(kind)) Log.w(TAG, "a map tile could not be loaded: " + kind);
        }
    }

    private File own() throws IOException {
        if (own == null) own = ctx.getExternalFilesDir(null);
        if (own == null) throw new IOException();
        return own;
    }

    private File file(TileSource s, long key) {
        return new File(dir, s.id + "_" + TilesCache.name(key, '_') + ".png");
    }

    private void save(File f, byte[] data) {
        try {
            cache.save(f, data);
        } catch (IOException ignored) { }
    }

    /** A tile from the disk cache, or null when it is not there or was cut off while it was written. */
    private static Bitmap saved(File f) {
        try {
            byte[] data = read(f, MAX_WEB);
            return TileImage.whole(data) ? decode(data) : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static byte[] read(File f, int max) throws IOException {
        return Fetch.read(new FileInputStream(f), f.length(), max, System.nanoTime() + Fetch.TOTAL_MS * 1_000_000L);
    }

    /** The picture, at most {@link TileImage#SIDE} a side; fails when it is none or too large to unpack. */
    private static Bitmap decode(byte[] data) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int side = Math.max(o.outWidth, o.outHeight), sample = TileImage.sample(side);
        if (sample == 0) throw new Fetch.Failed("not a picture, or too large a one", 0, 0);
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        o.inSampleSize = sample;
        if (side > TileImage.SIDE) {
            // Android scales what it unpacked by target / density, blending the pixels.
            o.inDensity = side / sample;
            o.inTargetDensity = TileImage.SIDE;
        }
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) throw new Fetch.Failed("a damaged picture", 0, 0);
        return b;
    }

    private boolean online() {
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        @SuppressWarnings("deprecation") NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        return ni != null && ni.isConnected();
    }
}
