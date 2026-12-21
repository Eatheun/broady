package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

/** The fingerprint ties an approval to the exact files that were approved. */
public class CardFingerprintTest {
    private static byte[] bytes(String s) {
        return s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test public void sameFilesGiveTheSameFingerprint() {
        String a = new CardFingerprint().add("card.json", bytes("{}")).add("index.html", bytes("<p/>")).digest();
        String b = new CardFingerprint().add("card.json", bytes("{}")).add("index.html", bytes("<p/>")).digest();
        assertEquals(a, b);
    }

    @Test public void anyChangeChangesTheFingerprint() {
        String base = CardFingerprint.of("index.html", bytes("<p>hi</p>"));
        assertNotEquals(base, CardFingerprint.of("index.html", bytes("<p>bye</p>")));
        assertNotEquals(base, CardFingerprint.of("other.html", bytes("<p>hi</p>")));
        String withExtra = new CardFingerprint().add("index.html", bytes("<p>hi</p>")).add("app.js", bytes(""))
                .digest();
        assertNotEquals(base, withExtra);
    }

    @Test public void theOrderFedInMattersSoCallersSortByName() {
        String a = new CardFingerprint().add("a.txt", bytes("1")).add("b.txt", bytes("2")).digest();
        String b = new CardFingerprint().add("b.txt", bytes("2")).add("a.txt", bytes("1")).digest();
        assertNotEquals(a, b);
    }
}
