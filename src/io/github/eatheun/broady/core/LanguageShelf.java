package io.github.eatheun.broady.core;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.Executor;

/**
 * The languages there are besides those in the app: which are on this unit, which are being downloaded, which one is in
 * use and which one is waited for. The last two are saved apart: Broady stays in the language in use until the chosen one
 * is there, and a restart in the middle of a download loses neither.
 *
 * <p>All of it is used on the main thread, but for {@link #load}. What reads files is done in one row, and a download on a
 * thread of its own, so nothing waits for the network. Pure, with no Android ({@link App}), so it is tested without a
 * device.
 */
public final class LanguageShelf {
    /** What it needs of the app. */
    interface App {
        /** The saved choices: the one in use, and the one waited for or "" for none. */
        String used();

        String next();

        void save(String used, String next);

        /** The unit's own language. */
        Locale unit();

        /** Whether a language is in the app itself. */
        boolean has(String tag);

        /** Whether the unit has letters for this language. Off the main thread. */
        boolean draws(String tag, String name);

        /** The file of Indonesian that this version of Broady brings along, or null. Off the main thread. */
        byte[] brought();

        /** Which languages there are to download into this folder. Off the main thread. */
        LanguageDownloads downloads(File dir) throws Exception;

        /** Read the texts of this file, or take the app's own ones for null. Off the main thread. What it gives shows them. */
        Runnable texts(byte[] file);

        /** Whether something is still to be downloaded, so {@link LanguageShelf#again} is to be called. */
        void waits(boolean on);

        void log(String what);
    }

    /** What is told of it, on the main thread. */
    public interface Listener {
        /** Other languages are there to choose from. */
        void listed();

        /** This language has another {@link LanguageShelf#row}. */
        void changed(String tag);

        /** What was waited for is there: {@link LanguageShelf#change} changes over to it. */
        void came();

        /** Broady's texts are other ones now. */
        void changedOver();
    }

    /** Indonesian was in the app before, so this version brings its file along for whoever was in it. */
    private static final String BROUGHT = "in";
    /** A list on the screen is asked for again after an hour. */
    private static final long FRESH_NS = 3_600_000_000_000L;

    private static final class Language {
        final String tag, name;
        boolean kept, due, loading, failed;
        /** Whether it is to be tried once more if the download that is running fails. */
        boolean again;

        Language(String tag, String name) {
            this.tag = tag;
            this.name = name;
        }
    }

    /** Texts that were read and are not shown yet: the language they are of, or null for the app's own. */
    private static final class Ready {
        final String tag;
        final Runnable show;

        Ready(String tag, Runnable show) {
            this.tag = tag;
            this.show = show;
        }
    }

    private final File dir;
    private final App app;
    private final Executor files, network, main;
    /** By tag. Empty until it was read which there are ({@link #known}). */
    private final Map<String, Language> all = new TreeMap<>();
    /** Whether the unit has letters for them, for those that were on a screen to choose from. */
    private final Map<String, Boolean> lettered = new HashMap<>();
    private volatile LanguageDownloads downloads;
    private Listener listener;
    private String used = "", next = "";
    /** The language whose file is shown, or null for the app's own texts. */
    private String shown;
    private boolean loaded, known, came, looked, onScreen;
    private long lookedAt;
    /** Which change of the language is the newest: only that one counts. */
    private int turn;

    /**
     * @param dir   where the languages are kept
     * @param files does one thing after the other, and {@code network} each at once; both off the main thread
     */
    LanguageShelf(File dir, App app, Executor files, Executor network, Executor main) {
        this.dir = dir;
        this.app = app;
        this.files = files;
        this.network = network;
        this.main = main;
    }

    // ---------- at the start ----------

    /**
     * Before the first screen, off the main thread: show the texts of the language in use. One that came since, and that
     * Broady did not change over to yet, is the one in use from now on. One whose file is gone or damaged is waited for
     * like one just chosen, and until then Broady follows the unit.
     */
    synchronized void load() {
        if (loaded) return;
        loaded = true;
        used = app.used();
        next = app.next();
        bring();
        String usedBefore = used, nextBefore = next;
        if (!next.isEmpty() && there(next)) {
            used = next;
            next = "";
        } else if (!there(used)) {
            if (next.isEmpty()) next = used;
            used = "";
        }
        if (!used.equals(usedBefore) || !next.equals(nextBefore)) app.save(used, next);
        Ready texts = texts(used);
        texts.show.run();
        shown = texts.tag;
    }

