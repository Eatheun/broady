package io.github.eatheun.broady.cards.custom;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Advanced;
import io.github.eatheun.broady.core.Prefs;
import io.github.eatheun.broady.core.Texts;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Ui;
import io.github.eatheun.broady.units.LocalAdb;

/**
 * The custom cards in Broady's own folder: {@code Android/data/io.github.eatheun.broady/files/cards/<id>/}, one
 * folder per card with a {@code card.json} and its {@code index.html}. This class is the only place that reads those
 * folders. {@link CardStore} checks a new version before it is shown and serves the card from a private snapshot of
 * the last version that passed - a broken {@code card.json}, {@code index.html} or referenced script keeps the last
 * working version on the dash and says which line is wrong - and this class keeps the approvals, tied to the
 * fingerprint of the files that were approved, plus the recovery and developer-mode state.
 *
 * <p>Nothing here loads a web view. {@code HomeScreen} asks {@link #load} for a checked card and only then creates a
 * {@link CustomCard}, so a layout without a {@code custom:} card costs nothing, and while the Advanced switch in
 * Settings is off no card is read, watched or shown, whatever the layout names. Developer mode is a process-wide flag
 * that is never saved, so it is off again at every start.
 */
public final class CustomCards {
    private static final String TAG = "Broady";
    /** Shared preferences for approvals and recovery, one file per area like the rest of the app. */
    public static final String PREFS = "cards";

    /** Developer mode: approvals are skipped while editing. In memory only, so it turns itself off at restart. */
    private static volatile boolean developerMode;
    /** Unknown {@code card.json} keys already logged, so a file is reported once per process. */
    private static final Set<String> loggedUnknown = new HashSet<String>();
    /** The broken file and line, or the file or folder over its limit, last shown for each card, so a hot reload does
     *  not toast on every pass. Cleared when the card loads clean, so the same break made again is told again. */
    private static final Map<String, String> shownBroken = new HashMap<String, String>();
    /** What a file change should do: HomeActivity rebuilds Home. Null when there is no activity. */
    public static Runnable hotReload;

    private CustomCards() { }

    public static boolean developerMode() {
        return developerMode;
    }

    public static void setDeveloperMode(boolean on) {
        developerMode = on;
        Log.i(TAG, "developer mode " + (on ? "on (this run only)" : "off"));
    }

