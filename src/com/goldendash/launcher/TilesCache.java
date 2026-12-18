package com.goldendash.launcher;

/**
 * Aturan cache tile: umur, batas ukuran, dan jeda coba ulang. Murni tanpa Android supaya bisa diuji;
 * {@link Tiles} yang memakai aturan ini untuk file dan jaringan.
 */
final class TilesCache {
    static final long MAX_AGE = 7L * 24 * 3600_000L;
    static final long RETRY = 30_000L;
    static final long DISK_MAX = 40L * 1024 * 1024;
    static final int QUEUE_MAX = 24;

    private TilesCache() { }

    /** Cache masih layak dipakai selama belum lewat MAX_AGE. */
    static boolean fresh(long lastModified, long now) {
        return now - lastModified < MAX_AGE;
    }

    /** Gagal diunduh belum lama: jangan coba lagi sebelum RETRY lewat. */
    static boolean retrySoon(long failedAt, long now) {
        return now - failedAt < RETRY;
    }

    /** Antrean kelebihan batas: tile terlama harus dibuang. */
    static boolean queueOver(int size) {
        return size > QUEUE_MAX;
    }

    /** Cache disk melebihi batas: perlu pemangkasan. */
    static boolean overDisk(long total) {
        return total > DISK_MAX;
    }

    /** Pemangkasan belum selesai selama total masih di atas DISK_MAX * 3/4. */
    static boolean keepTrimming(long total) {
        return total > DISK_MAX * 3 / 4;
    }
}