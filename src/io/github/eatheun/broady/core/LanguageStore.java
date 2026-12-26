package io.github.eatheun.broady.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The downloaded languages, a file for each in Broady's private storage. Only the very file the app names by its SHA-256
 * is kept, with that hash in front of it, so one that is damaged later is found out when it is read, also by a newer
 * Broady that names another. Pure, with no Android, so it is tested without a device. Nothing downloads a file yet.
 *
 * <p>A language file, {@code languages/<language>.properties} in the repository, has a line for each text: its name, an
 * equals sign and the text, with \n for a line break in it. {@link Texts} shows what is read here.
 */
final class LanguageStore {
    /** The largest language file there is (ci/check_strings.py). */
    static final int MAX_BYTES = 128 << 10;

    private LanguageStore() { }

    /**
     * Download a language and keep it in {@code dir}. Off the main thread: Android refuses a download on it. Gives null
     * when it is kept, else why not, in words that never hold the address, so they may go to the log. A copy that was
     * kept before stays until the new one is whole.
     */
    static String get(File dir, String language, String address, String sha256) {
        try {
            if (!address.startsWith("https://")) return "not https";
            save(dir, language, sha256, Fetch.get(address, "Broady", Fetch.TOTAL_MS, MAX_BYTES));
            return null;
        } catch (Exception e) {
            return e instanceof Fetch.Failed ? e.getMessage() : e.getClass().getSimpleName();
        }
    }

    /** Written whole under another name and synced, then renamed, so a crash or a power cut leaves no half file. */
    static synchronized void save(File dir, String language, String sha256, byte[] file)
            throws IOException, GeneralSecurityException {
        byte[] hash = hash(file);
        if (!new BigInteger(1, hash).equals(new BigInteger(sha256, 16))) throw new Fetch.Failed("another file", 0, 0);
        File part = new File(dir, language + ".part");
        dir.mkdirs();
        try {
            try (FileOutputStream out = new FileOutputStream(part)) {
                out.write(hash);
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
            byte[] all = Fetch.read(new FileInputStream(new File(dir, language)), -1, 32 + MAX_BYTES,
                    System.nanoTime() + Fetch.TOTAL_MS * 1_000_000L);
            byte[] file = Arrays.copyOfRange(all, 32, all.length);
            return Arrays.equals(hash(file), Arrays.copyOf(all, 32)) ? file : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] hash(byte[] file) throws GeneralSecurityException {
        return MessageDigest.getInstance("SHA-256").digest(file);
    }

    /**
     * The file's text for each of {@code names}, or null where the one in {@code english} is to be shown: the file has
     * none, or one with other placeholders, which could not be filled in.
     */
    static String[] texts(byte[] file, String[] names, String[] english) {
        String all = "\n" + new String(file, StandardCharsets.UTF_8) + "\n";
        String[] texts = new String[names.length];
        for (int i = 0; i < names.length; i++) {
            String name = "\n" + names[i] + "=";
            int at = all.indexOf(name);
            if (at < 0) continue;
            at += name.length();
            String s = all.substring(at, all.indexOf('\n', at)).replace("\\n", "\n");
            if (!s.isEmpty() && places(s).equals(places(english[i]))) texts[i] = s;
        }
        return texts;
    }

    /** Each % in a text with what follows it, in one order. ci/check_strings.py has the same rule: what passes, shows. */
    private static List<String> places(String s) {
        List<String> all = new ArrayList<>();
        for (Matcher m = Pattern.compile("(?s)%[0-9$]*.?").matcher(s); m.find(); ) all.add(m.group());
        Collections.sort(all);
        return all;
    }
}
