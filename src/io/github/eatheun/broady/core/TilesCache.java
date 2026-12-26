package io.github.eatheun.broady.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.Map;

/**
 * The tile cache rules: the request queue, age, how long to wait after a failure, and the disk cache's size. Pure with no
 * Android so they can be tested; {@link Tiles} runs the threads, the network and the images, and locks this object while
 * it uses the queue. {@code now} is a clock that only goes forward, not the unit's date, which can be set back.
 *
 * <p>A tile is looked for on the disk first and asked for from the server after, in two steps that do not wait for each
 * other: every tile on the disk can be shown while the server is slow. The queue holds the newest request first, and a
 * tile keeps its place in it until it is loaded or given up.
 */
public final class TilesCache {
    /** How long a tile that failed is left alone, and one the server says it does not have. */
    static final long RETRY = 30_000L, GONE = Fetch.DAY_MS;
    /** How long a server that refuses is left alone when it does not say: this long, then twice as long each time. */
    static final long PAUSE = 60_000L, PAUSE_MAX = 30 * 60_000L;
    /** How many 403s in a row are each about one tile, as past the edge of what a source covers, once it has sent one. */
    private static final int FORBIDDEN = 6;
    private static final long MAX_AGE = 7 * Fetch.DAY_MS, DISK_MAX = 40L * 1024 * 1024;
    private static final int QUEUE_MIN = 24, FAILED_MAX = 1000;

    /** One tile asked for, from the request until it is loaded, or given up and no longer left alone. */
    static final class Tile {
        final long key;
        /** Its download, while there is one. */
        Fetch download;
        /** The disk has an out-of-date copy of it. */
        boolean old;
        /** That copy was put in memory, where it stays until it is freed. Main thread only. */
        boolean shown;
        /** It is not on the disk, or old there, so the server is next. */
        private boolean web;
        /** A thread is at work on it. */
        private boolean busy;
        /** Once it is given up: until when the server is not asked for it. */
        private long until;

        Tile(long key) {
            this.key = key;
        }
    }

    private final LinkedList<Tile> queue = new LinkedList<>();
    /** The tiles that failed, the first to fail first. */
    private final Map<Long, Tile> failed = new LinkedHashMap<>();
    private int queueMax = QUEUE_MIN;
    /** Until when the server is left alone, and for how long the next time it refuses without saying. */
    private long pausedUntil = Long.MIN_VALUE, pause = PAUSE;
    /** How many more 403s are each about one tile; the next one after them is the server refusing everything. */
    private int spare = 1;
    private final Object disk = new Object();
    private int writes;

    /** One number for a tile; {@link #name} takes it apart again. */
    public static long key(int z, int x, int y) {
        return (long) z << 48 | (long) x << 24 | y;
    }

    /** The zoom, column and row of a tile, in this order, with {@code between} between them. */
    static String name(long key, char between) {
        return "" + (key >> 48) + between + (key >> 24 & 0xFFFFFF) + between + (key & 0xFFFFFF);
    }

    /** Let as many requests wait as memory holds tiles, and never fewer than {@link #QUEUE_MIN}. */
    public void fit(int tiles) {
        queueMax = Math.max(QUEUE_MIN, tiles);
    }

    /**
     * Request one tile, or move it to the front when it waits already; {@code old} says an out-of-date copy is shown.
     * One whose old copy was shown and is no longer in memory is looked for on the disk again, also while the server is
     * to be left alone. False when it is already in the queue, or failed and there is nothing on the disk to show; a full
     * queue drops the oldest request that is still waiting.
     */
    public boolean request(long key, boolean old, long now) {
        for (Iterator<Tile> i = queue.iterator(); i.hasNext(); ) {
            Tile t = i.next();
            if (t.key != key) continue;
            i.remove();
            if (old || !t.shown) {
                queue.addFirst(t);
                return false;
            }
            if (t.download != null) t.download.stop();
            break;
        }
        Tile mark = failed.get(key);
        boolean held = mark != null && now < mark.until;
        if (old ? held || now < pausedUntil : held && !mark.old) return false;
        Tile t = new Tile(key);
        t.web = t.old = t.shown = old;
        queue.addFirst(t);
        if (queue.size() > queueMax) {
            for (Iterator<Tile> i = queue.descendingIterator(); i.hasNext(); ) {
                if (i.next().busy) continue;
                i.remove();
                break;
            }
        }
        return true;
    }

    /** The newest request not yet looked for on the disk, or null. It is in the queue until it is loaded or given up. */
    Tile disk() {
        return take(false, false);
    }

    /** The newest request to ask the server for, one with nothing to show before one with an old copy; or null. */
    Tile web() {
        Tile t = take(true, false);
        if (t == null) t = take(true, true);
        if (t != null) t.download = new Fetch();
        return t;
    }

    private Tile take(boolean web, boolean old) {
        for (Tile t : queue) {
            if (t.busy || t.web != web || t.old != old) continue;
            t.busy = true;
            return t;
        }
        return null;
    }

