package com.goldendash.launcher;

/**
 * Teks notifikasi navigasi. Aturan murni tanpa Android supaya bisa diuji; {@link NotifListener} yang memakainya.
 */
final class NotifText {
    private NotifText() { }

    /** True bila teksnya sebuah jarak, mis. "300 m", "1.5 km", "12 mi". */
    static boolean isDistance(String s) {
        return s.matches("^\\s*[\\d.,]+\\s?(m|km|mi|ft|yd)\\b.*");
    }
}