    /** Broady's own folder on the unit, where a user puts their own files; null when there is none. */
    private static File ownDir(Context c) {
        try {
            return c.getExternalFilesDir(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Whether shared storage, where Broady's own folder is, is mounted: before that no file of the user's is seen. */
    public static boolean storageMounted() {
        return Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState());
    }

    /** The folder custom cards live in, or null when Broady has no external folder. */
    public static File cardsRoot(Context c) {
        File d = ownDir(c);
        return d == null ? null : new File(d, "cards");
    }

    private static SharedPreferences prefs(Context c) {
        return Prefs.get(c, PREFS);
    }

    /** The checked snapshots, in Broady's private storage. */
    private static CardStore store(Context c) {
        return new CardStore(new File(c.getFilesDir(), "card-snapshots"));
    }

    // ---------- recovery ----------

    /** Whether recovery mode is on: all custom files off until the user turns them back on from Settings. */
    public static boolean recoveryOn(Context c) {
        return prefs(c).getBoolean("recovery", false);
    }

    /**
     * Switch recovery mode, and forget the look read so far, so the next build reads it for the new mode. The
     * in-memory value changes at once, so a read right after sees it; the write to disk is queued by
     * {@code SharedPreferences}, so this does not block the main thread.
     */
    public static void setRecovery(Context c, boolean on) {
        prefs(c).edit().putBoolean("recovery", on).apply();
        Look.reload();
        if (on) Log.w(TAG, "recovery mode on: all custom files are off");
    }

    /** The recent crashes, as {@link Recovery#atCrash} saves them. */
    private static final String CRASHES = "crashes";
    /** Whether this process already marks its crashes, so a second activity does not wrap the handler again. */
    private static boolean markingCrashes;

    /**
     * Start marking crashes, settle where the Advanced switch starts the first time there is one, and enter recovery
     * mode when Broady has crashed again and again. Called before the first build, so a crashing custom file
     * cannot lock the user out of the dash, and again when shared storage came only after it or is back after it went.
     * Only a crash counts, or a run that died while a custom card was loading ({@link Recovery#atLeftover}): any other
     * run, however short, leaves nothing behind, so short trips and Android closing Broady for memory never turn the
     * custom files off.
     */
    public static void startup(Context c) {
        // Only the first start in a process finds a mark left behind; after that it is of a card loading now.
        String mark = markCrashes(c) ? CardStore.readText(markFile(c), CardStore.MAX_MANIFEST) : null;
        SharedPreferences p = prefs(c);
        settleAdvanced(c, p);
        long now = System.currentTimeMillis();
        String saved = p.getString(CRASHES, ""), crashes = saved;
        if (mark != null) {
            crashes = Recovery.atLeftover(saved, mark, bootCount(c), now);
            Log.w(TAG, "the last run ended while a custom card was loading; "
                    + (crashes.equals(saved) ? "not a crash of its own" : "marked as a crash") + "; recent crashes: " + crashes);
        }
        Recovery.Start start = Recovery.atStart(crashes, now);
        if (start.recovery) setRecovery(c, true);
        SharedPreferences.Editor e = p.edit().putString(CRASHES, start.saved);
        if (mark == null) e.apply();
        else {
            // On disk before the mark goes, so a crash right after this cannot lose it.
            e.commit();
            markFile(c).delete();
        }
    }

    /**
     * The first start with the Advanced switch: save where it starts ({@link Advanced#startsOn}). Every earlier start
     * saved something in {@code p} or in the {@code ui} preferences, so both are empty only after a fresh install. This
     * must come before this start saves anything there. When the card folders would decide it and shared storage is not
     * mounted, nothing is saved, so it is settled the next time.
     */
    private static void settleAdvanced(Context c, SharedPreferences p) {
        SharedPreferences ui = Ui.prefs(c);
        if (ui.contains("advanced")) return;
        boolean approvals = false;
        for (String key : p.getAll().keySet()) if (key.startsWith("appr:")) approvals = true;
        boolean ranBefore = !p.getAll().isEmpty() || !ui.getAll().isEmpty();
        if (ranBefore && !approvals && !storageMounted()) return;
        File root = cardsRoot(c);
        File[] folders = root == null ? null : root.listFiles(File::isDirectory);
        boolean on = Advanced.startsOn(ranBefore, folders != null && folders.length > 0, approvals);
        Ui.setAdvanced(c, on);
        Log.i(TAG, "Advanced starts " + (on ? "on: this unit already has a custom card" : "off"));
    }

    /**
     * Mark every uncaught exception as a crash, on disk before the process ends, then hand it on to the handler that
     * was there before, which reports it and ends the process as usual. Once per process: true the first time.
     */
    private static synchronized boolean markCrashes(Context c) {
        if (markingCrashes) return false;
        markingCrashes = true;
        Context app = c.getApplicationContext();
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            try {
                crashed(app);
            } catch (Throwable ignored) {
                // Marking the crash must never stand in the way of the crash itself.
            }
            previous.uncaughtException(thread, e);
        });
        return true;
    }

    /** Save a crash now, with the earlier ones still inside the window. */
    private static void crashed(Context c) {
        SharedPreferences p = prefs(c);
        String crashes = Recovery.atCrash(p.getString(CRASHES, ""), System.currentTimeMillis());
        p.edit().putString(CRASHES, crashes).commit();
        Log.w(TAG, "crash marked; recent crashes: " + crashes + " (" + Recovery.MAX_CRASHES
                + " turn recovery mode on)");
    }

