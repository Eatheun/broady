package com.goldendash.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Kode cuaca WMO → bentuk ikon dan teks. Weather.code adalah status bersama, jadi setiap uji menyetelnya sendiri
 * dan mengembalikan nilainya afterwards.
 */
public class WeatherTest {

    private int saved;

    @Before public void save() {
        saved = Weather.code;
    }

    @After public void restore() {
        Weather.code = saved;
    }

    private static int kindOf(int code) {
        Weather.code = code;
        return Weather.kind();
    }

    private static String descOf(int code) {
        Weather.code = code;
        return Weather.desc();
    }

    @Test public void noCodeMeansNone() {
        assertEquals(Weather.NONE, kindOf(-1));
        assertNull(descOf(-1));
    }

    @Test public void clearAndPartlyCloudy() {
        assertEquals(Weather.SUN, kindOf(0));
        assertEquals("Cerah", descOf(0));
        assertEquals(Weather.SUN, kindOf(1));
        assertEquals("Cerah", descOf(1));
        assertEquals(Weather.PARTLY, kindOf(2));
        assertEquals("Cerah berawan", descOf(2));
    }

    @Test public void overcast() {
        assertEquals(Weather.CLOUD, kindOf(3));
        assertEquals("Berawan", descOf(3));
    }

    @Test public void fog() {
        assertEquals(Weather.FOG, kindOf(45));
        assertEquals("Berkabut", descOf(45));
        assertEquals(Weather.FOG, kindOf(48));
        assertEquals("Berkabut", descOf(48));
    }

    @Test public void drizzle() {
        for (int c = 51; c <= 57; c++) {
            assertEquals(Weather.RAIN, kindOf(c));
            assertEquals("Gerimis", descOf(c));
        }
    }

    @Test public void drizzleStopsAtTheTopOfItsRange() {
        // 58-60 are outside the drizzle range, so they fall through to the overcast text.
        assertEquals("Berawan", descOf(58));
        assertEquals("Berawan", descOf(60));
    }

    @Test public void rainStrengths() {
        assertEquals("Hujan ringan", descOf(61));
        assertEquals("Hujan ringan", descOf(80));
        assertEquals("Hujan sedang", descOf(63));
        assertEquals("Hujan sedang", descOf(81));
        assertEquals("Hujan lebat", descOf(65));
        assertEquals("Hujan lebat", descOf(82));
        assertEquals("Hujan", descOf(66));
        assertEquals("Hujan", descOf(67));
        for (int c : new int[] {61, 63, 65, 66, 67, 80, 81, 82}) {
            assertEquals(Weather.RAIN, kindOf(c));
        }
    }

    @Test public void snow() {
        for (int c = 71; c <= 77; c++) {
            assertEquals(Weather.SNOW, kindOf(c));
            assertEquals("Salju", descOf(c));
        }
        assertEquals(Weather.SNOW, kindOf(85));
        assertEquals("Salju", descOf(85));
        assertEquals(Weather.SNOW, kindOf(86));
        assertEquals("Salju", descOf(86));
    }

    @Test public void storm() {
        for (int c = 95; c <= 99; c++) {
            assertEquals(Weather.STORM, kindOf(c));
            assertEquals("Hujan petir", descOf(c));
        }
    }

    @Test public void unlistedCodesFallBackToCloudy() {
        // Kode di luar daftar tidak boleh membuat ikon atau teks kosong.
        assertEquals(Weather.CLOUD, kindOf(4));
        assertEquals("Berawan", descOf(4));
        assertEquals(Weather.CLOUD, kindOf(44));
        assertEquals("Berawan", descOf(44));
    }

    @Test public void snowBoundaryIsExclusiveAbove() {
        // 78 bukan salju: batas atas 77.
        assertEquals(Weather.RAIN, kindOf(78));
        assertEquals(Weather.SNOW, kindOf(77));
    }
}