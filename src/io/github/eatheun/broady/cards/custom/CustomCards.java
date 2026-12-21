package io.github.eatheun.broady.cards.custom;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.eatheun.broady.R;

/**
 * The custom cards in Broady's own folder: {@code Android/data/io.github.eatheun.broady/files/cards/<id>/}, one
 * folder per card with a {@code card.json} and its entry file. This class is the only place that reads those
 * folders. It checks a new version before it is shown - a broken {@code card.json}, entry file or referenced
 * script keeps the last working version on the dash and says which line is wrong - and it keeps the approvals,
 * tied to a fingerprint of the files that were approved, plus the recovery and developer-mode state.
 *
 * <p>Nothing here loads a web view. {@link CustomCard} asks {@link #load} for a validated card and only then
 * creates one, so a layout without a {@code custom:} card costs nothing. Developer mode is a process-wide flag
 * that is never saved, so it is off again at every start.
 */
public final class CustomCards {
    private static final String TAG = "Broady";
    /** Shared preferences for approvals and recovery, one file per area like the rest of the app. */
    public static final String PREFS = "cards";

    /** The last working version of a card: its {@code card.json}, its folder and the fingerprint it was checked at. */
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

    /** Developer mode: approvals are skipped while editing. In memory only, so it turns itself off at restart. */
    private static volatile boolean developerMode;
    /** The last working version per card id, kept when a new version is broken. */
    private static final Map<String, Loaded> lastGood = new HashMap<String, Loaded>();
    /** Unknown {@code card.json} keys already logged, so a file is reported once per process. */
    private static final Set<String> loggedUnknown = new HashSet<String>();
    /** Broken-file messages already shown, so a hot reload does not toast on every pass. */
    private static final Set<String> shownBroken = new HashSet<String>();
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

    // ---------- recovery ----------

    /** Whether recovery mode is on: all custom files off until the user turns them back on from Settings. */
    public static boolean recoveryOn(Context c) {
        return prefs(c).getBoolean("recovery", false);
    }

    public static void setRecovery(Context c, boolean on) {
        prefs(c).edit().putBoolean("recovery", on).apply();
        if (on) Log.w(TAG, "recovery mode on: all custom files are off");
    }

