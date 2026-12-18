package com.goldendash.launcher;

/**
 * Kecepatan dari fix GPS. Aturan murni tanpa Android supaya bisa diuji; {@link Loc} yang membaca fix sungguhan.
 */
final class GpsSpeed {
    /** Fix lebih tua dari ini dianggap basi. */
    static final long MAX_AGE_MS = 4000L;

    private GpsSpeed() { }

    /** Kecepatan bulat km/jam; 0 bila fix tidak punya kecepatan, bukan dari GPS, atau sudah basi. */
    static int kmh(boolean hasSpeed, boolean gps, long ageMs, float metresPerSecond) {
        if (!hasSpeed || !gps) return 0;
        if (ageMs > MAX_AGE_MS) return 0;
        float kmh = metresPerSecond * 3.6f;
        return kmh < 2f ? 0 : Math.round(kmh);
    }
}
