package io.github.eatheun.broady.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The downloaded languages, a file for each in Broady's private storage. Only the very file the list names by its SHA-256
 * is kept. Each file here has a hash in front, so one that is damaged later is found out when it is read. Pure, with no
 * Android, so it is tested without a device.
 *
 * <p>A language file, {@code languages/<language>.properties} in the repository, has a line for each text: its name, an
 * equals sign and the text, with \n for a line break in it. {@link Texts} shows what is read here.
 */
final class LanguageStore {
    /** The largest language file there is (ci/check_strings.py). */
    static final int MAX_BYTES = 128 << 10;

    /** A language that is kept: its file, and the number of the list that named it. */
    static final class Kept {
        final int number;
        final byte[] file;
        final String sha256;

        private Kept(ByteBuffer data) throws GeneralSecurityException {
            number = data.getInt();
            file = new byte[data.remaining()];
            data.get(file);
            sha256 = hex(hash(file));
        }
    }

    private LanguageStore() { }

    /**
     * Download a language of list {@code number} and keep it in {@code dir}. Off the main thread: Android refuses a
     * download on it. Gives null when it is kept, else why not, in words that never hold the address, so they may go to
     * the log. A copy that was kept before stays until the new one is whole.
     */
    static String get(File dir, LanguageList.Language language, int number, String address) {
        try {
            save(dir, language, number, fetch(address, MAX_BYTES));
            return null;
        } catch (Exception e) {
            return why(e);
        }
    }

    static byte[] fetch(String address, int max) throws IOException {
        if (!address.startsWith("https://")) throw new Fetch.Failed("not https", 0, 0);
        return Fetch.get(address, "Broady", Fetch.TOTAL_MS, max);
    }

    /** Why a download failed, in words that never hold the address. */
    static String why(Exception e) {
        return e instanceof Fetch.Failed ? e.getMessage() : e.getClass().getSimpleName();
    }

    static void save(File dir, LanguageList.Language language, int number, byte[] file)
            throws IOException, GeneralSecurityException {
        if (!hex(hash(file)).equals(language.sha256)) throw new Fetch.Failed("another file", 0, 0);
        keep(dir, language.tag, ByteBuffer.allocate(4 + file.length).putInt(number).put(file).array());
    }

    /**
     * Written whole under another name and synced, then renamed, so a crash or a power cut leaves no half file.
     * When it fails, a folder made for it goes again: one that is there says that something was kept before.
     */
    static synchronized void keep(File dir, String name, byte[] data) throws IOException, GeneralSecurityException {
        File part = new File(dir, name + ".part");
        boolean made = dir.mkdirs();
        try {
            try (FileOutputStream out = new FileOutputStream(part)) {
                out.write(hash(data));
                out.write(data);
                out.getFD().sync();
            }
            if (!part.renameTo(new File(dir, name))) throw new Fetch.Failed("not saved", 0, 0);
        } finally {
            part.delete();
            if (made) dir.delete();
        }
    }

    /** What {@link #keep} was given under this name, or null when there is none or it is damaged. Off the main thread. */
    static byte[] kept(File dir, String name, int max) {
        try {
            byte[] all = Fetch.read(new FileInputStream(new File(dir, name)), -1, 32 + max,
                    System.nanoTime() + Fetch.TOTAL_MS * 1_000_000L);
            byte[] data = Arrays.copyOfRange(all, 32, all.length);
            return Arrays.equals(hash(data), Arrays.copyOf(all, 32)) ? data : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** The language kept in {@code dir}, or null when there is none or it is damaged. Off the main thread. */
    static Kept read(File dir, String language) {
        byte[] data = kept(dir, language, 4 + MAX_BYTES);
        try {
            return data == null ? null : new Kept(ByteBuffer.wrap(data));
        } catch (GeneralSecurityException e) {
            return null;
        }
    }

    /** The languages that are kept, damaged ones too. Off the main thread. */
    static List<String> all(File dir) {
        List<String> tags = new ArrayList<>();
        String[] names = dir.list();
        if (names != null) for (String name : names) if (name.matches(LanguageList.TAG)) tags.add(name);
        Collections.sort(tags);
        return tags;
    }

    static synchronized void remove(File dir, String language) {
        new File(dir, language).delete();
    }

    private static String hex(byte[] hash) {
        return String.format(Locale.ROOT, "%064x", new BigInteger(1, hash));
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
