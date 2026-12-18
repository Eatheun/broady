package com.goldendash.launcher;

/**
 * Langkah volume. Di headunit NWD volume Android dikunci di maksimum dan volume asli ada di MCU, jadi slider
 * meniru knob: naik/turun selangkah demi selangkah sampai mencapai nilai tujuan. Dua cara dicoba (tombol volume,
 * lalu adjustStreamVolume); cara yang terbukti mengubah volume MCU diingat, dan batas atas MCU dipelajari saat
 * volume berhenti naik. Aturan murni tanpa Android supaya bisa diuji; {@link SliderCard} yang menjalankan
 * efeknya (AudioManager, SharedPreferences, Toast).
 */
final class VolumeSteps {
    /** Cara mengubah volume MCU: belum diketahui, tombol volume lewat AudioManager, atau adjustStreamVolume. */
    static final int VIA_UNKNOWN = 0, VIA_KEY = 1, VIA_ADJUST = 2;

    /** Batas atas MCU bawaan sebelum pernah dipelajari. */
    static final int DEFAULT_MAX = 40;
    /** Nilai MCU minimum saat batas atas masih boleh dipelajari. */
    static final int LEARN_MIN = 10;

    /** Keputusan satu langkah. */
    enum Action {
        /** Tidak ada langkah: target selesai, hilang, atau sudah tercapai. */
        DONE,
        /** Cara yang sudah diketahui tapi volume tidak bergerak: sudah di batas. */
        AT_LIMIT,
        /** Tidak ada cara yang berhasil sama sekali. */
        GIVE_UP,
        /** Kirim satu langkah menuju target. */
        SEND
    }

    /** Nilai MCU yang dipakai slider: maksimum tersimpan, tapi tidak lebih kecil dari nilai MCU sekarang. */
    static int mcuMax(int stored, int current) {
        return Math.max(stored, Math.max(1, current));
    }

    private int target = -1, before, sentVia, tryVia = VIA_KEY;
    private boolean waiting;

    // Hasil langkah terakhir, hanya berlaku setelah step().
    Action action;
    boolean up;
    /** Cara yang dipakai mengirim langkah (hanya bila action == SEND). */
    int via;
    /** Cara yang terbukti mengubah MCU dan belum pernah dicatat (VIA_UNKNOWN bila tidak ada). */
    int rememberVia = VIA_UNKNOWN;
    /** Batas atas MCU baru yang dipelajari (-1 bila tidak ada). */
    int learnMax = -1;

    /** Sedang menunggu hasil langkah sebelumnya. */
    boolean waiting() {
        return waiting;
    }

    /** Setel nilai MCU tujuan. */
    void setTarget(int t) {
        target = t;
    }

    /** Batalkan langkah yang sedang berjalan. */
    void reset() {
        waiting = false;
        target = -1;
    }

    /**
     * Satu langkah dengan nilai MCU {@code cur} sekarang dan cara tercatat {@code knownVia}. Memeriksa hasil langkah
     * sebelumnya lebih dulu, lalu memutuskan langkah berikutnya.
     */
    void step(int cur, int knownVia) {
        rememberVia = VIA_UNKNOWN;
        learnMax = -1;
        if (waiting) {
            waiting = false;
            if (cur != before) {
                // Langkah sebelumnya berhasil: ingat cara yang dipakai.
                if (knownVia == VIA_UNKNOWN) rememberVia = sentVia;
            } else if (knownVia == VIA_UNKNOWN && sentVia == VIA_KEY) {
                // Tombol volume tidak mengubah MCU: coba adjustStreamVolume berikutnya.
                tryVia = VIA_ADJUST;
            } else if (knownVia == VIA_UNKNOWN) {
                // Dua-duanya tidak mengubah MCU: headunit ini belum bisa diatur dari sini.
                target = -1;
                tryVia = VIA_KEY;
                action = Action.GIVE_UP;
                return;
            } else {
                // Cara sudah diketahui tapi volume tidak bergerak: sudah di batas.
                if (target > cur && cur >= LEARN_MIN) learnMax = cur;
                target = -1;
                action = Action.AT_LIMIT;
                return;
            }
        }
        if (target < 0 || cur < 0 || cur == target) {
            target = -1;
            action = Action.DONE;
            return;
        }
        up = target > cur;
        sentVia = knownVia != VIA_UNKNOWN ? knownVia : tryVia;
        via = sentVia;
        before = cur;
        waiting = true;
        action = Action.SEND;
    }
}
