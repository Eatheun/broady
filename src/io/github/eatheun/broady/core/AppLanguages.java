package io.github.eatheun.broady.core;

import android.content.Context;
import android.graphics.Paint;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import io.github.eatheun.broady.Languages;
import io.github.eatheun.broady.R;

/** The one {@link LanguageShelf} of Broady, and what of Android it needs. */
public final class AppLanguages implements LanguageShelf.App {
    private static LanguageShelf shelf;

    private final Context app;
    private final Executor main = new Handler(Looper.getMainLooper())::post;
    private boolean waiting;

    /** What is missing is tried again when a network reaches the internet ({@link NetworkTries}). */
    private final ConnectivityManager.NetworkCallback online = new ConnectivityManager.NetworkCallback() {
        private final NetworkTries tries = new NetworkTries();

        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) {
            boolean internet = c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            if (tries.reports(n, internet)) main.execute(shelf::again);
        }

        @Override public void onLost(Network n) {
            tries.reports(n, false);
        }
    };

    private AppLanguages(Context app) {
        this.app = app;
    }

    public static synchronized LanguageShelf get(Context c) {
        if (shelf == null) {
            AppLanguages a = new AppLanguages(c.getApplicationContext());
            shelf = new LanguageShelf(new File(a.app.getFilesDir(), "languages"), a, Executors.newSingleThreadExecutor(),
                    does -> new Thread(does, "language").start(), a.main);
        }
        return shelf;
    }

    /** Show the texts of the language in use. Off the main thread, and before any text is read. */
    public static void load(Context c) {
        get(c).load();
    }

    @Override public String used() {
        return Env.langPref(app);
    }

    @Override public String next() {
        return Env.saved(app, "langNext", "");
    }

    @Override public void save(String used, String next) {
        Prefs.get(app, "ui").edit().putString("lang", used).putString("langNext", next).apply();
    }

    @Override public Locale unit() {
        return Env.unitLocale();
    }

    @Override public boolean has(String tag) {
        return Arrays.asList(Languages.TAGS).contains(tag);
    }

    @Override public boolean draws(String tag, String name) {
        return LanguageLetters.all(tag, name, new Paint()::hasGlyph);
    }

    @Override public byte[] brought() {
        try {
            return Fetch.read(app.getResources().openRawResource(R.raw.carried_in), -1, LanguageStore.MAX_BYTES,
                    System.nanoTime() + Fetch.TOTAL_MS * 1_000_000L);
        } catch (IOException e) {
            return null;
        }
    }

    @Override public LanguageDownloads downloads(File dir) throws Exception {
        return new LanguageDownloads(dir, Languages.LIST);
    }

    @Override public Runnable texts(byte[] file) {
        return Texts.read(app.getResources(), file);
    }

    @Override public void waits(boolean on) {
        if (on == waiting) return;
        ConnectivityManager cm = (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
        waiting = on;
        if (on) cm.registerDefaultNetworkCallback(online);
        else cm.unregisterNetworkCallback(online);
    }

    @Override public void log(String what) {
        Log.w("Broady", "languages: " + what);
    }
}
