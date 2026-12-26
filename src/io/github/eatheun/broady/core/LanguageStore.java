package io.github.eatheun.broady.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * The downloaded languages, a file for each in Broady's private storage. Only the very file the app names by its SHA-256
 * is kept, with that hash in front of it, so one that is damaged later is found out when it is read, also by a newer
 * Broady that names another. Pure, with no Android, so it is tested without a device. Nothing calls it yet.
 */
final class LanguageStore {
    /** The largest language file there is (ci/check_strings.py). */
    static final int MAX_BYTES = 128 << 10;
    /** The longest wait for the server to connect or send more, in milliseconds; {@link Fetch#TOTAL_MS} is for it all. */
    private static final int WAIT_MS = 10_000;
    /** The length of a SHA-256 in hexadecimal digits. */
    private static final int HASH = 64;

    private LanguageStore() { }

    /**
     * Download a language on a thread of its own and keep it in {@code dir}. Then {@code done} is told on that thread:
     * null when it is kept, else why not, in words that never hold the address, so they may go to the log. A copy that
     * was kept before stays until the new one is whole.
     */
    static void get(File dir, String language, String address, String sha256, Consumer<String> done) {
        new Thread(() -> {
            String why = null;
            try {
                if (!address.startsWith("https://")) throw new Fetch.Failed("not https", 0, 0);
                save(dir, language, sha256, Fetch.get(address, "Broady", WAIT_MS, MAX_BYTES));
            } catch (Fetch.Failed e) {
                why = e.getMessage();
            } catch (IOException | RuntimeException e) {
                why = e.getClass().getSimpleName();
            }
            done.accept(why);
        }, "language").start();
    }

    /** Written whole under another name and synced, then renamed, so a crash or a power cut leaves no half file. */
    static synchronized void save(File dir, String language, String sha256, byte[] file) throws IOException {
        if (!hash(file).equals(sha256)) throw new Fetch.Failed("not the file this Broady names", 0, 0);
        File part = new File(dir, language + ".part");
        dir.mkdirs();
        try {
            try (FileOutputStream out = new FileOutputStream(part)) {
                out.write(sha256.getBytes(StandardCharsets.US_ASCII));
                out.write(file);
                out.getFD().sync();
            }
            if (!part.renameTo(new File(dir, language))) throw new Fetch.Failed("not saved", 0, 0);
        } finally {
            part.delete();
        }
    }

    /** The language file kept in {@code dir}, or null when there is none or it is damaged. Off the main thread. */
    static byte[] read(File dir, String language) {
        try {
            File kept = new File(dir, language);
            byte[] all = Fetch.read(new FileInputStream(kept), kept.length(), HASH + MAX_BYTES,
                    System.nanoTime() + Fetch.TOTAL_MS * 1_000_000L);
            if (all.length < HASH) return null;
            byte[] file = Arrays.copyOfRange(all, HASH, all.length);
            return hash(file).equals(new String(all, 0, HASH, StandardCharsets.US_ASCII)) ? file : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** The SHA-256 in lower-case hexadecimal digits. */
    private static String hash(byte[] file) {
        try {
            return String.format("%064x", new BigInteger(1, MessageDigest.getInstance("SHA-256").digest(file)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