    /** Whether Broady can be in this language now. */
    private boolean there(String tag) {
        return tag.isEmpty() || app.has(tag) || LanguageStore.read(dir, tag) != null;
    }

    /**
     * Whoever was in the language that was in the app before keeps it, also with no internet: chosen, or by following the
     * unit at the first start of a Broady that downloads languages, when there is no folder for them yet.
     */
    private void bring() {
        boolean followed = used.isEmpty() && !dir.exists()
                && LanguageMatch.of(app.unit(), Collections.singleton(BROUGHT)) != null;
        if (!followed && !used.equals(BROUGHT) && !next.equals(BROUGHT) || LanguageStore.read(dir, BROUGHT) != null) return;
        byte[] file = app.brought();
        if (file == null) return;
        String why = open() ? downloads.bring(BROUGHT, file) : "no list";
        if (why != null) app.log(BROUGHT + " was not taken over: " + why);
    }

    /** Read the texts for this choice. Off the main thread. */
    private Ready texts(String choice) {
        String tag = choice.isEmpty() ? LanguageMatch.of(app.unit(), LanguageStore.all(dir)) : app.has(choice) ? null : choice;
        LanguageStore.Kept kept = tag == null ? null : LanguageStore.read(dir, tag);
        return kept == null ? new Ready(null, app.texts(null)) : new Ready(tag, app.texts(kept.file));
    }

    /**
     * The first screen is up: get what is waited for, or a newer file of the language shown. With neither, it is not read
     * which languages there are before a screen needs it: to check the list, Android loads its cryptography, which stays
     * in memory. A change to a downloaded language before they were read does this again.
     */
    public void begin() {
        if (!came && next.isEmpty() && shown == null) return;
        read(() -> {
            if (came && listener != null) listener.came();
            else again();
        });
    }

    /** Read which languages there are, if that was not done yet: a screen that leads to one to choose a language on is up. */
    public void prepare() {
        if (!known) read(() -> { });
    }

    /** Look at the files and the list again, then go on on the main thread. */
    private void read(Runnable then) {
        files.execute(() -> {
            List<Language> now = new ArrayList<>();
            Map<String, LanguageList.Language> listed = open() ? downloads.list().languages : new TreeMap<>();
            for (LanguageList.Language l : listed.values()) add(now, l.tag, l.name);
            for (String tag : LanguageStore.all(dir)) if (!listed.containsKey(tag)) add(now, tag, null);
            main.execute(() -> {
                take(now);
                then.run();
            });
        });
    }

    private void add(List<Language> to, String tag, String name) {
        Locale own = Locale.forLanguageTag(tag);
        Language l = new Language(tag, name != null ? name : own.getDisplayName(own));
        if (app.has(tag)) return;
        l.kept = LanguageStore.read(dir, tag) != null;
        l.due = downloads != null && downloads.due(tag);
        to.add(l);
    }

    private void take(List<Language> now) {
        for (Language l : now) {
            Language before = all.get(l.tag);
            if (before == null) continue;
            l.loading = before.loading;
            l.failed = before.failed;
            l.again = before.again;
        }
        all.clear();
        for (Language l : now) all.put(l.tag, l);
        known = true;
        checkLetters();
        if (listener != null) listener.listed();
    }

    private boolean open() {
        try {
            if (downloads == null) downloads = app.downloads(dir);
        } catch (Exception e) {
            app.log("there is no list: " + LanguageStore.why(e));
        }
        return downloads != null;
    }

    // ---------- what there is ----------

    public void listen(Listener l) {
        listener = l;
    }

    public void leave(Listener l) {
        if (listener == l) listener = null;
    }

    /** Whether it was read which languages there are. */
    public boolean known() {
        return known;
    }

    /**
     * A screen to choose a language on is up: leave out those the unit has no letters for. To find out, Android opens its
     * largest fonts, which stay in memory, so a start does not ask. One of those that is waited for is given up.
     */
    public void onScreen() {
        onScreen = true;
        prepare();
        checkLetters();
    }