    /** The custom cards loading now. Used on the {@link #marker} thread only. */
    private static final Recovery.Loads loads = new Recovery.Loads();
    /** Saves and removes the mark of a card that is loading, one step after another, and marks a card that stopped
     *  responding. Its thread starts with the first
     *  custom card. */
    private static final ExecutorService marker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "card-mark");
        t.setDaemon(true);
        return t;
    });

    /** Where the mark is: there only while a custom card is loading, or after a run that died then. */
    private static File markFile(Context c) {
        return new File(c.getFilesDir(), "card-loading");
    }

    /**
     * A custom card is about to load: save the mark off the main thread, then run {@code marked}, which loads the
     * page, on it. So no page can end Broady before the mark is there. Each call needs one {@link #loadEnds}.
     */
    static void loadStarts(Context c, Runnable marked) {
        Context app = c.getApplicationContext();
        marker.execute(() -> {
            saveMark(app, loads.starts(bootCount(app), System.currentTimeMillis()));
            main.post(marked);
        });
    }

    /** That card closed, or loaded and stayed up: the mark goes, unless another card is still loading. */
    static void loadEnds(Context c) {
        Context app = c.getApplicationContext();
        marker.execute(() -> saveMark(app, loads.ends()));
    }

    /** Not forced to the disk: Broady dying does not lose it, and a power cut, which may, is not a crash. */
    private static void saveMark(Context c, String mark) {
        File file = markFile(c);
        if (mark.isEmpty()) {
            file.delete();
            return;
        }
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(mark.getBytes());
        } catch (IOException e) {
            Log.w(TAG, "the mark of a loading card could not be saved", e);
        }
    }

    /** How often the unit has started, so a mark from before a reboot or a power cut is told apart; 0 if unknown. */
    private static int bootCount(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
    }

    // ---------- approvals ----------

    /** Remember an approval for this exact fingerprint of the card, with the system-command approval as asked. */
    public static void recordApproval(Context c, String id, String fingerprint, boolean systemCommands) {
        SharedPreferences.Editor e = prefs(c).edit().putString("appr:" + id, fingerprint);
        if (systemCommands) e.putString("sysappr:" + id, fingerprint);
        else e.remove("sysappr:" + id);
        e.apply();
        Log.i(TAG, "card " + id + " approved" + (systemCommands ? " with system commands" : " without system commands"));
    }

    /** The facts the guard rails decide from, gathered fresh for this card. */
    public static BridgeRules.State state(Context c, CardStore.Loaded loaded) {
        SharedPreferences p = prefs(c);
        String id = loaded.card.id;
        return BridgeRules.forVersion(loaded.card.permissions, loaded.fingerprint, p.getString("appr:" + id, ""),
                p.getString("sysappr:" + id, ""), developerMode(), debuggingOn(c), recoveryOn(c));
    }

    private static boolean debuggingOn(Context c) {
        try {
            return LocalAdb.debuggingOn(c);
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ---------- loading ----------

    /**
     * Held while the cards' files are read and copied, one card after another, off the main thread. It is not the
     * class's own lock, which the main thread takes when Home goes up or away, so that never waits for a file.
     */
    private static final Object files = new Object();

    /**
     * The checked card for {@code id}, or null when Advanced is off, which reads no file, there is no such folder,
     * recovery mode is on, the files are broken or over a limit and there is no last working version to fall back to,
     * or the version to show stopped responding. When a new version is broken or over a limit, the last working one is
     * returned and a message says which file and line is wrong, or which limit it is over. A card that loads here is
     * not yet approved: {@link CustomCard} asks, and {@link #state} decides every call from then on. It reads and copies
     * the card's files, so it runs off the main thread, before Home is built.
     */
    public static CardStore.Loaded load(Context c, String id) {
        synchronized (files) {
            return check(c, id);
        }
    }

    /**
     * Delete Broady's own copies of the cards whose folders the user removed. Only while shared storage is mounted: with
     * it away every folder looks removed. It reads no card, so it is done with Advanced off too.
     */
    public static void dropRemoved(Context c) {
        File root = cardsRoot(c);
        if (root == null || !storageMounted()) return;
        synchronized (files) {
            store(c).dropRemoved(root);
        }
    }

    private static CardStore.Loaded check(Context c, String id) {
        if (!Ui.advanced(c)) {
            Log.i(TAG, "custom card " + id + " not loaded: Advanced is off");
            return null;
        }
        if (recoveryOn(c)) {
            Log.i(TAG, "custom card " + id + " not loaded: recovery mode is on");
            return null;
        }
        File root = cardsRoot(c);
        if (root == null) return null;
        CardStore.Result r = store(c).load(id, new File(root, id));
        logUnknown(id, r.unknownKeys);
        if (r.brokenFile == null) shownBroken.remove(id);
        else {
            if (r.limit > 0) tooBig(c, id, r);
            else if (r.brokenLine == 0) Log.w(TAG, "card " + id + ": " + r.brokenFile + " is missing or could not be read");
            else broken(c, id, r.brokenFile, r.brokenLine, r.loaded != null);
            if (r.loaded != null) Log.w(TAG, "card " + id + " kept its last working version");
        }
        if (r.hung) Log.w(TAG, "card " + id + " stopped responding before; not shown until its files change");
        return r.loaded;
    }

    /** A card's page stopped responding: keep this version off the dash until its files change, and say so. The mark
     *  is written off the main thread. */
    public static void stoppedResponding(Context c, CardStore.Loaded loaded) {
        Context app = c.getApplicationContext();
        marker.execute(() -> {
            synchronized (files) {
                store(app).markHung(loaded);
            }
        });
        Toast.makeText(app, text(app, R.string.card_stopped, loaded.card.title), Toast.LENGTH_LONG).show();
    }

    /** Log each unknown {@code card.json} key once per card and per process. */
    private static void logUnknown(String id, List<String> unknownKeys) {
        for (String key : unknownKeys) if (loggedUnknown.add(id + ":" + key))
            Log.w(TAG, "card " + id + ": card.json has an unknown key '" + key + "', ignored");
    }

    /**
     * Tell the user a file is broken, once until the card loads clean or breaks elsewhere, and keep the log honest. The
     * message goes up on the main thread, whichever thread checked the card.
     */
    private static void broken(Context c, String id, String file, int line, boolean hasLastGood) {
        Log.w(TAG, "card " + id + ": " + file + " is broken at line " + line);
        tell(c, id, file + ":" + line, text(c, hasLastGood ? R.string.card_broken : R.string.card_broken_hidden,
                file, line));
    }

    /** The same for a file, or a card's whole folder, that is over its limit. */
    private static void tooBig(Context c, String id, CardStore.Result r) {
        String file = CardStore.FOLDER.equals(r.brokenFile) ? "cards/" + id : r.brokenFile;
        String limit = r.limit >= 1 << 20 ? (r.limit >> 20) + " MB" : (r.limit >> 10) + " KB";
        Log.w(TAG, "card " + id + ": " + file + " is over " + limit);
        tell(c, id, file, text(c, r.loaded != null ? R.string.card_too_big : R.string.card_too_big_hidden,
                file, limit));
    }

    /** A text for a toast: it is shown through the app's own context, which does not have {@link Texts} by itself. */
    private static String text(Context c, int id, Object... values) {
        return Texts.over(c.getResources()).getString(id, values);
    }

    private static void tell(Context c, String id, String where, String text) {
        if (where.equals(shownBroken.put(id, where))) return;
        Context app = c.getApplicationContext();
        main.post(() -> Toast.makeText(app, text, Toast.LENGTH_LONG).show());
    }

    // ---------- hot loading ----------

    private static int watchers;
    private static final Map<File, FileObserver> observers = new HashMap<File, FileObserver>();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Runnable reloadSoon = () -> {
        if (hotReload != null) hotReload.run();
    };

    /**
     * Watch the cards folder and every folder in it - or Broady's own folder while there is no cards folder yet - so
     * saving a file updates the dash without a restart. Called by Home when its layout names a custom card, whether
     * or not that card is shown, and released when that Home goes: a card whose first version is broken, whose
     * folder is missing, or that was dropped still comes back when its files are saved, and a layout without a custom
     * card watches nothing. A burst of file events - one save is several - is debounced into one {@link #hotReload},
     * which rebuilds Home, where {@link #load} checks the new version before it replaces the last working one. A
     * rebuild starts watching afresh, so a new subfolder is watched from then on. The folders are listed on a thread
     * of their own, so the Home build that calls this reads none of them.
     */
    public static synchronized void startWatching(Context c) {
        if (++watchers > 1) return;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            List<File> dirs = new ArrayList<File>();
            File root = cardsRoot(app);
            if (root != null) tree(root.isDirectory() ? root : root.getParentFile(), dirs);
            synchronized (CustomCards.class) {
                if (watchers > 0) for (File dir : dirs) watch(dir);
            }
        }, "card-watch").start();
    }

    public static synchronized void stopWatching() {
        if (--watchers > 0) return;
        for (FileObserver o : observers.values()) o.stopWatching();
        observers.clear();
    }

    /** {@code dir} and every folder in it, added to {@code into}. */
    private static void tree(File dir, List<File> into) {
        if (!dir.isDirectory()) return;
        into.add(dir);
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) if (f.isDirectory()) tree(f, into);
    }

    /** The file events that mean a card changed. */
    private static final int CHANGES = FileObserver.CREATE | FileObserver.MODIFY | FileObserver.CLOSE_WRITE
            | FileObserver.DELETE | FileObserver.MOVED_FROM | FileObserver.MOVED_TO;

    @SuppressWarnings("deprecation") // FileObserver(File) is Android 10 only; the path form works on every version
    private static void watch(File dir) {
        if (observers.containsKey(dir)) return;
        FileObserver o = new FileObserver(dir.getPath(), CHANGES) {
            @Override public void onEvent(int event, String path) {
                if ((event & CHANGES) == 0) return;
                main.removeCallbacks(reloadSoon);
                main.postDelayed(reloadSoon, 300);
            }
        };
        observers.put(dir, o);
        o.startWatching();
    }
}
