package com.goldendash.launcher;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.Map;
import java.util.Set;

/**
 * Aturan cache tile: antrean permintaan, umur, jeda coba ulang, dan pemangkasan disk. Murni tanpa Android supaya
 * bisa diuji; {@link Tiles} yang menjalankan thread, jaringan, dan gambarnya, dan yang mengunci objek ini saat
 * memakai antreannya.
 */
final class TilesCache {
    private static final long MAX_AGE = 7L * 24 * 3600_000L, RETRY = 30_000L, DISK_MAX = 40L * 1024 * 1024;
    private static final int QUEUE_MAX = 24;

    private final LinkedList<String> queue = new LinkedList<>();
    private final Set<String> pending = new HashSet<>();
    private final Map<String, Long> failed = new HashMap<>();

    /** Minta satu tile. False bila sudah diminta atau baru saja gagal; antrean penuh membuang permintaan terlama. */
    boolean request(String key, long now) {
        Long f = failed.get(key);
        if (pending.contains(key) || (f != null && now - f < RETRY)) return false;
        pending.add(key);
        queue.addFirst(key);
        while (queue.size() > QUEUE_MAX) pending.remove(queue.removeLast());
        return true;
    }

    /** Permintaan terbaru, atau null bila antrean kosong. Tetap dianggap diminta sampai {@link #done}. */
    String next() {
        return queue.pollFirst();
    }

    /** Catat hasil satu tile yang diambil lewat {@link #next}. */
    void done(String key, boolean ok, long now) {
        pending.remove(key);
        if (ok) failed.remove(key);
        else failed.put(key, now);
    }

    /** Cache masih layak dipakai selama belum lewat MAX_AGE. */
    static boolean fresh(long lastModified, long now) {
        return now - lastModified < MAX_AGE;
    }

    /** Hapus tile terlama bila cache disk melebihi batas. */
    static void trim(File dir) {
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