    private void checkLetters() {
        if (!onScreen) return;
        List<Language> open = new ArrayList<>();
        for (Language l : all.values()) if (!lettered.containsKey(l.tag)) open.add(l);
        if (open.isEmpty()) return;
        files.execute(() -> {
            Map<String, Boolean> found = new HashMap<>();
            for (Language l : open) found.put(l.tag, app.draws(l.tag, l.name));
            main.execute(() -> {
                lettered.putAll(found);
                if (unlettered(next)) wait("");
                if (found.containsValue(false) && listener != null) listener.listed();
            });
        });
    }

    /** Whether it was found that the unit has no letters for this language. */
    private boolean unlettered(String tag) {
        return Boolean.FALSE.equals(lettered.get(tag));
    }

    /** The languages to choose from besides those in the app. */
    private List<Language> choices() {
        List<Language> choices = new ArrayList<>();
        for (Language l : all.values()) if (!unlettered(l.tag)) choices.add(l);
        return choices;
    }

    /** The languages to choose from besides those in the app, by their own names. */
    public List<String> tags() {
        List<String> tags = new ArrayList<>();
        for (Language l : choices()) tags.add(l.tag);
        tags.sort((a, b) -> name(a).compareTo(name(b)));
        return tags;
    }

    /**
     * All languages to choose from at the first start, with those {@code inApp} by tag and name: first the one of the unit,
     * or else the first one in the app, then the rest by their own names.
     */
    public List<String> offered(Map<String, String> inApp) {
        Map<String, String> names = new TreeMap<>(inApp);
        for (Language l : choices()) names.put(l.tag, l.name);
        List<String> tags = new ArrayList<>(names.keySet());
        tags.sort((a, b) -> names.get(a).compareTo(names.get(b)));
        String first = LanguageMatch.of(app.unit(), tags);
        if (first == null) first = inApp.keySet().iterator().next();
        tags.remove(first);
        tags.add(0, first);
        return tags;
    }

    /** What a language calls itself. */
    public String name(String tag) {
        return all.get(tag).name;
    }

    /** What a list says about a language, one in the app too, or about "", which follows the unit. */
    public LanguageRow row(String tag) {
        Language l = all.get(tag);
        return l == null ? new LanguageRow(used.equals(tag))
                : new LanguageRow(l.kept, l.due, l.loading, l.failed, used.equals(tag), next.equals(tag));
    }

    /** The language to download that Broady is in when it follows the unit, or null for one in the app. */
    public String followed() {
        List<String> kept = new ArrayList<>();
        for (Language l : all.values()) if (l.kept) kept.add(l.tag);
        return LanguageMatch.of(app.unit(), kept);
    }

    /** Whether a language is in the app or on the unit, so it needs no download. */
    public boolean here(String tag) {
        Language l = all.get(tag);
        return l == null || l.kept;
    }

    /** Whether a language was ever chosen, and still is in use or waited for. */
    public boolean chosen() {
        return !used.isEmpty() || !next.isEmpty();
    }

    // ---------- what is done with it ----------

    /** Use this language, or "" to follow the unit. One that is not on the unit is downloaded first. */
    public void use(String tag) {
        Language l = all.get(tag);
        if (l == null || l.kept) {
            wait("");
            changeTo(tag);
            return;
        }
        turn++;
        wait(tag);
        if (l.loading) told(tag);
        else get(l, true);
    }

    /** Download this language, or its newer file. One that was not there yet is used once it is. */
    public void download(String tag) {
        Language l = all.get(tag);
        if (l.kept) get(l, true);
        else use(tag);
    }

    /** Take this language off the unit. Broady follows the unit when it was in it. */
    public void remove(String tag) {
        files.execute(() -> LanguageStore.remove(dir, tag));
        all.get(tag).failed = false;
        if (tag.equals(shown)) changeTo("");
        read(() -> told(tag));
    }

    /** Do not change over to the language that was chosen last: another one is about to be chosen. */
    public void waitForNone() {
        turn++;
        wait("");
    }

