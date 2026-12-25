package io.github.eatheun.broady.cards.custom;

import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import io.github.eatheun.broady.ui.TextFile;

/**
 * A card's files, from the folder the user edits to the copy that is shown. A new version is first copied into
 * Broady's private storage, and the copy is fingerprinted and checked; only a copy that passes becomes the
 * snapshot the card is served from. So what runs is always exactly the files that were checked and that an
 * approval names, whatever happens to the user's folder afterwards: a broken edit leaves the last working snapshot
 * on the dash. The snapshot is on disk, so it costs no memory and is still there after a restart. A power cut can damage
 * it there, so its own fingerprint is made again each time before it is used, and one that differs is replaced.
 *
 * <p>Home waits while a card's files are read, so a folder over {@link #MAX_FOLDER} is refused without reading it.
 *
 * <p>Each card has one folder of snapshots, {@code <snapshots>/<id>/}, holding the current snapshot under its own
 * fingerprint, so the name and the files can never disagree. A version whose page stopped responding is marked
 * there too, and is not shown again until the card's files change. Nothing here touches Android, so the whole
 * sequence is a unit test.
 */
public final class CardStore {
    /** A version of a card that passed the check: its card.json, the snapshot it is served from, and the
     *  fingerprint of exactly those files. */
    public static final class Loaded {
        public final CardFile card;
        public final File dir;
        public final String fingerprint;

        Loaded(CardFile card, File dir, String fingerprint) {
            this.card = card;
            this.dir = dir;
            this.fingerprint = fingerprint;
        }
    }

    /** What {@link #load} found. */
    public static final class Result {
        /** The version to show: the new one, the last working one when the new one is broken, or null - also when
         *  that version stopped responding, see {@link #hung}. */
        public final Loaded loaded;
        /** The file that is broken, by its path inside the card's folder, {@link CardStore#FOLDER} when the folder as a whole
         *  is too big or could not be copied, or null when nothing is. */
        public final String brokenFile;
        /** The 1-based line {@link #brokenFile} breaks on, or 0 when it is missing or could not be read. */
        public final int brokenLine;
        /** The limit in bytes that {@link #brokenFile} is over, or 0 when its size is not what is wrong. */
        public final int limit;
        /** Keys the new card.json has that the schema does not know. */
        public final List<String> unknownKeys;
        /** Whether the version that would be shown stopped responding before, so it is kept off until the card's
         *  files change. */
        public final boolean hung;

        Result(Loaded loaded, String brokenFile, int brokenLine, int limit, List<String> unknownKeys, boolean hung) {
            this.loaded = loaded;
            this.brokenFile = brokenFile;
            this.brokenLine = brokenLine;
            this.limit = limit;
            this.unknownKeys = unknownKeys;
            this.hung = hung;
        }
    }

    /**
     * The most bytes of a card: of all the files in its folder, of its index.html and of each script or style sheet it
     * loads, which are checked as text in memory, and of its card.json.
     */
    static final int MAX_FOLDER = 5 << 20, MAX_TEXT = 1 << 20, MAX_MANIFEST = 64 << 10;

    /** The name {@link Result#brokenFile} has when the card's folder as a whole is too big or could not be copied. */
    public static final String FOLDER = ".";
    /** The file every card starts from, at the top of its folder. */
    public static final String ENTRY = "index.html";
    /** The folder a new version is copied into while it is checked. Not a fingerprint, so never shown. */
    private static final String NEXT = "next";
    /** The file naming the fingerprint of a version that stopped responding. Not a fingerprint, so never shown. */
    private static final String HUNG = "hung";

    private final File snapshots;

    /** A store that keeps its snapshots under {@code snapshots}, a folder only Broady can write to. */
    public CardStore(File snapshots) {
        this.snapshots = snapshots;
    }

    /**
     * The version of card {@code id} to show, from the user's folder {@code live}. When the files there are the
     * snapshot's, the snapshot is used as it is. Otherwise they are copied, and the copy is checked: a copy that
     * passes replaces the snapshot, and a broken one is thrown away and the last working snapshot stays. A snapshot that
     * is no longer the files its name says is made again the same way, and is never returned. A version
     * {@link #markHung marked} as stopped is not returned.
     */
    public Result load(String id, File live) {
        Result r = pick(id, live);
        if (r.loaded == null || !r.loaded.fingerprint.equals(hung(new File(snapshots, id))))
            return r;
        return new Result(null, r.brokenFile, r.brokenLine, r.limit, r.unknownKeys, true);
    }

