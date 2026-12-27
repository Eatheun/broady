package io.github.eatheun.broady.core;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;

/** Lists of languages signed with a key that is made for one test and never leaves the memory. */
final class SignedLists {
    static final String COMMIT = "0123456789abcdef0123456789abcdef01234567";

    private final KeyPair pair;
    /** The public half, as the app has it. */
    final String key;
    /** The commit the next lists name. */
    String commit = COMMIT;

    SignedLists() throws GeneralSecurityException {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        pair = g.generateKeyPair();
        key = new BigInteger(1, pair.getPublic().getEncoded()).toString(16);
    }

    /** A list of these languages: a tag and what its file holds, by turns. */
    byte[] list(int number, String... languages) throws Exception {
        StringBuilder text = new StringBuilder(number + "\n" + commit + "\n");
        for (int i = 0; i < languages.length; i += 2) {
            text.append(languages[i]).append("\tName of ").append(languages[i]).append('\t').append(hash(languages[i + 1])).append('\n');
        }
        return sign(text.toString());
    }

    byte[] sign(String text) throws Exception {
        return sign(text.getBytes(StandardCharsets.UTF_8));
    }

    byte[] sign(byte[] text) throws Exception {
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initSign(pair.getPrivate());
        s.update(text);
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write((new BigInteger(1, s.sign()).toString(16) + "\n").getBytes(StandardCharsets.US_ASCII));
        file.write(text);
        return file.toByteArray();
    }

    static String hash(String file) throws GeneralSecurityException {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(file.getBytes(StandardCharsets.UTF_8));
        return String.format("%064x", new BigInteger(1, hash));
    }
}
