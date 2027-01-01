package io.github.eatheun.broady;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.UserManager;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;

import io.github.eatheun.broady.arcade.ArcadeHost;
import io.github.eatheun.broady.arcade.Scores;
import io.github.eatheun.broady.cards.Clock;
import io.github.eatheun.broady.cards.Shell;
import io.github.eatheun.broady.cards.custom.CardStore;
import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.AppLanguages;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.DayNight;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.FirstRun;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.core.Prefs;
import io.github.eatheun.broady.core.Texts;
import io.github.eatheun.broady.core.Tiles;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Sample;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.units.HomeSwitch;
import io.github.eatheun.broady.units.Units;

/**
 * The one and only HOME activity. A format 2 Home and the first start fill the whole window, with no scale to fit, so
 * nothing is letterboxed, and All Apps, Settings and the arcade fill what the shell leaves of it, so every screen starts
 * and ends where Home's cards do. Only a format 1 Home lives on a 1280x720 "stage" scaled to fit the window. Switching
 * screens only changes visibility, without opening a new Activity.
 *
 * <p>One navigation, on every screen: the shell the layout places, on its edge with its items. Home carries it in
 * its layout; the other screens stand beside the same shell where Home has it: a format 2 shell over the window in
 * window units, the same depth, items and text as Home's, and a format 1 Home's shell across the top of the stage.
 *
 * <p>Only what is shown is built. {@link #onCreate} loads, on a background thread, the preferences and the user's files
 * Home is built from, and checks the custom cards its layout names; until they are in, the window shows its plain
 * backdrop, and then Home, with its shell, is built once, in the theme and layout they give, at the window's size. All
 * Apps, Settings and the side shell are built on first visit. A setting change drops what it touches and builds again
 * only the part of it that is up; a hidden screen it drops is built fresh when next shown. Every Home goes up through
 * {@link #showHome}, which has the custom cards its layout names checked off the main thread first.
 *
 * <p>At boot Android starts this activity before the user is unlocked, when none of those files can be opened: the
 * plain backdrop stays up, and all of that waits for the unlock ({@link UnlockWait}), and then, up to a limit, for the
 * shared storage the user's files are on ({@link StorageWait}).
 *
 * <p>The arcade is never kept: it is there only while it is shown. It is built each time it is opened, beside the
 * shell in window units, and taken off when it is left and when Broady is hidden, which also ends the game in it.
 *
 * <p>Nothing is kept that only showing needs while Broady is hidden: see {@link #letGo}.
 */
public final class HomeActivity extends Activity implements Shell.Nav, Dialogs.Owner {
    private static final String TAG = "Broady";
    static final int REQ_LOC = 1;
    /**
     * The preference files the main thread reads while Home is built and shown, loaded off it at start ({@link #load}).
     * Each is opened through {@link Prefs#get}, so none of them is looked up on disk again.
     */
    private static final String[] START_PREFS = {CustomCards.PREFS, "ui", "fix", "apps", "shortcuts", "weather", "media",
        "volume", "firstrun", "gps", Scores.PREFS};

    private FrameLayout root, stage;
    private Shell sideShell;
    private HomeScreen home;
    private AppsScreen apps;
    private SettingsScreen settings;
    /** The arcade while it is shown, else null. */
    private ArcadeHost arcade;
    /** The game that was open when the arcade was taken off to be built again, or null. */
    private String game;
    private int screen = Shell.HOME, builtW, builtH;
    /** Whether a start shell stands on the right of the screen, and whether that is the end edge of the language. */
    private boolean right, atEnd;
    /** What Settings shows: its first page, or one of the others ({@link SettingsScreen}). */
    int page = SettingsScreen.ROWS;
    /** Where the first page of Settings was scrolled to when another one was opened, in units. */
    private float rowsAt;
    /** The dialogs open over this window, and the taps it ignores. */
    private final Dialogs dialogs = new Dialogs();
    /** What a changed custom card file does: Home is built again, so the new version is checked and shown. */
    private final Runnable hotReload = this::rebuildHome;
    /** Home, if there is one, is out of date: it is built again before it is next shown. */
    private boolean homeDirty;
    /** The whole stage is out of date, Home with it: it is laid out again before anything else is shown. */
    private boolean stale;
    /** The resources every screen reads its texts from, once {@link #applyLocale} has set them; see {@link Texts}. */
    private Resources texts;
    /** The locale the resources point at now, and the unit's own locale the screens were built for. */
    private Locale shown, unit;
    /** The first-run card while it is over the window, and whether it is up. */
    private FirstRunCard setup;
    private LanguageStep languageStep;
    private boolean setupUp;
    /** The grants last read for the first-run card, as {@link FirstRun} bits. */
    private int grants;
    /** Location was refused for good, so Android will not ask again: the next ask opens Broady's app info instead. */
    private boolean locationBlocked;
    /** Between onStart and onStop: Broady can be seen. */
    private boolean started;
    /** The one started last, until it stops. One that it replaced stops only after that, with Broady still shown. */
    private static HomeActivity front;
    /** Between onResume and onPause. */
    private boolean resumed;
    /** The start files are loaded, so Home can be built: from here on the lifecycle does its work. */
    private boolean ready;
    /** Which check of its custom cards the next Home is built from, and whether it waits for one. */
    private final HomeCards homeCards = new HomeCards();
    private final LanguageSwitch languages = new LanguageSwitch(this);