    /** The disk has no copy of this tile, or an {@code old} one: the server is next, unless it is to be left alone. */
    void missing(Tile t, boolean old, long now) {
        t.old = old;
        Tile mark = failed.get(t.key);
        long until = mark == null ? pausedUntil : Math.max(mark.until, pausedUntil);
        if (now < until) {
            failed(t, until - now, now);
            return;
        }
        t.web = true;
        t.busy = false;
    }

    /** This tile is loaded. False when it is no longer wanted. */
    boolean done(Tile t) {
        if (!queue.remove(t)) return false;
        failed.remove(t.key);
        if (t.web) {
            pause = PAUSE;
            spare = FORBIDDEN;
        }
        return true;
    }

    /** The server is not asked for this tile for {@code wait}. False when it is no longer wanted: it was not its fault. */
    boolean failed(Tile t, long wait, long now) {
        if (!queue.remove(t)) return false;
        for (Iterator<Tile> i = failed.values().iterator(); i.hasNext(); ) if (i.next().until <= now) i.remove();
        failed.remove(t.key);
        t.until = now + wait;
        t.download = null;
        failed.put(t.key, t);
        if (failed.size() > FAILED_MAX) {
            Iterator<Long> oldest = failed.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
        return true;
    }

    /**
     * The server answered this tile with an error, {@code code}, and asked to be left alone for {@code after}, or 0. One
     * that refuses, or asks for time, is asked for nothing until that is over; a tile it does not have, not for a day.
     * Some servers answer 403 for a tile they do not have, so only a run of them with no tile in between is a refusal;
     * such a tile is left alone for longer than the server is, or it would be the first one asked for after.
     */
    boolean refused(Tile t, int code, long after, long now) {
        if (!queue.contains(t)) return false;
        boolean all = code == 401 || code == 429 || code == 503 && after > 0 || code == 403 && spare == 0;
        if (code == 403 && spare > 0) spare--;
        long wait = code == 403 ? 2 * Math.max(after, PAUSE_MAX) : code == 404 || code == 410 ? GONE : RETRY;
        if (!all) return failed(t, wait, now);
        // The other thread's request may be refused after this one's: that is the same refusal.
        if (now >= pausedUntil) {
            pausedUntil = now + (after > 0 ? Math.max(after, RETRY) : pause);
            if (after <= 0) pause = Math.min(pause * 2, PAUSE_MAX);
        }
        failed(t, Math.max(wait, pausedUntil - now), now);
        for (Iterator<Tile> i = queue.iterator(); i.hasNext(); ) {
            Tile w = i.next();
            if (w.web && !w.busy) i.remove();
        }
        return true;
    }

    /** True while no tile waits or is being loaded. */
    boolean idle() {
        return queue.isEmpty();
    }

    /**
     * Drop every request and stop the downloads, so nothing more is loaded while the map cannot be seen. What a thread
     * is still at work on is no longer wanted. Tiles that failed are left alone as long as before.
     */
    public void clear() {
        for (Tile t : queue) if (t.download != null) t.download.stop();
        queue.clear();
    }

    /** The source changed: nothing learned from the one before holds. */
    void reset() {
        clear();
        failed.clear();
        pausedUntil = Long.MIN_VALUE;
        pause = PAUSE;
        spare = 1;
    }

    /**
     * Let every tile that failed for want of a network be requested again at once, as when one comes up; true when there
     * was any. What the server itself refused stays refused.
     */
    public boolean retry(long now) {
        boolean any = false;
        for (Iterator<Tile> i = failed.values().iterator(); i.hasNext(); ) {
            if (i.next().until - now > RETRY) continue;
            i.remove();
            any = true;
        }
        return any;
    }

    /**
     * A tile saved at {@code modified} is still worth using at {@code now}, both by the unit's date. One saved more than a
     * day from now was saved while the date was wrong, so how old it is cannot be told.
     */
    public static boolean fresh(long modified, long now) {
        return now - modified < MAX_AGE && modified - now < Fetch.DAY_MS;
    }

    /** Write one tile. The first of a run and every 50th after it trim the folder, so short trips keep the limit too. */
    void save(File f, byte[] data) throws IOException {
        synchronized (disk) {
            File dir = f.getParentFile();
            if (!dir.exists() && !dir.mkdirs()) return;
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(data);
            }
            if (writes++ % 50 == 0) trim(dir);
        }
    }

    /**
     * Delete the oldest tiles when the disk cache is over the limit. Below it the ones past their age stay: they are what
     * the map shows with no network.
     */
    public static void trim(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        long[] size = new long[files.length];
        for (int i = 0; i < files.length; i++) total += size[i] = files[i].length();
        if (total <= DISK_MAX) return;
        // Each date is read from the disk once, not at every comparison of the sort.
        final long[] date = new long[files.length];
        Integer[] byAge = new Integer[files.length];
        for (int i = 0; i < files.length; i++) {
            date[i] = files[i].lastModified();
            byAge[i] = i;
        }
        Arrays.sort(byAge, (a, b) -> Long.compare(date[a], date[b]));
        for (int i : byAge) {
            if (total <= DISK_MAX * 3 / 4) break;
            total -= size[i];
            if (!files[i].delete()) break;
        }
    }
}
