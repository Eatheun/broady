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
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;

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
 * Loaded on a background thread, including the PNG copy each icon keeps, and reloaded automatically when an app
 * is installed, updated or removed. While Broady is hidden the icons keep no pixels ({@link #letGo}); each is
 * decoded again, on a background thread, when it is next drawn.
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

        public App(ComponentName cn, String label, int cat, AppIcon icon) {
            this.cn = cn;
            this.label = label;
            this.cat = cat;
            this.icon = icon;
            key = cn.flattenToShortString();
        }

        public String key() {
            return key;
        }

        public String pkg() {
            return cn.getPackageName();
        }
    }

    public interface Listener {
        public void onAppsChanged();
    }

    private static Apps instance;
    /** Broady is hidden, from {@link #letGo} until {@link #shown}. Main thread only. */
    private static boolean hidden;

    private final Context ctx;
    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private List<App> all = Collections.emptyList();
    private boolean loaded, loading, again;
    private int opens;

    public static Apps get(Context c) {
        if (instance == null) instance = new Apps(c.getApplicationContext());
        return instance;
    }

    /**
     * Broady is hidden: free every icon's pixels, and those of a list that finishes loading before it is shown again.
     * The list is not loaded for this when nothing has needed it yet. Returns how many icons let go.
     */
    public static int letGo() {
        hidden = true;
        return instance == null ? 0 : free(instance.all);
    }

    /** Broady can be seen again: an icon keeps its pixels once more after it is drawn. */
    public static void shown() {
        hidden = false;
    }

    private static int free(List<App> list) {
        int n = 0;
        for (App a : list) if (a.icon != null && a.icon.letGo()) n++;
        return n;
    }

    private Apps(Context c) {
        ctx = c;
        prefs = Prefs.get(c, "apps");
        BroadcastReceiver rx = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                reload();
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
        Set<String> hidden = hidden();
        List<App> out = new ArrayList<>();
        for (App a : all) if (!hidden.contains(a.key())) out.add(a);
        return out;
    }

    public List<App> hiddenApps() {
        Set<String> hidden = hidden();
        List<App> out = new ArrayList<>();
        for (App a : all) if (hidden.contains(a.key())) out.add(a);
        return out;
    }

    private Set<String> hidden() {
        return new HashSet<>(prefs.getStringSet("hidden", Collections.<String>emptySet()));
    }

    public void setHidden(App a, boolean hide) {
        Set<String> h = hidden();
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

    /** Changes each time an app is opened from Broady, and with it the recent apps and the open counts. */
    public int opens() {
        return opens;
    }

    /** The first app from a list of installed packages. */
    public App find(String... pkgs) {
        for (String p : pkgs) {
            if (p == null) continue;
            for (App a : all) if (a.pkg().equals(p)) return a;
        }
        return null;
    }

    public App byKey(String key) {
        for (App a : all) if (a.key().equals(key)) return a;
        return null;
    }

    /** The first app whose label contains one of the words (a short word must stand alone). */
    public App findLabel(String... words) {
        for (String w : words) {
            for (App a : all) {
                String l = " " + a.label.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ") + " ";
                if (w.length() > 3 ? l.contains(w) : l.contains(" " + w + " ")) return a;
            }
        }
        return null;
    }

    public boolean launch(Context c, App a) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.cn)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (!Env.start(c, i)) return false;
        prefs.edit().putInt("n:" + a.key(), count(a) + 1).putString("recent", AppOrder.opened(recent(), a.key())).apply();
        opens++;
        return true;
    }

    /** Open the first installed app from a list of packages; false when there is none. */
    public boolean launchAny(Context c, String... pkgs) {
        App a = find(pkgs);
        return a != null && launch(c, a);
    }

    public void reload() {
        if (loading) {
            again = true;
            return;
        }
        loading = true;
        final int size = Math.max(96, Env.px(124));
        new Thread(() -> {
            final List<App> list = load(size);
            main.post(() -> {
                if (hidden) free(list);
                all = list;
                loaded = true;
                loading = false;
                for (Listener l : new ArrayList<>(listeners)) l.onAppsChanged();
                if (again) {
                    again = false;
                    reload();
                }
            });
        }, "apps").start();
    }

    private List<App> load(int size) {
        PackageManager pm = ctx.getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
        List<App> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : ris) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null || ai.packageName.equals(ctx.getPackageName())) continue;
            ComponentName cn = new ComponentName(ai.packageName, ai.name);
            if (!seen.add(cn.flattenToShortString())) continue;
            String label = String.valueOf(ri.loadLabel(pm)).trim();
            AppIcon icon;
            try {
                icon = AppIcon.of(render(sharpIcon(pm, ri), size));
            } catch (RuntimeException e) {
                icon = null;
            }
            out.add(new App(cn, label, categorize(ai.applicationInfo, label), icon));
        }
        final Collator col = Collator.getInstance(Env.locale(ctx));
        Collections.sort(out, (a, b) -> col.compare(a.label, b.label));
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