    /** The fingerprint of the version in {@code home} that stopped responding, or null when none did. */
    private static String hung(File home) {
        return readText(new File(home, HUNG), MAX_MANIFEST);
    }

    /** Delete what is kept of every card that has no folder in {@code live}, the folder with the user's cards. */
    public void dropRemoved(File live) {
        File[] kept = snapshots.listFiles();
        if (kept != null) for (File home : kept) if (!new File(live, home.getName()).isDirectory()) delete(home);
    }

    /** Keep this version of a card off the dash until its files change: its page stopped responding. */
    public void markHung(Loaded loaded) {
        File home = new File(snapshots, loaded.card.id);
        OutputStream out = null;
        try {
            out = new FileOutputStream(new File(home, HUNG));
            out.write(loaded.fingerprint.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException ignored) {
        } finally {
            close(out);
        }
    }

    private Result pick(String id, File live) {
        List<String> none = Collections.emptyList();
        if (!live.isDirectory()) return new Result(null, null, 0, 0, none, false);
        File home = new File(snapshots, id);
        File current = current(home);
        if (size(live) > MAX_FOLDER) return new Result(read(id, current), FOLDER, 0, MAX_FOLDER, none, false);
        String fingerprint = fingerprint(live);
        if (current != null && current.getName().equals(fingerprint)) {
            Loaded same = read(id, current);
            if (same != null) return new Result(same, null, 0, 0, none, false);
        }
        File next = new File(home, NEXT);
        delete(next);
        String unreadable = copy(live, next, "");
        String fresh = unreadable == null ? fingerprint(next) : null;
        if (fresh == null) {
            delete(next);
            return new Result(read(id, current), unreadable == null ? FOLDER : unreadable, 0, 0, none, false);
        }
        Check check = check(id, next);
        if (check.card == null) {
            delete(next);
            return new Result(read(id, current), check.file, check.line, check.limit, check.unknownKeys, false);
        }
        // A folder of this name is there only when it was damaged, or it would have been used above.
        File snapshot = new File(home, fresh);
        // On disk before the snapshot takes the place of the last one, so a power cut leaves one of them whole.
        boolean synced = sync(next);
        if (synced) delete(snapshot);
        if (!synced || !next.renameTo(snapshot)) {
            delete(next);
            return new Result(read(id, current), FOLDER, 0, 0, check.unknownKeys, false);
        }
        snapshot.setLastModified(System.currentTimeMillis());
        boolean stopped = fresh.equals(hung(home));
        File[] all = home.listFiles();
        if (all != null) for (File f : all) {
            if (!f.equals(snapshot) && !(stopped && f.getName().equals(HUNG))) delete(f);
        }
        return new Result(new Loaded(check.card, snapshot, fresh), null, 0, 0, check.unknownKeys, false);
    }

    /** The bytes of every file in {@code dir} and its subfolders. */
    private static long size(File dir) {
        long sum = 0;
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) sum += f.isDirectory() ? size(f) : f.length();
        return sum;
    }

    /**
     * A fingerprint of every file in {@code dir} and its subfolders, by path inside {@code dir}, or null when a file
     * cannot be read.
     */
    public static String fingerprint(File dir) {
        List<String> paths = new ArrayList<String>();
        list(dir, "", paths);
        Collections.sort(paths);
        CardFingerprint fp = new CardFingerprint();
        for (String path : paths) {
            InputStream in = null;
            try {
                in = new FileInputStream(new File(dir, path));
                fp.add(path, in);
            } catch (IOException | RuntimeException e) {
                return null;
            } finally {
                close(in);
            }
        }
        return fp.digest();
    }

