package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The owner's tile source from tiles.json. Broady ships none, so every way the file can be missing or wrong must come
 * back as no source, which leaves the plain backdrop; and the key must reach only the tile address.
 */
public class TileSourceTest {
    private static final String WEB =
            "{\"url\": \"https://tiles.example.com/{z}/{x}/{y}.png?key={key}\", \"key\": \"k123\", \"attribution\": \"(c) Example\"}";

    @Test public void readsAnHttpsSourceWithItsKeyAndAttribution() {
        TileSource s = TileSource.parse(WEB);
        assertFalse(s.local);
        assertEquals("(c) Example", s.attribution);
        assertEquals("https://tiles.example.com/16/35210/21493.png?key=k123", s.tile(16, 35210, 21493));
    }

    @Test public void readsTilesKeptInBroadysFolder() {
        TileSource s = TileSource.parse("{\"url\": \"tiles/{z}/{x}/{y}.png\"}");
        assertTrue(s.local);
        assertEquals("", s.attribution);
        assertEquals("tiles/16/1/2.png", s.tile(16, 1, 2));
    }

    @Test public void needsNoKeyWhenTheAddressHasNone() {
        TileSource s = TileSource.parse("{\"url\": \"https://t.example.org/{z}/{x}/{y}.png\"}");
        assertEquals("https://t.example.org/3/4/5.png", s.tile(3, 4, 5));
    }

    /** No file, a damaged one, or one that names no usable address: no source, so the map stays a plain backdrop. */
    @Test public void refusesWhatNamesNoSource() {
        assertNull(TileSource.parse(null));
        assertNull(TileSource.parse(""));
        assertNull(TileSource.parse("{\"url\": "));
        assertNull(TileSource.parse("[\"https://t.example.org/{z}/{x}/{y}.png\"]"));
        assertNull(TileSource.parse("{}"));
        assertNull(TileSource.parse("{\"url\": 12}"));
        assertNull(TileSource.parse("{\"url\": \"https://t.example.org/{z}/{x}.png\"}"));
        assertNull(TileSource.parse("{\"url\": \"https://t.example.org/{x}/{y}.png\"}"));
    }

    /** Plain http would send the key and the position in the clear; Android 9 and up refuse it anyway. */
    @Test public void refusesAnAddressThatIsNotHttps() {
        assertNull(TileSource.parse("{\"url\": \"http://t.example.org/{z}/{x}/{y}.png\"}"));
        assertNull(TileSource.parse("{\"url\": \"ftp://t.example.org/{z}/{x}/{y}.png\"}"));
        assertNull(TileSource.parse("{\"url\": \"file:///sdcard/{z}/{x}/{y}.png\"}"));
    }

    /** A path is read inside Broady's folder only. */
    @Test public void refusesAPathOutsideBroadysFolder() {
        assertNull(TileSource.parse("{\"url\": \"/sdcard/tiles/{z}/{x}/{y}.png\"}"));
        assertNull(TileSource.parse("{\"url\": \"../../other/{z}/{x}/{y}.png\"}"));
        assertNull(TileSource.parse("{\"url\": \"tiles/../../{z}/{x}/{y}.png\"}"));
    }

    @Test public void refusesAKeyedAddressWithNoKey() {
        assertNull(TileSource.parse("{\"url\": \"https://t.example.org/{z}/{x}/{y}.png?key={key}\"}"));
        assertNull(TileSource.parse("{\"url\": \"https://t.example.org/{z}/{x}/{y}.png?key={key}\", \"key\": \" \"}"));
    }

    /** Providers' examples have a server letter, a size or a style in the address; nothing here would fill them in. */
    @Test public void refusesAPlaceNothingFillsIn() {
        assertNull(TileSource.parse("{\"url\": \"https://{s}.t.example.org/{z}/{x}/{y}.png\"}"));
        assertNull(TileSource.parse("{\"url\": \"https://t.example.org/{z}/{x}/{y}{r}.png\"}"));
        assertNull(TileSource.parse("{\"url\": \"https://t.example.org/{style-id}/{z}/{x}/{y}.png\"}"));
        assertNull(TileSource.parse("{\"url\": \"tiles/{q}/{z}/{x}/{y}.png\"}"));
    }

    /** What a server refused is only held against the same address with the same key. */
    @Test public void knowsTheSameSource() {
        TileSource a = TileSource.parse(WEB);
        assertTrue(a.same(TileSource.parse(WEB)));
        assertFalse(a.same(TileSource.parse(WEB.replace("k123", "another"))));
        assertFalse(a.same(TileSource.parse(WEB.replace("tiles.example.com", "maps.example.net"))));
        assertFalse(a.same(null));
        assertEquals(a.tile(16, 35210, 21493), a.tile(TilesCache.key(16, 35210, 21493)));
    }

    /** The cache name comes from the address without the key, so a new key keeps the cached tiles and leaks nothing. */
    @Test public void namesTheCacheByTheAddressAlone() {
        TileSource a = TileSource.parse(WEB);
        TileSource b = TileSource.parse(WEB.replace("k123", "another"));
        TileSource c = TileSource.parse(WEB.replace("tiles.example.com", "maps.example.net"));
        assertEquals(a.id, b.id);
        assertNotEquals(a.id, c.id);
        assertFalse(a.id.contains("k123"));
        assertFalse(a.id.contains("/"));
    }
}
