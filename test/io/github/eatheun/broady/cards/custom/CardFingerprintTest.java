package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.junit.Test;

/** The fingerprint ties an approval to the exact files that were approved. */
public class CardFingerprintTest {
    private static ByteArrayInputStream bytes(String s) {
        return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String of(String path, String content) throws IOException {
        return new CardFingerprint().add(path, bytes(content)).digest();
    }

    @Test public void sameFilesGiveTheSameFingerprint() throws IOException {
        String a = new CardFingerprint().add("card.json", bytes("{}")).add("index.html", bytes("<p/>")).digest();
        String b = new CardFingerprint().add("card.json", bytes("{}")).add("index.html", bytes("<p/>")).digest();
        assertEquals(a, b);
    }

    @Test public void anyChangeChangesTheFingerprint() throws IOException {
        String base = of("index.html", "<p>hi</p>");
        assertNotEquals(base, of("index.html", "<p>bye</p>"));
        assertNotEquals(base, of("other.html", "<p>hi</p>"));
        assertNotEquals(base, of("sub/index.html", "<p>hi</p>"));
        String withExtra = new CardFingerprint().add("index.html", bytes("<p>hi</p>")).add("app.js", bytes(""))
                .digest();
        assertNotEquals(base, withExtra);
    }

    @Test public void theOrderFedInMattersSoCallersSortByPath() throws IOException {
        String a = new CardFingerprint().add("a.txt", bytes("1")).add("b.txt", bytes("2")).digest();
        String b = new CardFingerprint().add("b.txt", bytes("2")).add("a.txt", bytes("1")).digest();
        assertNotEquals(a, b);
    }

    /**
     * The documented layout - path, a zero byte, the bytes, a zero byte - hashed with SHA-256, so a file read in
     * pieces gives the same digest as the whole file at once. The expected value comes from the JDK's own SHA-256.
     */
    @Test public void isSha256OfPathAndBytesEvenForALargeFile() throws Exception {
        byte[] big = new byte[10_000];
        for (int i = 0; i < big.length; i++) big[i] = (byte) (i * 31);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        sha.update("img/big.bin".getBytes(StandardCharsets.UTF_8));
        sha.update((byte) 0);
        sha.update(big);
        sha.update((byte) 0);
        StringBuilder want = new StringBuilder();
        for (byte b : sha.digest()) want.append(String.format("%02x", b & 0xff));
        assertEquals(want.toString(), new CardFingerprint().add("img/big.bin", new ByteArrayInputStream(big)).digest());
    }
}