    /**
     * Record a start and enter recovery mode when starts keep coming soon after one another, which means Broady
     * is crashing as it comes up. Called once, before the first build, so a crashing custom file cannot lock the
     * user out of the dash.
     */
    public static void startup(Context c) {
        long now = System.currentTimeMillis();
        List<Long> starts = readStarts(prefs(c).getString("starts", ""));
        if (Recovery.shouldEnter(starts, now)) {
            setRecovery(c, true);
            prefs(c).edit().putString("starts", "").apply();
            return;
        }
        writeStarts(prefs(c), Recovery.record(starts, now));
        // A start that stays up for a minute was not a crash, so forget it: frequent clean restarts must not
        // trip recovery. A process that dies sooner leaves its start behind, and three of those enter recovery.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            SharedPreferences p = prefs(c);
            List<Long> current = readStarts(p.getString("starts", ""));
            if (!current.isEmpty() && current.get(current.size() - 1) == now) writeStarts(p, new ArrayList<Long>());
        }, 60_000L);
    }

    private static List<Long> readStarts(String saved) {
        List<Long> out = new ArrayList<Long>();
        if (saved == null || saved.isEmpty()) return out;
        for (String part : saved.split(",")) {
            try {
                out.add(Long.parseLong(part));
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    private static void writeStarts(SharedPreferences p, List<Long> starts) {
        StringBuilder b = new StringBuilder();
        for (Long t : starts) {
            if (b.length() > 0) b.append(',');
            b.append(t);
        }
        p.edit().putString("starts", b.toString()).apply();
    }

    // ---------- approvals ----------

    /** Whether this exact fingerprint of the card was approved. */
    public static boolean approved(Context c, String id, String fingerprint) {
        return fingerprint.equals(prefs(c).getString("appr:" + id, ""));
    }

    /** Whether system commands were separately approved for this exact fingerprint of the card. */
    public static boolean systemApproved(Context c, String id, String fingerprint) {
        return fingerprint.equals(prefs(c).getString("sysappr:" + id, ""));
    }

    /** Remember an approval for this exact fingerprint of the card, with the system-command approval as asked. */
    public static void recordApproval(Context c, String id, String fingerprint, boolean systemCommands) {
        SharedPreferences.Editor e = prefs(c).edit().putString("appr:" + id, fingerprint);
        if (systemCommands) e.putString("sysappr:" + id, fingerprint);
        e.apply();
        Log.i(TAG, "card " + id + " approved" + (systemCommands ? " with system commands" : ""));
    }

    /** The facts the guard rails decide from, gathered fresh for this card. */
    public static BridgeRules.State state(Context c, Loaded loaded) {
        return new BridgeRules.State(loaded.card.permissions, approved(c, loaded.card.id, loaded.fingerprint),
                systemApproved(c, loaded.card.id, loaded.fingerprint), developerMode(), false,
                LocalAdbDebugging.on(c), recoveryOn(c));
    }

    // ---------- loading ----------

    /**
     * The validated card for {@code id}, or null when there is no such folder, recovery mode is on, or the files
     * are broken and there is no last working version to fall back to. When a new version is broken, the last
     * working one is returned and a message says which file and line is wrong. A card that loads here is not yet
     * approved: {@link CustomCard} asks, and {@link #state} decides every call from then on.
     */
    public static synchronized Loaded load(Context c, String id) {
        if (recoveryOn(c)) {
            Log.i(TAG, "custom card " + id + " not loaded: recovery mode is on");
            return null;
        }
        File dir = cardDir(c, id);
        if (dir == null || !dir.isDirectory()) return null;
        String fingerprint = fingerprintDir(dir);
        Loaded cached = lastGood.get(id);
        if (cached != null && cached.fingerprint.equals(fingerprint)) return cached;
        Loaded fresh = validate(c, id, dir, fingerprint, cached != null);
        if (fresh != null) {
            lastGood.put(id, fresh);
            return fresh;
        }
        if (cached != null) {
            // A broken edit: the last working version stays, and the message is shown once per broken version.
            Log.w(TAG, "card " + id + " kept its last working version");
            return cached;
        }
        return null;
    }

    private static File cardDir(Context c, String id) {
        File root = cardsRoot(c);
        return root == null ? null : new File(root, id);
    }

    /** Read and check the files of a card. A problem is reported and null is returned. */
    private static Loaded validate(Context c, String id, File dir, String fingerprint, boolean hasLastGood) {
        File manifest = new File(dir, "card.json");
        if (!manifest.isFile()) {
            Log.w(TAG, "card " + id + " has no card.json");
            return null;
        }
        CardFile.Attempt attempt = CardFile.parseDetailed(readText(manifest));
        if (attempt.card == null) {
            broken(c, id, "card.json", attempt.errorLine, hasLastGood);
            return null;
        }
        logUnknown(id, attempt.unknownKeys);
        File entry = new File(dir, attempt.card.entry);
        if (!entry.isFile()) {
            broken(c, id, attempt.card.entry, 1, hasLastGood);
            return null;
        }
        int bad = CardCheck.checkHtml(readText(entry));
        if (bad != 0) {
            broken(c, id, attempt.card.entry, bad, hasLastGood);
            return null;
        }
        for (String ref : CardCheck.localRefs(readText(entry))) {
            File f = new File(dir, ref);
            if (!f.isFile()) {
                broken(c, id, ref, 1, hasLastGood);
                return null;
            }
            int line = CardCheck.checkFile(ref, readText(f));
            if (line != 0) {
                broken(c, id, ref, line, hasLastGood);
                return null;
            }
        }
        return new Loaded(attempt.card, dir, fingerprint);
    }

    /** Log each unknown {@code card.json} key once per card and per process. */
    private static void logUnknown(String id, List<String> unknownKeys) {
        for (String key : unknownKeys) if (loggedUnknown.add(id + ":" + key))
            Log.w(TAG, "card " + id + ": card.json has an unknown key '" + key + "', ignored");
    }

    /** Tell the user a file is broken, once per file and line, and keep the log honest. */
    private static void broken(Context c, String id, String file, int line, boolean hasLastGood) {
        Log.w(TAG, "card " + id + ": " + file + " is broken at line " + line);
        if (!shownBroken.add(id + ":" + file + ":" + line)) return;
        Context app = c.getApplicationContext();
        Toast.makeText(app, hasLastGood ? app.getString(R.string.card_broken, file, line)
                : app.getString(R.string.card_broken_hidden, file, line), Toast.LENGTH_LONG).show();
    }

    // ---------- files ----------

    /** A fingerprint of every regular file in the card's folder, sorted by name. */
    private static String fingerprintDir(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return "";
        List<String> names = new ArrayList<String>();
        for (File f : files) if (f.isFile()) names.add(f.getName());
        Collections.sort(names);
        CardFingerprint fp = new CardFingerprint();
        for (String name : names) {
            byte[] data = readBytes(new File(dir, name));
            fp.add(name, data == null ? new byte[0] : data);
        }
        return fp.digest();
    }

    private static String readText(File f) {
        byte[] data = readBytes(f);
        return data == null ? null : new String(data, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static byte[] readBytes(File f) {
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (IOException ignored) { }
        }
    }

    // ---------- hot loading ----------

    private static int watchers;
    private static final Map<File, FileObserver> observers = new HashMap<File, FileObserver>();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Runnable reloadSoon = () -> {
        if (hotReload != null) hotReload.run();
    };

    /**
     * Watch the cards folder so saving a file updates the dash without a restart. Called when a custom card goes
     * on screen and released when the last one leaves, so an unused feature watches nothing. File changes are
     * debounced, then {@link #hotReload} rebuilds Home, where {@link #load} checks the new version before it
     * replaces the last working one.
     */
    public static synchronized void startWatching(Context c) {
        if (++watchers > 1) return;
        File root = cardsRoot(c);
        if (root == null) return;
        watch(root);
        File[] cards = root.listFiles();
        if (cards != null) for (File f : cards) if (f.isDirectory()) watch(f);
    }

    public static synchronized void stopWatching() {
        if (--watchers > 0) return;
        for (FileObserver o : observers.values()) o.stopWatching();
        observers.clear();
    }

    private static void watch(File dir) {
        if (observers.containsKey(dir)) return;
        FileObserver o = new FileObserver(dir) {
            @Override public void onEvent(int event, String path) {
                if ((event & (FileObserver.CREATE | FileObserver.MODIFY | FileObserver.DELETE
                        | FileObserver.MOVED_FROM | FileObserver.MOVED_TO)) != 0)
                    main.postDelayed(reloadSoon, 300);
            }
        };
        observers.put(dir, o);
        o.startWatching();
    }

    /** USB debugging state, read the same way the units package reads it, without importing it here. */
    private static final class LocalAdbDebugging {
        static boolean on(Context c) {
            try {
                return android.provider.Settings.Global.getInt(c.getContentResolver(),
                        android.provider.Settings.Global.ADB_ENABLED, 0) == 1;
            } catch (RuntimeException e) {
                return false;
            }
        }
    }
}