    private static void list(File dir, String prefix, List<String> out) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) list(f, prefix + f.getName() + "/", out);
            else if (f.isFile()) out.add(prefix + f.getName());
        }
    }

    /** The newest snapshot in {@code home}, or null when there is none. */
    private static File current(File home) {
        File[] all = home.listFiles();
        File best = null;
        if (all != null) for (File f : all) {
            if (f.isDirectory() && isFingerprint(f.getName()) && (best == null || f.lastModified() > best.lastModified()))
                best = f;
        }
        return best;
    }

    private static boolean isFingerprint(String name) {
        if (name.length() != 64) return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(c >= '0' && c <= '9' || c >= 'a' && c <= 'f')) return false;
        }
        return true;
    }

    /**
     * A snapshot that passed the check before, or null when there is none. One that is not the files its name says, or
     * that is from before there was a limit and over it, can never be used again, so it is deleted.
     */
    private static Loaded read(String id, File snapshot) {
        if (snapshot == null) return null;
        if (size(snapshot) > MAX_FOLDER || !snapshot.getName().equals(fingerprint(snapshot))) {
            delete(snapshot);
            return null;
        }
        CardFile card = CardFile.parse(readText(new File(snapshot, "card.json"), MAX_MANIFEST));
        return card == null || !card.id.equals(id) ? null : new Loaded(card, snapshot, snapshot.getName());
    }

    /** The outcome of checking a copy: its card.json, or the broken file and line, or the limit the file is over. */
    private static final class Check {
        final CardFile card;
        final String file;
        final int line, limit;
        final List<String> unknownKeys;

        Check(CardFile card, String file, int line, int limit, List<String> unknownKeys) {
            this.card = card;
            this.file = file;
            this.line = line;
            this.limit = limit;
            this.unknownKeys = unknownKeys;
        }
    }

    /**
     * Check a card's files: card.json must read and name the folder's own id, and {@link #ENTRY} and every local
     * script and style sheet it loads must exist and balance. A file it loads that is missing is reported at the line
     * of {@link #ENTRY} that names it.
     */
    private static Check check(String id, File dir) {
        File file = new File(dir, "card.json");
        List<String> none = Collections.emptyList();
        if (file.length() > MAX_MANIFEST) return new Check(null, "card.json", 0, MAX_MANIFEST, none);
        String manifest = readText(file, MAX_MANIFEST);
        if (manifest == null) return new Check(null, "card.json", 0, 0, none);
        CardFile.Attempt attempt = CardFile.parseDetailed(manifest);
        List<String> unknown = attempt.unknownKeys;
        if (attempt.card == null) return new Check(null, "card.json", attempt.errorLine, 0, unknown);
        if (!attempt.card.id.equals(id))
            return new Check(null, "card.json", CardFile.lineOf(manifest, "id"), 0, unknown);
        file = new File(dir, ENTRY);
        if (file.length() > MAX_TEXT) return new Check(null, ENTRY, 0, MAX_TEXT, unknown);
        String html = readText(file, MAX_TEXT);
        if (html == null) return new Check(null, ENTRY, 1, 0, unknown);
        int bad = CardCheck.checkHtml(html);
        if (bad != 0) return new Check(null, ENTRY, bad, 0, unknown);
        for (Map.Entry<String, Integer> ref : CardCheck.localRefs(html).entrySet()) {
            file = new File(dir, ref.getKey());
            if (file.length() > MAX_TEXT) return new Check(null, ref.getKey(), 0, MAX_TEXT, unknown);
            String text = readText(file, MAX_TEXT);
            if (text == null) return new Check(null, ENTRY, ref.getValue(), 0, unknown);
            int line = CardCheck.checkFile(ref.getKey(), text);
            if (line != 0) return new Check(null, ref.getKey(), line, 0, unknown);
        }
        return new Check(attempt.card, null, 0, 0, unknown);
    }

    /** Copy every file of {@code from} into {@code to}; the path of the first file that could not be, or null. */
    private static String copy(File from, File to, String prefix) {
        if (!to.isDirectory() && !to.mkdirs()) return prefix.isEmpty() ? FOLDER : prefix;
        File[] files = from.listFiles();
        if (files == null) return prefix.isEmpty() ? FOLDER : prefix;
        for (File f : files) {
            String path = prefix + f.getName();
            if (f.isDirectory()) {
                String failed = copy(f, new File(to, f.getName()), path + "/");
                if (failed != null) return failed;
            } else if (f.isFile() && !copyFile(f, new File(to, f.getName()))) {
                return path;
            }
        }
        return null;
    }

    private static boolean copyFile(File from, File to) {
        InputStream in = null;
        OutputStream out = null;
        try {
            in = new FileInputStream(from);
            out = new FileOutputStream(to);
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        } finally {
            close(in);
            close(out);
        }
    }

    /** Write every file in {@code dir} and its subfolders through to the disk; false when one could not be. */
    private static boolean sync(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return false;
        for (File f : files) if (!(f.isDirectory() ? sync(f) : syncFile(f))) return false;
        return true;
    }

    private static boolean syncFile(File f) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(f, true);
            out.getFD().sync();
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        } finally {
            close(out);
        }
    }

    private static void delete(File f) {
        File[] children = f.isDirectory() ? f.listFiles() : null;
        if (children != null) for (File child : children) delete(child);
        f.delete();
    }

    /** The whole file as text, or null when it is missing, cannot be read or is over {@code max} bytes. */
    static String readText(File f, int max) {
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            return TextFile.read(in, max);
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            close(in);
        }
    }

    private static void close(Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (IOException ignored) { }
    }
}