    /** Wait for this language, or for none, in place of the one waited for before. */
    private void wait(String tag) {
        Language before = all.get(next);
        next = tag;
        came = false;
        app.save(used, next);
        watch();
        if (before == null || before.tag.equals(tag)) return;
        before.failed = false;
        told(before.tag);
    }

    /**
     * Try again to get what is not there: the language waited for, else a newer file of the one shown. At the start, and
     * when the unit has a network or another time, as a wrong date fails every download. While it is being downloaded, it
     * is tried once more if that fails. Before the languages were read there is nothing to do: {@link #begin} reads them when
     * something is missing, and does it then.
     */
    public void again() {
        if (!known) return;
        Language l = missing();
        if (l != null && l.loading) l.again = true;
        else if (l != null) get(l, !next.isEmpty());
        // Chosen before, and no longer in any list.
        else if (!next.isEmpty() && !all.containsKey(next)) wait("");
    }

    /** What is still to be downloaded without being asked for again, or null. */
    private Language missing() {
        Language l = next.isEmpty() ? shown == null ? null : all.get(shown) : all.get(next);
        return l != null && l.due ? l : null;
    }

    private void watch() {
        app.waits(missing() != null);
    }

    /** Ask the project which languages there are, for a list that is on the screen. Without an answer it stays as it is. */
    public void look() {
        if (!known) {
            read(this::look);
            return;
        }
        onScreen();
        LanguageDownloads d = downloads;
        if (d == null || looked && System.nanoTime() - lookedAt < FRESH_NS) return;
        looked = true;
        lookedAt = System.nanoTime();
        network.execute(() -> {
            int before = d.list().number;
            String why = d.fetch();
            if (why != null) app.log("the list was not fetched: " + why);
            main.execute(() -> {
                looked = why == null;
                if (d.list().number != before) read(() -> { });
            });
        });
    }

    /** @param asked by the person, who is then told when it fails */
    private void get(Language started, boolean asked) {
        String tag = started.tag;
        started.loading = true;
        started.failed = false;
        started.again = false;
        watch();
        told(tag);
        network.execute(() -> {
            String why = downloads.get(tag);
            boolean kept = LanguageStore.read(dir, tag) != null, due = downloads.due(tag);
            if (why != null) app.log(tag + " was not downloaded: " + why);
            main.execute(() -> {
                Language l = all.get(tag);
                if (l == null) return;
                l.loading = false;
                l.kept = kept;
                l.due = due;
                if (why != null && l.again && l == missing()) {
                    get(l, asked);
                    return;
                }
                l.failed = why != null && asked;
                watch();
                told(tag);
                if (why != null || !tag.equals(next) && !tag.equals(shown)) return;
                came = true;
                if (listener != null) listener.came();
            });
        });
    }

    private void told(String tag) {
        if (listener != null) listener.changed(tag);
    }

    // ---------- changing over ----------

    /** Change over to what {@link Listener#came}, if anything did. */
    public void change() {
        if (!came) return;
        Language l = all.get(next);
        String to = l != null && l.kept ? next : used;
        if (to.equals(next)) next = "";
        changeTo(to);
    }

    /**
     * The unit is in another language now. Gives whether Broady follows it to another one, which it then changes over to.
     * Before it was read which languages there are it may, so then the files are looked at.
     */
    public boolean unitChanged() {
        boolean follows = used.isEmpty() && (!known || !Objects.equals(followed(), shown));
        if (follows) changeTo("");
        return follows;
    }

    private void changeTo(String choice) {
        came = false;
        int now = ++turn;
        files.execute(() -> {
            Ready texts = texts(choice);
            main.execute(() -> {
                if (now != turn) return;
                if (unlettered(choice) && !choice.equals(used)) {
                    wait("");
                    return;
                }
                Language l = all.get(choice);
                if (l != null && texts.tag == null) {
                    // The file is damaged: it is downloaded like one that is not there.
                    l.kept = false;
                    l.due = true;
                    use(choice);
                    return;
                }
                texts.show.run();
                shown = texts.tag;
                used = choice;
                app.save(used, next);
                watch();
                if (listener != null) listener.changedOver();
                if (!known && shown != null) begin();
            });
        });
    }
}
