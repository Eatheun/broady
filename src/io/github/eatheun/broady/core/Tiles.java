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
import android.util.LruCache;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 256 px map tiles from the owner's {@link TileSource}; Broady ships none, and nothing here runs until one is set. It
 * fetches the way tile providers ask: a clear User-Agent, and caching, with no bulk download up front. Kept in memory
 * (about 8 MB, RGB_565), and tiles downloaded over https in a disk cache too (7 days, at most about 40 MB), so a road
 * driven often is not downloaded again; tiles kept in Broady's folder are read from there. One thread; the newest
 * request goes first because the car keeps moving. A tile that failed may be asked for again once 30 s have passed, the
 * next time the map draws, or, with a source on the internet, at once when a network comes up or gains internet.
 *
 * <p>While Broady is hidden nothing is kept in memory ({@link #letGo}): the map asks for its tiles again when it is
 * next drawn, and they come back from the disk cache or Broady's folder.
 */
public final class Tiles {
    public interface Listener {
        public void onTile();
    }

    private static final String AGENT = "Broady/0.3.0 (+https://github.com/Eatheun/broady)";

    private static Tiles instance;
    /** Broady is hidden, from {@link #letGo} until {@link #shown}. Main thread only. */
    private static boolean hidden;

    private final Context ctx;
    /** The disk cache, set by the tile thread, the only one that uses it, so the main thread never looks at the disk. */
    private File dir;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) {
            return b.getByteCount();
        }
    };
    private final TilesCache cache = new TilesCache();
    private final List<Listener> listeners = new ArrayList<>();
    private int writes;
    private boolean watching;
    /** The source the map uses now; a tile asked for under another one is not fetched. */
    private volatile TileSource source;

    /** The tiles of this source; the first call starts the thread, so call it only once there is a source. */
    public static Tiles get(Context c, TileSource s) {
        if (instance == null) instance = new Tiles(c.getApplicationContext());
        instance.source = s;
        if (!s.local) instance.watch();
        return instance;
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
        Thread t = new Thread(this::work, "tiles");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Once a network comes up, and again the first time it gains internet, the tiles that failed are asked for again: the
     * listeners draw once and ask for them.
     */
    private void watch() {
        if (watching) return;
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return;
        watching = true;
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
            any = cache.retry();
        }
        if (any) main.post(this::tell);
    }

    private void tell() {
        for (Listener l : new ArrayList<>(listeners)) l.onTile();
    }

    /**
     * Broady is hidden: free the tiles in memory, drop the requests still waiting, and drop any tile that finishes
     * loading before it is shown again. Nothing is started for this when there was no map. Returns how many tiles let go.
     */
    public static int letGo() {
        hidden = true;
        if (instance == null) return 0;
        synchronized (instance.cache) {
            instance.cache.clear();
        }
        // The map takes its tiles from here at each draw and keeps none, and a frame Android still has to draw keeps
        // its own reference, so the pixels can be freed now rather than when the garbage collector next runs.
        Collection<Bitmap> held = instance.mem.snapshot().values();
        instance.mem.evictAll();
        for (Bitmap b : held) b.recycle();
        return held.size();
    }

    /** Broady can be seen again: tiles are kept in memory once more. */
    public static void shown() {
        hidden = false;
    }

    public void add(Listener l) {
        listeners.add(l);
    }

    public void remove(Listener l) {
        listeners.remove(l);
    }

    /** A tile from memory, or null while it is fetched from disk/network (the caller is told through the Listener). */
    public Bitmap get(int z, int x, int y) {
        String key = source.id + "/" + z + "/" + x + "/" + y;
        Bitmap b = mem.get(key);
        if (b != null) return b;
        synchronized (cache) {
            if (cache.request(key, System.currentTimeMillis())) cache.notify();
        }
        return null;
    }

    private void work() {
        dir = new File(ctx.getCacheDir(), "maptiles");
        while (true) {
            String key;
            synchronized (cache) {
                while ((key = cache.next()) == null) {
                    try {
                        cache.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }
            Bitmap b = load(key);
            synchronized (cache) {
                cache.done(key, b != null, System.currentTimeMillis());
            }
            if (b != null) {
                final Bitmap fb = b;
                final String fk = key;
                main.post(() -> {
                    if (hidden) {
                        fb.recycle();
                        return;
                    }
                    mem.put(fk, fb);
                    tell();
                });
            }
        }
    }

    private Bitmap load(String key) {
        TileSource s = source;
        String[] k = key.split("/");
        if (!k[0].equals(s.id)) return null;
        String at = s.tile(Integer.parseInt(k[1]), Integer.parseInt(k[2]), Integer.parseInt(k[3]));
        if (s.local) {
            try {
                File own = ctx.getExternalFilesDir(null);
                return own == null ? null : decode(new File(own, at));
            } catch (RuntimeException e) {
                return null;
            }
        }
        File f = new File(dir, key.replace('/', '_') + ".png");
        boolean fresh = f.exists() && TilesCache.fresh(f.lastModified(), System.currentTimeMillis());
        if (fresh || (f.exists() && !online())) {
            Bitmap b = decode(f);
            if (b != null) return b;
        }
        if (!online()) return null;
        try {
            byte[] data = download(at);
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, opts());
            if (b == null) return null;
            save(f, data);
            return b;
        } catch (Exception e) {
            return f.exists() ? decode(f) : null;
        }
    }

    private static BitmapFactory.Options opts() {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return o;
    }

    private static Bitmap decode(File f) {
        return BitmapFactory.decodeFile(f.getPath(), opts());
    }

    private boolean online() {
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        @SuppressWarnings("deprecation") NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        return ni != null && ni.isConnected();
    }

    private static byte[] download(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(8000);
        con.setReadTimeout(8000);
        con.setRequestProperty("User-Agent", AGENT);
        try (InputStream in = con.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            con.disconnect();
        }
    }

    private void save(File f, byte[] data) {
        try {
            if (!dir.exists() && !dir.mkdirs()) return;
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(data);
            }
            if (++writes % 50 == 0) TilesCache.trim(dir);
        } catch (Exception ignored) { }
    }
}
