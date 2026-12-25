package io.github.eatheun.broady.core;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.Map;
import java.util.Set;

/**
 * The tile cache rules: the request queue, age, retry delay, and disk trimming. Pure with no Android so they can be
 * tested; {@link Tiles} runs the threads, the network and the images, and locks this object while it uses the queue.
 */
public final class TilesCache {
    private static final long MAX_AGE = 7L * 24 * 3600_000L, RETRY = 30_000L, DISK_MAX = 40L * 1024 * 1024;
    private static final int QUEUE_MIN = 24;

    private final LinkedList<String> queue = new LinkedList<>();
    private final Set<String> pending = new HashSet<>();
    private final Map<String, Long> failed = new HashMap<>();
    private int queueMax = QUEUE_MIN;

    /** Let as many requests wait as memory holds tiles, and never fewer than {@link #QUEUE_MIN}. */
    public void fit(int tiles) {
        queueMax = Math.max(QUEUE_MIN, tiles);
    }

    /** Request one tile. False when it is already requested or failed recently; a full queue drops the oldest request. */
    public boolean request(String key, long now) {
        Long f = failed.get(key);
        if (pending.contains(key) || (f != null && now - f < RETRY)) return false;
        pending.add(key);
        queue.addFirst(key);
        while (queue.size() > queueMax) pending.remove(queue.removeLast());
        return true;
    }

    /** The newest request, or null when the queue is empty. It still counts as requested until {@link #done}. */
    public String next() {
        return queue.pollFirst();
    }

    /**
     * Drop every request still waiting, so nothing more is loaded while the map is hidden. A tile already taken through
     * {@link #next} stays requested until {@link #done}, and tiles that failed keep their retry delay.
     */
    public void clear() {
        pending.removeAll(queue);
        queue.clear();
    }

    /** Record the result of one tile taken through {@link #next}. */
    public void done(String key, boolean ok, long now) {
        pending.remove(key);
        if (ok) failed.remove(key);
        else failed.put(key, now);
    }

    /** Let every failed tile be requested again at once, as when a network comes up; true when any had failed. */
    public boolean retry() {
        boolean any = !failed.isEmpty();
        failed.clear();
        return any;
    }

    /** The cache is still worth using while MAX_AGE has not passed. */
    public static boolean fresh(long lastModified, long now) {
        return now - lastModified < MAX_AGE;
    }

    /** Delete the oldest tiles when the disk cache is over the limit. */
    public static void trim(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File f : files) total += f.length();
        if (total <= DISK_MAX) return;
        Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File f : files) {
            if (total <= DISK_MAX * 3 / 4) break;
            total -= f.length();
            if (!f.delete()) break;
        }
    }
}
