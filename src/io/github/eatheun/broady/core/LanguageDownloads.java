package io.github.eatheun.broady.core;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

/**
 * Which languages there are to download, and when. The newest list, the one that came with this version of Broady or one
 * fetched since, says which there are, and a language that is not kept yet takes the file it names. One that is kept
 * stays as it is until a version of Broady comes with another file for it, and then takes the file of that version's own
 * list, never one that only a fetched list names.
 *
 * <p>Everything here reads or writes files or uses the network, so none of it may run on the main thread. Each download
 * is tried once; {@link LanguageShelf} says when. Pure, with no Android, so it is tested without a device.
 */
final class LanguageDownloads {
    /** The public half of the key the lists are signed with (X.509, in hex). ci/language_list.py reads it here too. */
    static final String KEY = "3059301306072a8648ce3d020106082a8648ce3d03010703420004d4f42c4f0b4c5952d77ef3095a696b2d121fd9410fae1b48f212e3ffe24ec083d77e584d34d36ea7d037d38410e102ea5389bc892f06e37ffe34246b3eab6e3e";
    /** The files of the project: a commit or a branch comes next, then the path of a file. */
    private static final String PROJECT = "https://raw.githubusercontent.com/Eatheun/broady/";
    /** The name the newest list is kept under, which no language can have ({@link LanguageList}). */
    private static final String LIST = "list";

    private final File dir;
    private final String project, key;
    /** The list of this version of Broady, and the newest one there is. */
    private final LanguageList own;
    private volatile LanguageList newest;

    /** {@code dir} is where the languages are kept, and {@code own} the list that came with this version of Broady. */
    LanguageDownloads(File dir, String own) throws IOException, GeneralSecurityException {
        this(dir, own, PROJECT, KEY);
    }

    LanguageDownloads(File dir, String own, String project, String key) throws IOException, GeneralSecurityException {
        this.dir = dir;
        this.project = project;
        this.key = key;
        this.own = newest = LanguageList.of(own.getBytes(StandardCharsets.UTF_8), key);
        byte[] kept = LanguageStore.kept(dir, LIST, LanguageList.MAX_BYTES);
        if (kept == null) return;
        try {
            LanguageList l = LanguageList.of(kept, key);
            if (l.number > this.own.number) newest = l;
        } catch (IOException | GeneralSecurityException e) {
            // Signed with a key this version of Broady no longer takes: its own list is the newest.
        }
    }

    LanguageList list() {
        return newest;
    }

    /** Ask the project for its list and keep it when it is newer. Gives null, or why there is none, as {@link #get}. */
    String fetch() {
        try {
            take(LanguageStore.fetch(project + "main/languages.list", LanguageList.MAX_BYTES));
            return null;
        } catch (Exception e) {
            return LanguageStore.why(e);
        }
    }

    private synchronized void take(byte[] file) throws IOException, GeneralSecurityException {
        LanguageList l = LanguageList.of(file, key);
        if (l.number < newest.number) throw new Fetch.Failed("an older list", 0, 0);
        if (l.number == newest.number) return;
        LanguageStore.keep(dir, LIST, file);
        newest = l;
    }

    /** Whether there is a file to download for this language. False for one that is not in the newest list. */
    boolean due(String tag) {
        return source(newest, tag) != null;
    }

    /** Download this language if it is {@link #due}, and keep it. Gives null, or why it failed, as {@link LanguageStore#get}. */
    String get(String tag) {
        LanguageList list = newest;
        if (!list.languages.containsKey(tag)) return "not in the list";
        LanguageList from = source(list, tag);
        if (from == null) return null;
        return LanguageStore.get(dir, from.languages.get(tag), from.number,
                project + from.commit + "/languages/" + tag + ".properties");
    }

    /** Keep the file of a language that this version of Broady brings along, checked as one that is downloaded. */
    String bring(String tag, byte[] file) {
        try {
            LanguageStore.save(dir, own.languages.get(tag), own.number, file);
            return null;
        } catch (Exception e) {
            return LanguageStore.why(e);
        }
    }

    /**
     * The list whose file for this language is to be downloaded, or null when none is. A language that is not kept takes
     * the file of {@code list}, the newest one. One that is kept takes only the file this version of Broady came with, if
     * that is another from a newer list, and not when {@code list} went back to the kept file or left the language out.
     */
    private LanguageList source(LanguageList list, String tag) {
        LanguageList.Language now = list.languages.get(tag), brought = own.languages.get(tag);
        if (now == null) return null;
        LanguageStore.Kept kept = LanguageStore.read(dir, tag);
        if (kept == null) return list;
        return brought != null && kept.number < own.number && !brought.sha256.equals(kept.sha256)
                && !now.sha256.equals(kept.sha256) ? own : null;
    }
}
