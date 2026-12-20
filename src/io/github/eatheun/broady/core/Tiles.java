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
import java.util.List;

/**
 * 256 px map tiles from the OpenStreetMap tile server (no API key; the Dark theme uses the colour filter in LiveMap).
 * It follows the OSM tile policy: a clear User-Agent, attribution and caching, with no bulk download up front.
 * Kept in memory (about 8 MB, RGB_565) and in a disk cache (7 days, at most about 40 MB), so a road driven often is
 * not downloaded again. One download thread; the newest request goes first because the car keeps moving.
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
