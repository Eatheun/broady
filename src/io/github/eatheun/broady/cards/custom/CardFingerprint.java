package io.github.eatheun.broady.cards.custom;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * A fingerprint of a card's files, so an approval can be tied to the exact files that were approved. Any change to
 * any file in the card's folder or its subfolders - a new line of JavaScript, a renamed style - makes a new
 * fingerprint, and the card is asked about again. Files are fed in sorted by their path inside the folder, each as
 * its path, a separator, its bytes and a separator, so the order of the folder listing cannot change the result.
 * The bytes are read in small pieces, so a large image or font is never held in memory.
 */
public final class CardFingerprint {
    private final MessageDigest digest;
    private final byte[] buf = new byte[4096];

    public CardFingerprint() {
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Add one file by its path inside the card's folder, such as {@code js/app.js}. Feed files in sorted path order
     * for the same card to give the same fingerprint.
     */
    public CardFingerprint add(String path, InputStream data) throws IOException {
        digest.update(path.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
        for (int n; (n = data.read(buf)) > 0; ) digest.update(buf, 0, n);
        digest.update((byte) 0);
        return this;
    }

    /** The fingerprint as 64 lower-case hex digits, once every file has been added. */
    public String digest() {
        byte[] d = digest.digest();
        StringBuilder out = new StringBuilder(d.length * 2);
        for (byte b : d) out.append(Character.forDigit((b >> 4) & 0xf, 16)).append(Character.forDigit(b & 0xf, 16));
        return out.toString();
    }
}
