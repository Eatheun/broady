package io.github.eatheun.broady.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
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
 * 256 px map tiles from the OpenStreetMap tile server (no API key; the Dark theme uses the colour filter in LiveMap).
 * It follows the OSM tile policy: a clear User-Agent, attribution and caching, with no bulk download up front.
 * Kept in memory (about 8 MB, RGB_565) and in a disk cache (7 days, at most about 40 MB), so a road driven often is
 * not downloaded again. One download thread; the newest request goes first because the car keeps moving.
 *
 * <p>While Broady is hidden nothing is kept in memory ({@link #letGo}): the map asks for its tiles again when it is
 * next drawn, and they come back from the disk cache.
 */
public final class Tiles {
    public static final String OSM = "osm";
    public static final String ATTRIBUTION = "© OpenStreetMap contributors";
    /** The tile server per style; change it here when using another provider (for example one with your own API key). */
    private static final String OSM_URL = "https://tile.openstreetmap.org/";

    public interface Listener {
        public void onTile();
    }

    private static final String AGENT = "Broady/0.3.0 (+https://github.com/Eatheun/broady)";

    private static Tiles instance;
    /** Broady is hidden, from {@link #letGo} until {@link #shown}. Main thread only. */
    private static boolean hidden;

    private final Context ctx;
    private final File dir;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) {
            return b.getByteCount();
        }
    };
    private final TilesCache cache = new TilesCache();
    private final List<Listener> listeners = new ArrayList<>();
    private int writes;

    public static Tiles get(Context c) {
        if (instance == null) instance = new Tiles(c.getApplicationContext());
        return instance;
    }

    private Tiles(Context c) {
        ctx = c;
        dir = new File(c.getCacheDir(), "tiles");
        Thread t = new Thread(this::work, "tiles");
        t.setDaemon(true);
        t.start();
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
    public Bitmap get(String style, int z, int x, int y) {
        String key = style + "/" + z + "/" + x + "/" + y;
        Bitmap b = mem.get(key);
        if (b != null) return b;
        synchronized (cache) {
            if (cache.request(key, System.currentTimeMillis())) cache.notify();
        }
        return null;
    }

    private void work() {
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
                    for (Listener l : new ArrayList<>(listeners)) l.onTile();
                });
            }
        }
    }

    private Bitmap load(String key) {
        File f = new File(dir, key.replace('/', '_') + ".png");
        boolean fresh = f.exists() && TilesCache.fresh(f.lastModified(), System.currentTimeMillis());
        if (fresh || (f.exists() && !online())) {
            Bitmap b = decode(f);
            if (b != null) return b;
        }
        if (!online()) return null;
        try {
            byte[] data = download(OSM_URL + key.substring(key.indexOf('/') + 1) + ".png");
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
