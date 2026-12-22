package io.github.eatheun.broady.cards.custom;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.Look;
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
 * {@link CustomCard}, so a layout without a {@code custom:} card costs nothing. Developer mode is a process-wide flag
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
    /** The broken file and line last shown for each card, so a hot reload does not toast on every pass. Cleared when
     *  the card loads clean, so the same break made again is told again. */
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

    /** The folder custom cards live in, or null when Broady has no external folder. */
    public static File cardsRoot(Context c) {
        File d = ownDir(c);
        return d == null ? null : new File(d, "cards");
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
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
     * Switch recovery mode, and forget the look read so far, so the next build reads it for the new mode. Written to
     * disk before this returns, so a crash right after cannot lose it.
     */
    public static void setRecovery(Context c, boolean on) {
        prefs(c).edit().putBoolean("recovery", on).commit();
        Look.reload();
        if (on) Log.w(TAG, "recovery mode on: all custom files are off");
    }

    /** The recent crashes, as {@link Recovery#write} saves them. */
    private static final String CRASHES = "crashes";
    /** Whether this process already marks its crashes, so a second activity does not wrap the handler again. */
    private static boolean markingCrashes;

    /**
     * Start marking crashes, and enter recovery mode when Broady has crashed again and again. Called once, before the
     * first build, so a crashing custom file cannot lock the user out of the dash. Only a crash counts: a run that
     * ends without one, however short, leaves nothing behind, so short trips and Android closing Broady for memory
     * never turn the custom files off.
     */
    public static void startup(Context c) {
        markCrashes(c);
        SharedPreferences p = prefs(c);
        // The short-run record kept before crashes were counted; nothing reads it now.
        if (p.contains("starts")) p.edit().remove("starts").apply();
        if (Recovery.shouldEnter(Recovery.read(p.getString(CRASHES, "")), System.currentTimeMillis())) {
            setRecovery(c, true);
            p.edit().remove(CRASHES).commit();
        }
    }

    /**
     * Mark every uncaught exception as a crash, on disk before the process ends, then hand it on to the handler that
     * was there before, which reports it and ends the process as usual. Once per process.
     */
    private static synchronized void markCrashes(Context c) {
        if (markingCrashes) return;
        markingCrashes = true;
        Context app = c.getApplicationContext();
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            try {
                crashed(app);
            } catch (Throwable ignored) {
                // Marking the crash must never stand in the way of the crash itself.
            }
            if (previous != null) previous.uncaughtException(thread, e);
            else {
                android.os.Process.killProcess(android.os.Process.myPid());
                System.exit(10);
            }
        });
    }

    /** Save a crash now, with the earlier ones still inside the window. */
    private static void crashed(Context c) {
        SharedPreferences p = prefs(c);
        List<Long> crashes = Recovery.record(Recovery.read(p.getString(CRASHES, "")), System.currentTimeMillis());
        p.edit().putString(CRASHES, Recovery.write(crashes)).commit();
        Log.w(TAG, "crash marked: " + crashes.size() + " of the " + Recovery.MAX_CRASHES
                + " that turn recovery mode on");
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
     * The checked card for {@code id}, or null when there is no such folder, recovery mode is on, the files are
     * broken and there is no last working version to fall back to, or the version to show stopped responding. When a
     * new version is broken, the last working one is returned and a message says which file and line is wrong. A
     * card that loads here is not yet approved: {@link CustomCard} asks, and {@link #state} decides every call from
     * then on.
     */
    public static synchronized CardStore.Loaded load(Context c, String id) {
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
            if (r.brokenLine == 0) Log.w(TAG, "card " + id + ": " + r.brokenFile + " is missing or could not be read");
            else broken(c, id, r.brokenFile, r.brokenLine, r.loaded != null);
            if (r.loaded != null) Log.w(TAG, "card " + id + " kept its last working version");
        }
        if (r.hung) Log.w(TAG, "card " + id + " stopped responding before; not shown until its files change");
        return r.loaded;
    }

    /** A card's page stopped responding: keep this version off the dash until its files change, and say so. */
    public static synchronized void stoppedResponding(Context c, CardStore.Loaded loaded) {
        store(c).markHung(loaded);
        Context app = c.getApplicationContext();
        Toast.makeText(app, app.getString(R.string.card_stopped, loaded.card.title), Toast.LENGTH_LONG).show();
    }

    /** Log each unknown {@code card.json} key once per card and per process. */
    private static void logUnknown(String id, List<String> unknownKeys) {
        for (String key : unknownKeys) if (loggedUnknown.add(id + ":" + key))
            Log.w(TAG, "card " + id + ": card.json has an unknown key '" + key + "', ignored");
    }

    /** Tell the user a file is broken, once until the card loads clean or breaks elsewhere, and keep the log honest. */
    private static void broken(Context c, String id, String file, int line, boolean hasLastGood) {
        Log.w(TAG, "card " + id + ": " + file + " is broken at line " + line);
        String where = file + ":" + line;
        if (where.equals(shownBroken.put(id, where))) return;
        Context app = c.getApplicationContext();
        Toast.makeText(app, hasLastGood ? app.getString(R.string.card_broken, file, line)
                : app.getString(R.string.card_broken_hidden, file, line), Toast.LENGTH_LONG).show();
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
     * rebuild starts watching afresh, so a new subfolder is watched from then on.
     */
    public static synchronized void startWatching(Context c) {
        if (++watchers > 1) return;
        File root = cardsRoot(c);
        if (root != null) watchTree(root.isDirectory() ? root : root.getParentFile());
    }

    public static synchronized void stopWatching() {
        if (--watchers > 0) return;
        for (FileObserver o : observers.values()) o.stopWatching();
        observers.clear();
    }

    private static void watchTree(File dir) {
        if (!dir.isDirectory()) return;
        watch(dir);
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) if (f.isDirectory()) watchTree(f);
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
