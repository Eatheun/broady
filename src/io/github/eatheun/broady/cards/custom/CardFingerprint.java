package io.github.eatheun.broady.cards.custom;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * A fingerprint of a card's files, so an approval can be tied to the exact files that were approved. Any change to
 * any file in the card's folder - a new line of JavaScript, a renamed style - makes a new fingerprint, and the
 * card is asked about again. Files are fed in sorted by name, each as its name, a separator, its bytes and a
 * separator, so the order of the folder listing cannot change the result.
 */
public final class CardFingerprint {
    private final MessageDigest digest;

    public CardFingerprint() {
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Add one file. Feed files in sorted name order for the same card to give the same fingerprint. */
    public CardFingerprint add(String name, byte[] data) {
        digest.update(name.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
        if (data != null) digest.update(data);
        digest.update((byte) 0);
        return this;
    }

    /** The fingerprint as lower-case hex, once every file has been added. */
    public String digest() {
        byte[] d = digest.digest();
        StringBuilder out = new StringBuilder(d.length * 2);
        for (byte b : d) out.append(String.format("%02x", b & 0xff));
        return out.toString();
    }

    /** The fingerprint of one file, for tests and small cases. */
    public static String of(String name, byte[] data) {
        return new CardFingerprint().add(name, data).digest();
    }
}