    /** At boot Android starts Home before the user is unlocked: the plain backdrop stays up, and Home waits. */
    private final UnlockWait unlock = new UnlockWait() {
        private final BroadcastReceiver told = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                look();
            }
        };

        @Override boolean unlocked() {
            return getSystemService(UserManager.class).isUserUnlocked();
        }

        @Override void listen() {
            Log.i(TAG, "started before the unlock: Home waits for it");
            registerReceiver(told, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
        }

        @Override void ignore() {
            unregisterReceiver(told);
        }

        @Override void go() {
            start();
        }
    };

    /** From the unlock on: the start files are read once the user's own are there. Null before it. */
    private StorageWait storage;

    /** The Auto theme: check every minute whether it is time to switch between light and dark. */
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            applyThemeIfAuto();
            if (Intent.ACTION_TIME_CHANGED.equals(i.getAction())) AppLanguages.get(c).again();
        }
    };

    /**
     * Until the first fix the Auto theme follows the clock; check it again as soon as that fix comes, so it follows the
     * sun from then on. Later fixes wait for the check every minute.
     */
    private final Loc.Listener firstFix = new Loc.Listener() {
        @Override public void onLocation(Location l) {
            Loc.get(HomeActivity.this).remove(this);
            applyThemeIfAuto();
        }
    };

    @Override protected void onCreate(Bundle b) {
        // In a debug build, StrictMode reports disk and exec work on the main thread from here on, the whole start included.
        DebugStrict.enable();
        super.onCreate(b);
        // Read the system properties once, on a background thread, so the unit detection forks nothing here.
        HomeSwitch.preload();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        root = new FrameLayout(this) {
            @Override protected void onSizeChanged(final int w, final int h, int ow, int oh) {
                super.onSizeChanged(w, h, ow, oh);
                // Fallback only: Home is normally built at the window's size once the start files are loaded. This
                // catches a window that had no size yet then, and a later size change.
                if (w > 0 && h > 0) post(() -> refit());
            }

            /** The screen reader does not reach Home behind the first start, which is all there is to do then. */
            @Override public void addChildrenForAccessibility(ArrayList<View> out) {
                FrameLayout step = setupStep();
                if (step == null) super.addChildrenForAccessibility(out);
                else step.addChildrenForAccessibility(out);
            }

            /** Nor does a finger that explores the screen, where the first start has nothing under it. */
            @Override protected boolean dispatchHoverEvent(MotionEvent e) {
                FrameLayout step = setupStep();
                return step == null ? super.dispatchHoverEvent(e) : step.dispatchGenericMotionEvent(e);
            }
        };
        // The shell on the other screens has a shadow, which reaches past it.
        root.setClipChildren(false);
        setContentView(root);
        // The marker for the first frame that actually draws Home, also reported to Android as the start's end.
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                if (home == null || builtW != root.getWidth() || builtH != root.getHeight()) return true;
                root.getViewTreeObserver().removeOnPreDrawListener(this);
                Log.i(TAG, "Home drawn");
                reportFullyDrawn();
                return true;
            }
        });
        // Until the start files are loaded, off this thread, the window shows its plain backdrop: the ground of Stone
        // by day, which the manifest theme sets. Then Home is built once, in the theme the files give.
        unlock.look();
    }

    /**
     * Load the start files off this thread, then build Home. Not before the unlock: until then none can be read. When
     * shared storage came too late for that Home, or is back after it went, what was read is forgotten, and they are
     * loaded again.
     */
    private void start() {
        final Context app = getApplicationContext();
        final int w = windowW(), h = windowH();
        final float s = scale();
        storage = new StorageWait() {
            @Override boolean mounted() {
                return CustomCards.storageMounted();
            }

            @Override void pause(int ms) {
                SystemClock.sleep(ms);
            }

            @Override void read(boolean again) {
                if (again) Look.reload();
                Map<String, CardStore.Loaded> cards = load(app, w, h, s);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    if (again) customFilesSwitched();
                    else loaded(cards);
                });
            }
        };
        new Thread(storage, "start").start();
    }

    /**
     * Off the main thread, what building and showing Home reads from disk: the preference files, the texts of the language
     * in use, the crash marks - so repeated crashes turn every custom file off before any card is built, and crashes are
     * marked from here on - the user's theme, layout and tile source files, and the custom cards the layout names on a
     * {@code w} by {@code h} pixel window at {@code s} pixels to the unit, which are returned. Last, the unit is picked,
     * so the main thread finds it picked and never waits for the system properties.
     */
    private static Map<String, CardStore.Loaded> load(Context app, int w, int h, float s) {
        for (String name : START_PREFS) Prefs.get(app, name).getAll();
        AppLanguages.load(app);
        CustomCards.startup(app);
        Look.preload(app);
        Map<String, CardStore.Loaded> cards = HomeScreen.check(app, Look.layout(app, w, h, s));
        Units.get(app);
        return cards;
    }

    /**
     * The start files are loaded and {@code cards} checked: build Home in the theme and layout they give, then do what
     * resume waited for.
     */
    private void loaded(Map<String, CardStore.Loaded> cards) {
        ready = true;
        CustomCards.hotReload = hotReload;
        applyLocale();
        // The theme and the Home layout come from files the user may have replaced, read again only when the day or
        // night theme changes or shared storage comes late or back: nothing looks at a file while a screen is drawn.
        takeLook();
        build(screen, cards);
        registerReceiver(tick, Clock.filter());
        Loc.get(this).add(firstFix);
        Tiles.dropOld(this);
        if (started) Loc.get(this).start(this);
        if (resumed) resume();
        languages.begin();
    }

    @Override protected void onDestroy() {
        unlock.end();
        if (storage != null) storage.end();
        if (ready) {
            languages.end();
            unregisterReceiver(tick);
            Loc.get(this).remove(firstFix);
        }
        // Another activity may have taken over already, with a hot reload of its own.
        if (CustomCards.hotReload == hotReload) CustomCards.hotReload = null;
        homeCards.end();
        super.onDestroy();
    }

    /**
     * Custom files were switched on or off in Settings, or came with shared storage after Home was built: take the look
     * from them again and rebuild what is shown. While shared storage is gone they are read as if there were none, and
     * all of it is read again once it is back.
     */
    void customFilesSwitched() {
        if (!CustomCards.storageMounted()) new Thread(storage::again, "storage").start();
        changeLook();
    }

    /**
     * Take the look as the choices in Settings and the user's theme file make it now. The screens show it once built
     * again.
     */
    private void takeLook() {
        Theme.take(this);
        windowColors();
    }

    /** The look is another one: rebuild what is shown in it. */
    private void changeLook() {
        takeLook();
        rebuild();
    }

    /** The palette picked in Settings. */
    void changePalette(String name) {
        if (name.equals(Look.palettePicked(this))) return;
        Choices.setPalette(this, name);
        changeLook();
    }

    /** The theme choice from Settings, one of the three of {@link DayNight}. */
    void changeTheme(String t) {
        Choices.setTheme(this, t);
        applyTheme();
        if (settings != null) settings.refresh();
    }

    /** Point the resources at the chosen language so every string resolves in it. Android 10, no libraries. */
    private void applyLocale() {
        shown = Env.locale(this);
        unit = Env.unitLocale();
        Resources own = super.getResources();
        Configuration config = new Configuration(own.getConfiguration());
        config.setLocale(shown);
        own.updateConfiguration(config, own.getDisplayMetrics());
        texts = Texts.over(own);
    }

    @Override public Resources getResources() {
        return texts != null ? texts : super.getResources();
    }

    /**
     * The system overwrites the resources on every configuration change, so point them at the language again. When the
     * language or the unit's own locale is a different one, sort the apps again and rebuild what is shown: once, so with
     * the texts of another language to come only when they are there.
     */
    private void syncLocale() {
        Locale shownBefore = shown, unitBefore = unit;
        applyLocale();
        if (shown.equals(shownBefore) && unit.equals(unitBefore)) return;
        if (!AppLanguages.get(this).unitChanged()) languageChanged();
    }

    /** The language Broady is in is another one: sort the apps again and rebuild what is shown. */
    void languageChanged() {
        applyLocale();
        Apps.get(this).reload();
        rebuild();
    }

    /** Which languages there are was read again. */
    void languagesListed() {
        refreshSettings();
        if (languageStep != null) languageStep.listed();
    }

    /** This language is doing something else now. */
    void languageRow(String tag) {
        if (settings != null) settings.changed(tag);
        if (languageStep != null) languageStep.changed(tag);
    }

    /** Whether a screen to choose a language on is up. */
    boolean choosesLanguage() {
        return page == SettingsScreen.LANGUAGE || setupUp && !setupClosedOnce();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (!ready) return;
        syncLocale();
        // The density can change with no change of size, or after it.
        refit();
        applyThemeIfAuto();
    }

    /** The periodic theme check: only Auto has a theme that can change with the time of day or the sun. */
    private void applyThemeIfAuto() {
        if (!DayNight.AUTO.equals(Choices.theme(this))) return;
        applyTheme();
    }

    /**
     * Switch to the theme that should be active, if it differs. The user's files are read again, so a replaced one is
     * picked up, and, when Home is up or waited for, the custom cards its layout names are checked, both off the main
     * thread; then the background is redrawn and what is shown rebuilt.
     */
    void applyTheme() {
        if (DayNight.dark(this) == Theme.dark) return;
        checkCards(homeCards.mark, true);
    }

    /**
     * Off the main thread, check the custom cards Home's layout names, when Home is up or waited for, having first read
     * the user's files again for a theme switch, {@code look}. While shared storage is gone the files read before are
     * kept, and all of it is read again once it is back. Then Home is shown with them, or the theme switched. When
     * {@code mark} is no longer the newest they are dropped: only the theme is still switched, and Home checks them again.
     */
    private void checkCards(final int mark, final boolean look) {
        final Context app = getApplicationContext();
        final int w = windowW(), h = windowH();
        final boolean forHome = screen == Shell.HOME || homeCards.waiting;
        final float s = scale();
        new Thread(() -> {
            boolean there = CustomCards.storageMounted();
            if (look && there) Look.preload(app);
            Map<String, CardStore.Loaded> cards = HomeScreen.check(app, forHome ? Look.layout(app, w, h, s) : null);
            runOnUiThread(() -> {
                boolean newest = mark == homeCards.mark;
                if (look) themeLoaded(newest ? cards : null);
                else if (newest) showHome(cards);
            });
            if (!there) storage.again();
        }, "look").start();
    }

    /** The files for a theme switch are read and {@code cards} checked, or null: switch, if the theme still differs. */
    private void themeLoaded(Map<String, CardStore.Loaded> cards) {
        if (isDestroyed() || DayNight.dark(this) == Theme.dark) return;
        takeLook();
        rebuild(cards);
    }

    /**
     * The navigation bar takes the theme's ground colour, and the back, home and recents icons are white, so they would
     * vanish into a light one. Android 8.0 and up can draw dark icons on a light bar, which keeps the bar colour; older
     * versions cannot, so there the bar is black, which keeps the white icons readable. A dark ground colour keeps the
     * bar and the white icons, by day too, and the other system UI flags are left alone. Whether the colour is light is
     * read from its green, which carries most of a colour's brightness.
     */
    private void windowColors() {
        boolean light = (Theme.GROUND >> 8 & 0xFF) > 127;
        boolean canDarkenIcons = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O;
        getWindow().setBackgroundDrawable(new ColorDrawable(Theme.GROUND));
        getWindow().setNavigationBarColor(light && !canDarkenIcons ? getColor(android.R.color.black) : Theme.GROUND);
        if (!canDarkenIcons) return;
        View decor = getWindow().getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (light) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        if (flags != decor.getSystemUiVisibility()) decor.setSystemUiVisibility(flags);
    }

    void askLocation() {
        if (locationBlocked) {
            Env.start(this, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
    }

    /**
     * Read the grants the first-run card asks for, off the UI thread because on some units the home screen check starts
     * a process, then put the card up, show the grants on it, or remember them.
     */
    private void checkSetup() {
        final Context app = getApplicationContext();
        new Thread(() -> {
            final int now = FirstRunCard.grants(app);
            runOnUiThread(() -> setupRead(now));
        }, "first-run").start();
    }

    private void setupRead(int now) {
        if (isDestroyed()) return;
        grants = now;
        if (setupUp) {
            if (setup != null) setup.refresh(now);
            return;
        }
        SharedPreferences p = FirstRunCard.prefs(this);
        boolean done = setupClosedOnce();
        int had = p.getInt("had", 0);
        if (FirstRun.show(done, had, now)) {
            setupUp = true;
            showSetup();
        } else if ((had | now) != had) {
            p.edit().putInt("had", had | now).apply();
        }
    }

    /**
     * Put the first start over the whole window, over the stage and a Home that fills the window and reaches past it; a
     * rebuilt stage gets a new one. At the first start of all the language comes before the first-run card.
     */
    private void showSetup() {
        if (stage == null) return;
        dropSetup();
        if (FirstRun.asksLanguage(setupClosedOnce(), AppLanguages.get(this).chosen())) {
            languageStep = new LanguageStep(this, this::showSetup);
            root.addView(languageStep);
            return;
        }
        setup = new FirstRunCard(this);
        root.addView(setup);
        setup.refresh(grants);
    }

    private void dropSetup() {
        if (setup != null) root.removeView(setup);
        if (languageStep != null) root.removeView(languageStep);
        setup = null;
        languageStep = null;
    }

    /** What the first start has over the window now: the language step, the first-run card, or null once it is closed. */
    private FrameLayout setupStep() {
        return languageStep != null ? languageStep : setup;
    }

    private boolean setupClosedOnce() {
        return FirstRunCard.prefs(this).getBoolean("done", false);
    }

    /** Make home screen on the first-run card. */
    void setupHome() {
        Units.get(this).makeDefaultHome(this, () -> {
            refreshSettings();
            checkSetup();
        });
    }

    /** Done on the first-run card: remember the grants as they are now, and take the card down. */
    void setupDone() {
        FirstRunCard.prefs(this).edit().putBoolean("done", true).putInt("had", grants).apply();
        setupUp = false;
        dropSetup();
        dialogs.pause();
    }

    /** The window's size in pixels, or the display's while the window has none yet. */
    private int windowW() {
        return root.getWidth() > 0 ? root.getWidth() : getResources().getDisplayMetrics().widthPixels;
    }

    private int windowH() {
        return root.getHeight() > 0 ? root.getHeight() : getResources().getDisplayMetrics().heightPixels;
    }

    /** Pixels per unit in the window as it is now. */
    private float scale() {
        return LayoutFile.scale(windowW(), windowH(), getResources().getDisplayMetrics().density);
    }

    /** Whether the stage is laid out, for the window as it is now, and up to date. */
    private boolean fits() {
        return stage != null && !stale && builtW == windowW() && builtH == windowH() && Env.s == scale();
    }

    /** Build what is up again when it no longer fits the window: its size or its density changed. */
    private void refit() {
        if (!fits()) build(screen, null);
    }

    /**
     * Lay the stage out again and show screen {@code s} on it, building only that: once at start, again only if the
     * size or scale changes, or when a setting changes how the views are built. The other screens are built on first
     * visit. {@code cards} are the custom cards just checked, or null. While Home waits for a check behind another
     * screen, that screen is laid out again now, and the cards are checked again for the Home to come.
     */
    private void build(int s, Map<String, CardStore.Loaded> cards) {
        if (!ready || isDestroyed()) return;
        if (s == Shell.HOME) {
            showHome(cards);
            return;
        }
        layStage(s);
        show(s);
        if (homeCards.waiting) showHome(null);
    }

    /**
     * A new, empty stage for the window as it is now. What stays up keeps its place: Settings its scroll position, and
     * All Apps its tab, page and search text. An open dialog closes, as it is in the look and language of the old one.
     */
    private void layStage(int s) {
        float scrolled = stage != null && screen == Shell.SETTINGS && settings != null ? settings.position() : 0;
        AppsScreen visited = s == Shell.APPS && apps != null && apps.visited() ? apps : null;
        dialogs.close();
        builtW = windowW();
        builtH = windowH();
        stale = false;
        Stage.init(builtW, builtH, getResources().getDisplayMetrics().density);
        Theme.fit();
        Stage.rtl = Env.rtl(this);
        dropHome();
        if (stage != null) root.removeView(stage);
        dropSetup();
        dropArcade();
        dropSideShell();
        dropApps();
        dropSettings();
        placeShell();
        stage = Stage.on(root);
        if (s == Shell.SETTINGS) ensureSettings(scrolled);
        if (visited != null) {
            ensureApps();
            apps.resume(visited);
        }
        if (setupUp) showSetup();
        dialogs.pause();
    }

    /**
     * Show Home, the only way to it. One that is built and up to date is shown at once. Otherwise it is built, with
     * {@code cards}, which may be null, when they cover the custom cards its layout names: at once for a layout that
     * names none. When they do not, those cards are checked off the main thread first, and this is run again with them;
     * until then what is up stays up, the plain backdrop at start. Asked again meanwhile, only the newest check counts.
     */
    private void showHome(Map<String, CardStore.Loaded> cards) {
        boolean fits = fits();
        if (!fits || home == null || homeDirty) {
            LayoutFile f = Look.layout(this, windowW(), windowH(), scale());
            if (!HomeCards.covers(f, cards)) {
                checkCards(homeCards.ask(), false);
                return;
            }
            if (fits) dropHome();
            else layStage(Shell.HOME);
            buildHome(f, cards);
            Log.i(TAG, "Home built");
        }
        homeCards.end();
        show(Shell.HOME);
    }

    /** Take the side of the screen a start shell stands on from the settings. */
    private void placeShell() {
        right = Choices.sidebarRight(this);
        atEnd = right != Stage.rtl;
    }

    /**
     * Build Home from layout {@code f}, with {@code cards} checked: a format 2 Home fills the window under the stage,
     * and a format 1 Home goes on the stage. Its cards go up once the window is attached: at once when it already is,
     * as it usually is by the time the start files are loaded, or else right after it attaches and still before it is
     * drawn, so each card is attached as it is added and one that throws is left out.
     */
    private void buildHome(LayoutFile f, Map<String, CardStore.Loaded> cards) {
        final HomeScreen built = new HomeScreen(this, f, this, atEnd, Stage.screenW, cards);
        if (f != null && f.format == LayoutFile.GRID) {
            built.setLayoutDirection(Stage.rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            root.addView(built, 0, new FrameLayout.LayoutParams(Env.px(Stage.screenW), Env.px(Stage.screenH)));
        } else {
            Stage.add(stage, built, 0, 0, Stage.W, Stage.H);
        }
        home = built;
        if (stage.isAttachedToWindow()) {
            home.fill();
        } else {
            root.getViewTreeObserver().addOnWindowAttachListener(new ViewTreeObserver.OnWindowAttachListener() {
                @Override public void onWindowAttached() {
                    root.getViewTreeObserver().removeOnWindowAttachListener(this);
                    if (built == home) built.fill();
                }

                @Override public void onWindowDetached() {
                }
            });
        }
        home.setVisibility(View.GONE);
    }

    /** Take Home off, from the window or the stage, wherever its layout put it. */
    private void dropHome() {
        if (home != null) ((ViewGroup) home.getParent()).removeView(home);
        home = null;
        homeDirty = false;
    }

    /** Build All Apps, if it is not built yet, on first visit, in what the shell leaves of the window. */
    private void ensureApps() {
        if (apps != null) return;
        LayoutFile f = layoutUsed();
        boolean tile = Choices.arcade(this) && !HomeScreen.shellItems(this, f).contains(LayoutFile.ARCADE);
        RectF at = besideShell(f);
        float in = startGap(f) - LayoutFile.GAP;
        if (right) at.right -= in;
        else at.left += in;
        apps = new AppsScreen(this, at.width(), at.height(), tile ? () -> go(Shell.ARCADE) : null);
        apps.setVisibility(View.GONE);
        overStage(apps, at.left, at.top, at.width(), at.height());
    }

    private void dropApps() {
        if (apps != null) root.removeView(apps);
        apps = null;
    }

    /**
     * What the shell leaves of the window, in its units, with x from the left in every language: beside a format 2
     * shell, or the stage under a format 1 Home's shell.
     */
    private RectF besideShell(LayoutFile f) {
        if (f != null && f.format == LayoutFile.GRID) {
            LayoutFile.Card a = f.area;
            float x = right ? Stage.screenW - a.x - a.w : a.x;
            return new RectF(x, a.y, x + a.w, a.y + a.h);
        }
        float s = Stage.scale(), x = (Stage.screenW - Stage.W * s) / 2, y = (Stage.screenH - Stage.H * s) / 2;
        return new RectF(x, y + LayoutFile.TOP_DEPTH * s, Stage.screenW - x, Stage.screenH - y);
    }

    /**
     * How far from the shell All Apps and Settings start: as far as Home's cards do, or beside a start shell at the
     * theme's content edge where that is further in.
     */
    private float startGap(LayoutFile f) {
        if (f == null || f.format != LayoutFile.GRID || !LayoutFile.START.equals(f.shell.id)) return LayoutFile.GAP;
        return Math.max(LayoutFile.GAP, Look.theme(this).contentEdge * Stage.scale() - f.shellDepth());
    }

    /**
     * Build Settings, if it is not built yet, on first visit, starting at this scroll position. It fills what the shell
     * leaves of the window.
     */
    private void ensureSettings(float startAt) {
        if (settings != null) return;
        LayoutFile f = layoutUsed();
        RectF at = besideShell(f);
        float gap = LayoutFile.GAP, near = startGap(f);
        settings = new SettingsScreen(this, at.width(), at.height(), atEnd ? gap : near, atEnd ? near : gap, startAt);
        // So that its Language page has them all when it opens.
        AppLanguages.get(this).prepare();
        overStage(settings, at.left, at.top, at.width(), at.height());
        settings.setVisibility(View.GONE);
    }

    /**
     * Build the side shell, if it is not built yet, on first visit away from Home: the shell Home has, where Home has
     * it. A format 2 shell goes over the window in window units, just above the stage and under the first-run card,
     * a start shell on the physical side the menu position names; a format 1 Home's shell goes across the top of the
     * stage.
     */
    private void ensureSideShell() {
        if (sideShell != null) return;
        LayoutFile f = Look.layout(this, builtW, builtH);
        LayoutFile.Card at = HomeScreen.shell(f);
        sideShell = new Shell(this, this, at.id, HomeScreen.shellItems(this, f), at.w, at.h);
        if (f == null || f.format != LayoutFile.GRID) {
            Stage.add(stage, sideShell, at.x, at.y, at.w, at.h);
        } else {
            boolean far = right && LayoutFile.START.equals(at.id);
            overStage(sideShell, far ? Stage.screenW - at.x - at.w : at.x, at.y, at.w, at.h);
        }
        sideShell.setVisibility(View.GONE);
    }

    /** Put a view over the window in window units, just above the stage; x is from the left in every language. */
    private void overStage(View v, float x, float y, float w, float h) {
        v.setLayoutDirection(Stage.rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Env.px(w), Env.px(h), Gravity.LEFT | Gravity.TOP);
        lp.leftMargin = Env.px(x);
        lp.topMargin = Env.px(y);
        root.addView(v, root.indexOfChild(stage) + 1, lp);
    }

    /**
     * Build the arcade, if it is not up, with the game that was open when it was taken off to be built again. It fills
     * what the shell leaves of the window. Never while Broady is hidden.
     */
    private void ensureArcade() {
        if (arcade != null) return;
        RectF at = besideShell(layoutUsed());
        arcade = new ArcadeHost(this, at.width(), at.height(), game);
        overStage(arcade, at.left, at.top, at.width(), at.height());
    }

    /** Take the arcade off, if it is up, which ends the game in it. */
    private void dropArcade() {
        if (arcade == null) return;
        game = arcade.open();
        root.removeView(arcade);
        arcade = null;
    }

    /** Take the side shell off, from the window or the stage, wherever it was put. */
    private void dropSideShell() {
        if (sideShell != null) ((ViewGroup) sideShell.getParent()).removeView(sideShell);
        sideShell = null;
    }

    /** The menu position choice from Settings: it moves a start shell, on Home and on the other screens. */
    void changeShellSide(boolean right) {
        if (right == Choices.sidebarRight(this)) return;
        Choices.setSidebarRight(this, right);
        rebuildSideScreens();
        rebuildHome();
    }

    /**
     * Drop All Apps, Settings and the side shell for a setting only they show. Settings, which is up, and the shell are
     * built again now, and All Apps on its next visit.
     */
    private void rebuildSideScreens() {
        dropApps();
        dropSideShell();
        placeShell();
        rebuildSettings(settings.position());
    }

    private void dropSettings() {
        if (settings != null) root.removeView(settings);
        settings = null;
    }

    /** Show every choice and status as it is now on whichever Settings is built. */
    void refreshSettings() {
        if (settings != null) settings.refresh();
    }

    /** Build Settings again while it is up, at this scroll position, for a page of it or a change to its own rows. */
    private void rebuildSettings(float at) {
        dropSettings();
        ensureSettings(at);
        show(screen);
        dialogs.pause();
    }

    /**
     * The speedometer choice from Settings: shown in km/h or mph, or off, which keeps the unit chosen before. Only Home
     * holds the speed panel, so only Home is built again, and Settings stays up as it is.
     */
    void changeSpeed(boolean show, boolean kmh) {
        boolean same = show == Choices.showSpeed(this) && (!show || kmh == Choices.speedKmh(this));
        Choices.setShowSpeed(this, show);
        if (show) Choices.setSpeedKmh(this, kmh);
        if (same) return;
        refreshSettings();
        rebuildHome();
    }

    /**
     * The Advanced switch in Settings. Off, it ends developer mode, and Home is built without its custom cards; their
     * files, approvals and settings stay for when it is on again.
     */
    void changeAdvanced(boolean on) {
        if (on == Choices.advanced(this)) return;
        Choices.setAdvanced(this, on);
        if (!on) CustomCards.setDeveloperMode(false);
        rebuildSideScreens();
        rebuildHome();
    }

    /** The Arcade switch in Settings: the way into it, in the shell or among All Apps, comes or goes. */
    void changeArcade(boolean on) {
        if (on == Choices.arcade(this)) return;
        Choices.setArcade(this, on);
        rebuildSideScreens();
        rebuildHome();
    }

    /** Settings goes to one of its pages, or back to the first one, where that was left. */
    void showPage(int p) {
        if (page == SettingsScreen.ROWS) rowsAt = settings.position();
        page = p;
        rebuildSettings(p == SettingsScreen.ROWS ? rowsAt : 0);
        if (p == SettingsScreen.LANGUAGE) languages.look();
    }

    /** The layout Home uses in the window as it is now, or null when none loads. */
    LayoutFile layoutUsed() {
        return Look.layout(this, builtW, builtH);
    }

    /** Whether a layout is seen mirrored on Home: by its place at the end edge, by the language, but not by both. */
    boolean mirrors(LayoutFile f) {
        return f != null && f.mirrored(atEnd) != Stage.rtl;
    }

    /** The picker for a Home layout, for the window as it is now, with tiles {@code tileW} units wide. */
    LayoutPicker layoutPicker(float tileW) {
        return layoutPicker(tileW, Sample.tileHeight(tileW));
    }

    /** The same with tiles of any height: their pictures fill them. */
    LayoutPicker layoutPicker(float tileW, float tileH) {
        return new LayoutPicker(this, builtW, builtH, tileW, tileH);
    }

    /**
     * A layout picked on the first-run card or in Settings, as {@link Look#pick} takes it: every screen is laid out
     * around its shell again.
     */
    void changeLayout(String pick) {
        if (Look.pick(this, pick)) rebuild();
    }

    /**
     * Something only Home shows changed: it is built again now if it is up or about to be, else on the next visit. One
     * that is up stays up until the new one is built.
     */
    private void rebuildHome() {
        homeDirty = true;
        if (screen == Shell.HOME || homeCards.waiting) showHome(null);
        else dropHome();
    }

    /** The text size choice from Settings. */
    void changeTextSize(String size) {
        if (size.equals(Choices.textSize(this))) return;
        Choices.setTextSize(this, size);
        changeLook();
    }

    /** The reduced motion choice from Settings. */
    void changeMotion(boolean on) {
        if (on == Choices.reducedMotion(this)) return;
        Choices.setReducedMotion(this, on);
        changeLook();
    }

    /** The high-contrast choice from Settings. */
    void changeContrast(boolean on) {
        if (on == Choices.highContrast(this)) return;
        Choices.setHighContrast(this, on);
        changeLook();
    }

    /** Rebuild the screen that is up, and refresh Settings when it is built; hidden screens build fresh on visit. */
    private void rebuild() {
        rebuild(null);
    }

    /** The same, with the custom cards already checked for Home, or null. */
    private void rebuild(Map<String, CardStore.Loaded> cards) {
        stale = true;
        build(screen, cards);
        if (settings != null) settings.refresh();
    }

    /**
     * Show a screen, building it first when it is not built or not up to date. Going anywhere else ends a wait for
     * Home; asking for Home again while it waits changes nothing, and asking for the arcade in a game goes to its list.
     */
    @Override public void go(int s) {
        if (!ready) {
            screen = s;
        } else if (s == Shell.HOME) {
            if (!homeCards.waiting) showHome(null);
        } else {
            homeCards.end();
            if (s == Shell.ARCADE && arcade != null) arcade.back();
            else if (fits()) show(s);
            else build(s, null);
        }
    }

    /** Put screen {@code s} up on the stage as it is, building it on its first visit; Home is built already. */
    private void show(int s) {
        long began = SystemClock.uptimeMillis();
        boolean opened = s == Shell.APPS && screen != s, left = screen == Shell.APPS && screen != s;
        if (s != Shell.APPS && apps != null) apps.hideKeyboard();
        // Settings opens on its first page, so another one goes when it is left.
        if (s != Shell.SETTINGS && page != SettingsScreen.ROWS) {
            page = SettingsScreen.ROWS;
            dropSettings();
        }
        if (s == Shell.ARCADE) {
            if (started) ensureArcade();
        } else {
            dropArcade();
            game = null;
        }
        // Home carries its shell in its layout; the other screens carry the side shell.
        if (s == Shell.APPS) ensureApps();
        if (s == Shell.SETTINGS) ensureSettings(0);
        if (s != Shell.HOME) ensureSideShell();
        if (s == Shell.SETTINGS && screen != s) settings.toTop();
        screen = s;
        if (home != null) home.setVisibility(s == Shell.HOME ? View.VISIBLE : View.GONE);
        if (apps != null) apps.setVisibility(s == Shell.APPS ? View.VISIBLE : View.GONE);
        if (settings != null) settings.setVisibility(s == Shell.SETTINGS ? View.VISIBLE : View.GONE);
        if (sideShell != null) {
            sideShell.setVisibility(s != Shell.HOME ? View.VISIBLE : View.GONE);
            sideShell.select(s);
        }
        if (s == Shell.SETTINGS) settings.refresh();
        if (opened) apps.began = began;
        if (left) Apps.letGoUnused();
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        front = this;
        Tiles.shown();
        Apps.shown();
        if (ready) Loc.get(this).start(this);
    }

    /**
     * Hidden. Android sends {@link #onTrimMemory} with {@code TRIM_MEMORY_UI_HIDDEN} only once the process has dropped
     * to the background, and the notification listener, once it has access, keeps the process above that while Home
     * is hidden; so letting go starts here.
     */
    @Override protected void onStop() {
        started = false;
        if (front == this) front = null;
        if (ready) Loc.get(this).stop(this);
        letGo();
        super.onStop();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_UI_HIDDEN && !started) letGo();
        else if (level >= TRIM_MEMORY_RUNNING_LOW && started) {
            Log.i(TAG, "memory is low: let go of " + Tiles.trim() + " map tiles");
        }
    }

    /**
     * Free what only showing needs while Broady is hidden: the map tiles in memory, the map's tile requests and open
     * downloads, and the pixels of the app icons. When Home is shown again, the map asks for its tiles again from the
     * disk cache or Broady's folder, and each icon is decoded again as it is drawn. Android itself drops the drawn frames of a
     * hidden window, and the cards and All Apps stop their own timers when they are no longer seen
     * (onVisibilityAggregated). The arcade is taken off whole, with the game in it; {@link #resume} builds it again.
     * Only that goes with an activity another one replaced, as Broady is not hidden then.
     */
    private void letGo() {
        dropArcade();
        if (front != null) return;
        int tiles = Tiles.letGo(), icons = Apps.letGo();
        Log.i(TAG, "hidden: let go of " + tiles + " map tiles and " + icons + " app icons");
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (ready) resume();
    }

    /**
     * In front with the start files loaded: follow what changed meanwhile, start the GPS if it could not start before,
     * and the media watch, check the grants. The GPS runs from {@link #onStart} to {@link #onStop}: Home and its speed
     * are still seen behind a small window, which only pauses Broady.
     */
    private void resume() {
        syncLocale();
        applyThemeIfAuto();
        if (screen == Shell.ARCADE && arcade == null && !homeCards.waiting) go(Shell.ARCADE);
        Loc.get(this).start(this);
        Media.get(this).start();
        if (settings != null) settings.refresh();
        checkSetup();
    }

    @Override protected void onPause() {
        resumed = false;
        super.onPause();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // The HOME button pressed while the launcher is already in front: go back to the Home screen.
        if (!Intent.ACTION_MAIN.equals(i.getAction()) || !i.hasCategory(Intent.CATEGORY_HOME)) return;
        dialogs.close();
        go(Shell.HOME);
    }

    @Override public Dialogs dialogs() {
        return dialogs;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        return dialogs.ignores(e) || super.dispatchTouchEvent(e);
    }

    @Override public void onBackPressed() {
        if (page != SettingsScreen.ROWS) showPage(SettingsScreen.ROWS);
        else if (screen != Shell.HOME && (arcade == null || !arcade.back())) go(Shell.HOME);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code == HomeSwitch.REQ_ROLE) HomeSwitch.roleRefused = !Units.get(this).isDefaultHome(this);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        // Refused with "Don't ask again", or by a policy: Android shows no dialog any more, but app info still can.
        locationBlocked = code == REQ_LOC && results.length > 0 && !Loc.allowed(this)
                && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION);
        // Broady is still started behind Android's dialog: ask again with what was just granted.
        Loc.get(this).stop(this);
        Loc.get(this).start(this);
        if (settings != null) settings.refresh();
    }
}
