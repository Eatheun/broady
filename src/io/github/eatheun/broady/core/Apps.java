package io.github.eatheun.broady.core;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The installed app list with icons, category (Navigation/Media/System), hidden apps, open counts and the apps opened
 * last.
 * Read on a background thread, including the PNG copy each icon keeps. When apps are installed, updated or removed,
 * only those are read again, once for all that Android says within a second, and while Broady is hidden not before it
 * is shown. An icon has pixels only once a view shows it or is about to, until Broady is hidden ({@link #letGo}) or All
 * Apps or an app picker is left for a screen that does not show it ({@link #letGoUnused}).
 */
public final class Apps {
    public static final int OTHER = 0, NAV = 1, MEDIA = 2, SYSTEM = 3;
    public static final String[] MAPS = {"com.google.android.apps.maps", "com.waze"};
    public static final String[] MUSIC = {"com.spotify.music", "com.google.android.apps.youtube.music",
        "com.tencent.ibg.joox", "com.apple.android.music"};

    private static final String[] NAV_WORDS = {"maps", "waze", "navi", "sygic", "osmand", "peta", "gps"};
    private static final String[] MEDIA_WORDS = {"music", "musik", "spotify", "youtube", "radio", "video", "player",
        "joox", "podcast", "media", "audio", "netflix", "tiktok"};
    private static final String[] SYSTEM_WORDS = {"settings", "pengaturan", "setelan", "file", "bluetooth"};

    public static final class App {
        public final ComponentName cn;
        public final String label;
        public final int cat;
        /** Null when the app's icon could not be drawn. */
        public final AppIcon icon;
        private final String key;
        /** The label's words, for {@link #findLabel}: worked out once, on the loader's thread. */
        private final String words;
        /** The label as search compares it, worked out there too. */
        private final String plain;

        public App(ComponentName cn, String label, int cat, AppIcon icon) {
            this.cn = cn;
            this.label = label;
            this.cat = cat;
            this.icon = icon;
            key = cn.flattenToShortString();
            words = LabelWords.of(label);
            plain = LabelWords.plain(label);
        }

        /** The label has this {@link #query}; an empty one finds every app. */
        public boolean matches(String query) {
            return plain.contains(query);
        }

        public String key() {
            return key;
        }

        /** The key, which {@link AppOrder} knows an app by. */
        @Override public String toString() {
            return key;
        }

        public String pkg() {
            return cn.getPackageName();
        }
    }

    /** What is typed in search, as {@link App#matches} compares it: whatever its case and its accents. */
    public static String query(String typed) {
        return LabelWords.plain(typed.trim());
    }

    public interface Listener {
        public void onAppsChanged();
    }

    /** How long to wait for more after Android says an app changed: an update is told in more than one message. */
    private static final int SETTLE_MS = 1000;

    private static Apps instance;
    /** Broady is hidden: until it is first {@link #shown}, and from {@link #letGo} until the next time. Main thread only. */
    private static boolean hidden = true;

    private final Context ctx;
    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private List<App> all = Collections.emptyList();
    private boolean loaded, loading, again;
    /** The packages that changed since the list was read; null when all of it is to be read again. */
    private Set<String> changed = new HashSet<>();
    private final Runnable read = this::read;

    public static Apps get(Context c) {
        if (instance == null) instance = new Apps(c.getApplicationContext());
        return instance;
    }

    /**
     * Broady is hidden: free every icon's pixels, and leave apps that change to be read when it is shown again. The list
     * is not loaded for this when nothing has needed it yet. Returns how many icons let go.
     */
    public static int letGo() {
        hidden = true;
        if (instance == null) return 0;
        instance.main.removeCallbacks(instance.read);
        return instance.free(true);
    }

    /** A screen or dialog was left, and is off already: free the pixels of the icons that what is up does not show. */
    public static void letGoUnused() {
        if (instance != null) instance.free(false);
    }

    private int free(boolean used) {
        int n = 0;
        for (App a : all) if (a.icon != null && (used || !a.icon.used()) && a.icon.letGo()) n++;
        return n;
    }

    /** Broady can be seen again: read the apps that changed while it was hidden. */
    public static void shown() {
        hidden = false;
        if (instance != null) instance.read();
    }

    static boolean hidden() {
        return hidden;
    }

    private Apps(Context c) {
        ctx = c;
        prefs = Prefs.get(c, "apps");
        BroadcastReceiver rx = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                // An update takes the old version away first; the new one is told right after.
                if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                        && Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction())) return;
                Uri app = intent.getData();
                if (app == null) changed = null;
                else if (changed != null) changed.add(app.getSchemeSpecificPart());
                main.removeCallbacks(read);
                if (!hidden) main.postDelayed(read, SETTLE_MS);
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        c.registerReceiver(rx, f);
        IntentFilter sd = new IntentFilter();
        sd.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE);
        sd.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE);
        c.registerReceiver(rx, sd);
        reload();
    }

    public void add(Listener l) {
        listeners.add(l);
    }

    public void remove(Listener l) {
        listeners.remove(l);
    }

    public boolean loaded() {
        return loaded;
    }

    public SharedPreferences prefs() {
        return prefs;
    }

    public List<App> all() {
        return all;
    }

    public List<App> visible() {
        return listed(false);
    }

    public List<App> hiddenApps() {
        return listed(true);
    }

    private List<App> listed(boolean hid) {
        Set<String> keys = hiddenKeys();
        List<App> out = new ArrayList<>();
        for (App a : all) if (keys.contains(a.key()) == hid) out.add(a);
        return out;
    }

    private Set<String> hiddenKeys() {
        return new HashSet<>(prefs.getStringSet("hidden", Collections.<String>emptySet()));
    }

    public void setHidden(App a, boolean hide) {
        Set<String> h = hiddenKeys();
        if (hide) h.add(a.key());
        else h.remove(a.key());
        prefs.edit().putStringSet("hidden", h).apply();
    }

    public int count(App a) {
        return prefs.getInt("n:" + a.key(), 0);
    }

    /** The apps opened last, for {@link AppOrder}. */
    public String recent() {
        return prefs.getString("recent", "");
    }

    /** The first app from a list of installed packages. */
    public App find(String... pkgs) {
        for (String p : pkgs) {
            if (p == null) continue;
            for (App a : all) if (a.pkg().equals(p)) return a;
        }
        return null;
    }

    /** The launcher can open this package. Android is asked about one that changed and is not read again yet. */
    boolean opens(String pkg) {
        return find(pkg) != null || changed != null && changed.contains(pkg)
                && ctx.getPackageManager().resolveActivity(launcher().setPackage(pkg), 0) != null;
    }

    public App byKey(String key) {
        for (App a : all) if (a.key().equals(key)) return a;
        return null;
    }

    /** Android still has this app, and it can be opened: one just removed stays in the list for a moment. */
    public boolean installed(App a) {
        try {
            ctx.getPackageManager().getActivityInfo(a.cn, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** The first app whose label contains one of the words (a short word must stand alone). */
    public App findLabel(String... words) {
        for (String w : words) {
            for (App a : all) if (LabelWords.has(a.words, w)) return a;
        }
        return null;
    }

    public boolean launch(Context c, App a) {
        Intent i = launcher().setComponent(a.cn)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (!Env.start(c, i)) return false;
        prefs.edit().putInt("n:" + a.key(), count(a) + 1).putString("recent", AppOrder.opened(recent(), a.key())).apply();
        return true;
    }

    /** Open the first installed app from a list of packages; false when there is none. */
    public boolean launchAny(Context c, String... pkgs) {
        App a = find(pkgs);
        return a != null && launch(c, a);
    }

    private static Intent launcher() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    }

    /** Read every app again, as for another language. */
    public void reload() {
        changed = null;
        read();
    }

    /** Read what changed since the last read, if anything did. While a read runs this waits for its end. */
    private void read() {
        main.removeCallbacks(read);
        if (changed != null && changed.isEmpty()) return;
        again = loading;
        if (loading) return;
        loading = true;
        final int size = Math.max(96, Env.px(124));
        final Set<String> pkgs = changed;
        changed = new HashSet<>();
        new Thread(() -> {
            final List<App> list = load(size, pkgs);
            main.post(() -> {
                loading = false;
                // An app without a launcher entry changes now and then, and then nothing on screen does.
                if (!loaded || !list.equals(all)) {
                    all = list;
                    loaded = true;
                    for (Listener l : new ArrayList<>(listeners)) l.onAppsChanged();
                }
                if (again && !hidden) read();
            });
        }, "apps").start();
    }

    /** The list now: apps of {@code pkgs}, or all when that is null, read again, and the others as they are in the list. */
    private List<App> load(int size, Set<String> pkgs) {
        int read = 0;
        PackageManager pm = ctx.getPackageManager();
        List<App> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : pm.queryIntentActivities(launcher(), 0)) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null || ai.packageName.equals(ctx.getPackageName())) continue;
            ComponentName cn = new ComponentName(ai.packageName, ai.name);
            String key = cn.flattenToShortString();
            if (!seen.add(key)) continue;
            App was = byKey(key);
            if (was != null && pkgs != null && !pkgs.contains(ai.packageName)) {
                out.add(was);
                continue;
            }
            read++;
            String label = String.valueOf(ri.loadLabel(pm)).trim();
            AppIcon icon;
            try {
                icon = AppIcon.of(render(sharpIcon(pm, ri), size));
            } catch (RuntimeException e) {
                icon = null;
            }
            // The same picture as before stays the same icon, with its pixels, so it does not blink.
            if (was != null && icon != null && icon.same(was.icon)) icon = was.icon;
            int cat = categorize(ai.applicationInfo, label);
            boolean same = was != null && icon == was.icon && cat == was.cat && label.equals(was.label);
            out.add(same ? was : new App(cn, label, cat, icon));
        }
        final Collator col = Collator.getInstance(Env.locale(ctx));
        Collections.sort(out, (a, b) -> col.compare(a.label, b.label));
        Log.i("Broady", "app list: read " + read + " of " + out.size() + " apps");
        return out;
    }

    /**
     * The highest-resolution version of the icon: a 160 dpi head unit usually gives a 48 px icon that looks blurry
     * when scaled up to grid size. Falls back to the plain icon when there is none.
     */
    private static Drawable sharpIcon(PackageManager pm, ResolveInfo ri) {
        int res = ri.getIconResource();
        if (res != 0) {
            try {
                Drawable d = pm.getResourcesForApplication(ri.activityInfo.applicationInfo)
                        .getDrawableForDensity(res, DisplayMetrics.DENSITY_XXXHIGH, null);
                if (d != null) return d;
            } catch (PackageManager.NameNotFoundException | RuntimeException ignored) { }
        }
        return ri.loadIcon(pm);
    }

    /** Adaptive icons (Android 8+) are turned into the rounded square from the mockup; older icons are drawn as they are. */
    private static Bitmap render(Drawable d, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            Path clip = new Path();
            float r = size * 0.24f;
            clip.addRoundRect(0, 0, size, size, r, r, Path.Direction.CW);
            c.clipPath(clip);
            // The adaptive layer is 108dp and only the middle 72dp shows: scale it up by a quarter of the size on each side.
            int o = Math.round(size * 0.25f);
            Drawable[] layers = {a.getBackground(), a.getForeground()};
            for (Drawable l : layers) {
                if (l == null) continue;
                l.setBounds(-o, -o, size + o, size + o);
                l.draw(c);
            }
        } else {
            d.setBounds(0, 0, size, size);
            d.draw(c);
        }
        return b;
    }

    private static int categorize(ApplicationInfo ai, String label) {
        if (Build.VERSION.SDK_INT >= 26) {
            int c = ai.category;
            if (c == ApplicationInfo.CATEGORY_MAPS) return NAV;
            if (c == ApplicationInfo.CATEGORY_AUDIO || c == ApplicationInfo.CATEGORY_VIDEO) return MEDIA;
        }
        String p = ai.packageName.toLowerCase(Locale.ROOT), l = label.toLowerCase(Locale.ROOT);
        if (has(p, l, NAV_WORDS)) return NAV;
        if (has(p, l, MEDIA_WORDS)) return MEDIA;
        if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || has(p, l, SYSTEM_WORDS)) return SYSTEM;
        return OTHER;
    }

    private static boolean has(String pkg, String label, String[] words) {
        for (String w : words) if (pkg.contains(w) || label.contains(w)) return true;
        return false;
    }
}
