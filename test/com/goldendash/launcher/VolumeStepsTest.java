package com.goldendash.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Langkah volume MCU. SliderCard hanya menjalankan efeknya; urutan dan keputusan diuji di sini tanpa Android.
 */
public class VolumeStepsTest {

    /** Nilai "via" yang tersimpan di preferensi pengguna, jadi angkanya tidak boleh berubah. */
    private static final int UNKNOWN = 0, KEY = 1, ADJUST = 2;

    /** Sebelum batas atas pernah dipelajari, slider memakai maksimum 40. */
    @Test public void defaultMaximumIsForty() {
        assertEquals(40, VolumeSteps.mcuMax(VolumeSteps.DEFAULT_MAX, 0));
    }

    /** mcuMax: maksimum tersimpan, tapi tidak pernah di bawah nilai MCU sekarang (dan minimal 1). */
    @Test public void maxNeverDropsBelowCurrentOrOne() {
        assertEquals(40, VolumeSteps.mcuMax(40, 0));
        assertEquals(55, VolumeSteps.mcuMax(40, 55));
        assertEquals(10, VolumeSteps.mcuMax(10, 5));
        assertEquals(1, VolumeSteps.mcuMax(0, 0));
        assertEquals(1, VolumeSteps.mcuMax(-5, -5));
    }

    /** Tanpa target tidak ada yang dikirim. */
    @Test public void noTargetSendsNothing() {
        VolumeSteps s = new VolumeSteps();
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, s.action);
    }

    /** Target tercapai atau MCU belum terbaca: berhenti. */
    @Test public void stopsAtTargetAndWhenMcuIsUnreadable() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(20, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, s.action);

        VolumeSteps t = new VolumeSteps();
        t.setTarget(20);
        t.step(-1, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, t.action);
    }

    /** Langkah pertama memakai tombol volume dan naik selama target di atas nilai sekarang. */
    @Test public void firstStepUsesTheVolumeKeys() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(KEY, s.via);
        assertEquals(true, s.up);
        assertEquals(true, s.waiting());
    }

    /** Menurun bila target di bawah nilai sekarang. */
    @Test public void stepsDownTowardsALowerTarget() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(5);
        s.step(20, UNKNOWN);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(false, s.up);
    }

    /** Cara yang berhasil diingat supaya langkah berikutnya memakainya lagi. */
    @Test public void remembersTheMethodThatWorked() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(UNKNOWN, s.rememberVia);

        // MCU bergerak 0 -> 5 lewat tombol volume: cara itu terbukti.
        s.step(5, UNKNOWN);
        assertEquals(KEY, s.rememberVia);
        assertEquals(KEY, s.via);
    }

    /** Headunit yang hanya menurut pada adjustStreamVolume: cara itulah yang diingat, bukan tombol volume. */
    @Test public void remembersAdjustWhenOnlyAdjustWorked() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        s.step(0, UNKNOWN);

        // MCU baru bergerak 0 -> 5 setelah adjustStreamVolume.
        s.step(5, UNKNOWN);
        assertEquals(ADJUST, s.rememberVia);
        assertEquals(ADJUST, s.via);
    }

    /** Setelah aplikasi dibuka ulang, cara yang tersimpan langsung dipakai tanpa mencoba tombol volume dulu. */
    @Test public void usesTheSavedMethodFromTheFirstStep() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, ADJUST);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(ADJUST, s.via);
    }

    /** adjustStreamVolume yang tersimpan lalu berhenti bergerak berarti sudah di batas, bukan gagal. */
    @Test public void savedAdjustThatStopsMovingIsAtTheLimit() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(30);
        s.step(25, ADJUST);
        s.step(25, ADJUST);
        assertEquals(VolumeSteps.Action.AT_LIMIT, s.action);
        assertEquals(25, s.learnMax);
    }

    /** Cara yang sudah tercatat tidak perlu dicatat ulang. */
    @Test public void doesNotRememberAKnownMethodAgain() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, KEY);
        assertEquals(KEY, s.via);
        s.step(5, KEY);
        assertEquals(UNKNOWN, s.rememberVia);
    }

    /** Tombol volume tidak mengubah MCU: cara kedua (adjustStreamVolume) dicoba. */
    @Test public void fallsBackToAdjustWhenKeysDoNothing() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(KEY, s.via);

        // MCU tidak bergerak sama sekali.
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(ADJUST, s.via);
    }

    /** Dua-duanya gagal: menyerah dan kembali ke tombol untuk percobaan berikutnya. */
    @Test public void givesUpWhenNothingWorks() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        s.step(0, UNKNOWN);
        assertEquals(ADJUST, s.via);

        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.GIVE_UP, s.action);
        // Setelah menyerah tidak ada langkah yang dikirim lagi.
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, s.action);

        // Target baru mulai lagi dari tombol volume.
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.SEND, s.action);
        assertEquals(KEY, s.via);
    }

    /** Cara diketahui tapi volume berhenti bergerak: batas atas MCU dipelajari. */
    @Test public void learnsTheMaximumWhenVolumeStopsRising() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(30);
        s.step(25, KEY);
        assertEquals(VolumeSteps.Action.SEND, s.action);

        s.step(25, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, s.action);
        assertEquals(25, s.learnMax);
    }

    /** Batas bawah belajar: 10 dicatat sebagai maksimum, 9 tidak. */
    @Test public void learnsAMaximumOnlyFromTenUp() {
        VolumeSteps ten = new VolumeSteps();
        ten.setTarget(30);
        ten.step(10, KEY);
        ten.step(10, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, ten.action);
        assertEquals(10, ten.learnMax);

        VolumeSteps nine = new VolumeSteps();
        nine.setTarget(30);
        nine.step(9, KEY);
        nine.step(9, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, nine.action);
        assertEquals(-1, nine.learnMax);
    }

    /** Menurun ke batas bawah: nilai sekarang bukan maksimum, jadi tidak dicatat. */
    @Test public void doesNotLearnAMaximumWhenSteppingDown() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(5);
        s.step(20, KEY);
        s.step(20, KEY);
        assertEquals(VolumeSteps.Action.AT_LIMIT, s.action);
        assertEquals(-1, s.learnMax);
    }

    /** Reset membatalkan langkah yang sedang menunggu. */
    @Test public void resetCancelsAPendingStep() {
        VolumeSteps s = new VolumeSteps();
        s.setTarget(20);
        s.step(0, UNKNOWN);
        assertEquals(true, s.waiting());
        s.reset();
        assertEquals(false, s.waiting());
        s.step(0, UNKNOWN);
        assertEquals(VolumeSteps.Action.DONE, s.action);
    }
}
