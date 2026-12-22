package io.github.eatheun.broady;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

import java.util.Locale;

import io.github.eatheun.broady.cards.Clock;
import io.github.eatheun.broady.cards.TopStrip;
import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Ui;

/**
 * The one and only HOME activity. The three screens (Home, All Apps, Settings) and the sidebar live on a single
 * 1280x720 "stage" scaled to the screen; switching screens only changes visibility, without opening a new Activity.
 */
public final class HomeActivity extends Activity implements Sidebar.Nav, TopStrip.Nav {
    static final int REQ_LOC = 1;
    /** The gap between the content and the screen edge on the side away from the menu bar. */
    private static final float FAR_EDGE = 24;

    private FrameLayout root, stage;
    private Sidebar sidebar;
    private TopStrip strip;
    private HomeScreen home;
    private AppsScreen apps;
    private SettingsScreen settings;
    private int screen = Sidebar.HOME, builtW, builtH;
    /** A custom card file changed while another screen was up; rebuild Home when it comes back. */
    private boolean customDirty;
    /** The locale the resources point at now, and the unit's own locale the screens were built for. */
    private Locale shown, unit;

    /** The Auto theme: check every minute whether it is time to switch between light and dark. */
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            applyTheme();
        }
    };

    /**
     * Until the first fix the Auto theme follows the clock; check it again as soon as that fix comes, so it follows the
     * sun from then on. Later fixes wait for the check every minute.
     */
    private final Loc.Listener firstFix = new Loc.Listener() {
        @Override public void onLocation(Location l) {
            Loc.get(HomeActivity.this).remove(this);
            applyTheme();
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Recovery first: repeated crashes soon after start turn every custom file off before any card is built.
        CustomCards.startup(this);
        CustomCards.hotReload = this::refreshCustomCards;
        applyLocale();
        Ui.loadDisplay(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        // The theme and the Home layout are read here, from a file the user may have replaced, and again only when the
        // day or night theme changes: nothing looks at a file while a screen is drawn.
        Ui.theme(Look.theme(this), Ui.wantDark(this));
        windowColors();
        root = new FrameLayout(this) {
            @Override protected void onSizeChanged(final int w, final int h, int ow, int oh) {
                super.onSizeChanged(w, h, ow, oh);
                if (w > 0 && h > 0) post(() -> build(w, h));
            }
        };
        setContentView(root);
        registerReceiver(tick, Clock.filter());
        Loc.get(this).add(firstFix);
        if (!Loc.allowed(this)) askLocation();
    }

    @Override protected void onDestroy() {
        unregisterReceiver(tick);
        Loc.get(this).remove(firstFix);
        CustomCards.hotReload = null;
        super.onDestroy();
    }

    /** A custom card file changed: rebuild Home so the new version is checked and shown. */
    void refreshCustomCards() {
        if (stage == null) return;
        if (screen != Sidebar.HOME) {
            customDirty = true;
            return;
        }
        customDirty = false;
        rebuild();
    }

    /** Custom files were switched on or off in Settings: read the look again and rebuild every screen. */
    void customFilesSwitched() {
        Ui.theme(Look.theme(this), Ui.wantDark(this));
        windowColors();
        customDirty = false;
        rebuild();
    }

    /** The theme choice from Settings (Ui.LIGHT / DARK / AUTO). */
    void changeTheme(String t) {
        Ui.setThemePref(this, t);
        applyTheme();
        if (settings != null) settings.refresh();
    }

    /** Point the resources at the chosen language so every string resolves in it. Android 10, no libraries. */
    private void applyLocale() {
        shown = Env.locale(this);
        unit = Ui.unitLocale();
        Configuration config = new Configuration(getResources().getConfiguration());
        config.setLocale(shown);
        getResources().updateConfiguration(config, getResources().getDisplayMetrics());
    }

    /**
     * The system overwrites the resources on every configuration change, so point them at the language again. When the
     * language or the unit's own locale is a different one, sort the apps again and rebuild every screen.
     */
    private void syncLocale() {
        Locale shownBefore = shown, unitBefore = unit;
        applyLocale();
        if (shown.equals(shownBefore) && unit.equals(unitBefore)) return;
        Apps.get(this).reload();
        rebuild();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        syncLocale();
        applyTheme();
    }

    /** The language choice from Settings. */
    void changeLanguage(String lang) {
        Env.setLangPref(this, lang);
        syncLocale();
        if (settings != null) settings.refresh();
    }

    /** Switch to the theme that should be active, if it differs: redraw the background and rebuild every screen. */
    void applyTheme() {
        boolean d = Ui.wantDark(this);
        if (d == Ui.dark) return;
        Look.reload();
        Ui.theme(Look.theme(this), d);
        windowColors();
        if (stage != null) {
            builtW = builtH = 0;
            build(root.getWidth(), root.getHeight());
        }
    }

    /**
     * The light themes - beige normally, white with high contrast - have a light navigation bar, and the back, home
     * and recents icons are white too, so they would vanish into it. Android 8.0 and up can draw dark icons on a
     * light bar, which keeps the bar colour; older versions cannot, so there both light looks get the black bar that
     * keeps the white icons readable. The dark themes keep the bar and icons they have, and the other system UI
     * flags are left alone.
     */
    private void windowColors() {
        boolean light = !Ui.dark;
        boolean canDarkenIcons = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O;
        getWindow().setBackgroundDrawable(new ColorDrawable(Ui.WINDOW));
        getWindow().setNavigationBarColor(light && !canDarkenIcons ? 0xFF000000 : Ui.WINDOW);
        if (!canDarkenIcons) return;
        View decor = getWindow().getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (light) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        if (flags != decor.getSystemUiVisibility()) decor.setSystemUiVisibility(flags);
    }

    void askLocation() {
        requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
    }

    /** Rebuild the whole interface for this screen size (once at start, again only if the size changes). */
    private void build(int w, int h) {
        if (w == builtW && h == builtH) return;
        builtW = w;
        builtH = h;
        float scrolled = stage != null && screen == Sidebar.SETTINGS ? settings.position() : 0;
        Ui.init(w, h);
        Ui.layoutRtl = Ui.rtl(this);
        if (stage != null) root.removeView(stage);
        stage = new FrameLayout(this);
        // Right-to-left languages mirror the whole stage.
        stage.setLayoutDirection(Ui.layoutRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        root.addView(stage, new FrameLayout.LayoutParams(Env.px(Ui.W), Env.px(Ui.H), Gravity.CENTER));
        // The screen is laid out for the sidebar at the start edge (content starts at the theme's content edge, 128 in
        // the built-in theme). Sidebar at the end edge: shift the content towards the start so it starts 24 from the
        // edge (24..1152 in the built-in theme) and put the sidebar at the other edge, keeping the same margins and
        // gaps. The choice is a physical side, and the start edge is on the right in a right-to-left language.
        boolean right = Ui.sidebarRight(this), atEnd = right != Ui.layoutRtl;
        float off = atEnd ? FAR_EDGE - Ui.contentEdge : 0;
        // Home has no side menu: its menu is the strip across the top, so Home uses the whole width.
        home = Ui.add(stage, new HomeScreen(this), 0, 0, Ui.W, Ui.H);
        home.fill(w, h);
        apps = Ui.add(stage, new AppsScreen(this, this), off, 0, Ui.W, Ui.H);
        settings = Ui.add(stage, new SettingsScreen(this, scrolled), off, 0, Ui.W, Ui.H);
        float side = Ui.sidebarWidth;
        sidebar = Ui.add(stage, new Sidebar(this, this, right), atEnd ? Ui.W - side : 0, 0, side, Ui.H);
        strip = Ui.add(stage, new TopStrip(this, this), 20, 18, 1240, 74);
        go(screen);
    }

    /** The menu position choice from Settings. */
    void changeSidebar(boolean right) {
        if (right == Ui.sidebarRight(this)) return;
        Ui.setSidebarRight(this, right);
        builtW = builtH = 0;
        build(root.getWidth(), root.getHeight());
    }

    /** The show/hide speedometer choice from Settings. */
    void changeSpeed(boolean show) {
        if (show == Ui.showSpeed(this)) return;
        Ui.setShowSpeed(this, show);
        builtW = builtH = 0;
        build(root.getWidth(), root.getHeight());
    }

    /** The speed unit choice from Settings: rebuild so the speedometer reads in the new unit. */
    void changeSpeedUnit(boolean kmh) {
        Ui.setSpeedUnitKmh(this, kmh);
        rebuild();
    }

    /** The text size choice from Settings. */
    void changeTextSize(String size) {
        Ui.setTextScale(this, size);
        Ui.fontScale = Ui.textScale(this);
        rebuild();
    }

    /** The reduced motion choice from Settings. */
    void changeMotion(boolean on) {
        Ui.setReducedMotion(this, on);
        Ui.reduceMotion = on;
        rebuild();
    }

    /** The high-contrast choice from Settings: recompute the theme colours and rebuild every screen. */
    void changeContrast(boolean on) {
        Ui.setHighContrast(this, on);
        Ui.contrast = on;
        Ui.theme(Look.theme(this), Ui.wantDark(this));
        windowColors();
        if (stage != null) {
            builtW = builtH = 0;
            build(root.getWidth(), root.getHeight());
        }
        if (settings != null) settings.refresh();
    }

    /** Rebuild every screen and refresh Settings; used when a setting changes how the views are built. */
    private void rebuild() {
        if (stage != null) {
            builtW = builtH = 0;
            build(root.getWidth(), root.getHeight());
        }
        if (settings != null) settings.refresh();
    }

    @Override public void go(int s) {
        if (stage == null) {
            screen = s;
            return;
        }
        if (s != Sidebar.APPS) apps.hideKeyboard();
        if (s == Sidebar.SETTINGS && screen != s) settings.scrollTo(0, 0);
        screen = s;
        home.setVisibility(s == Sidebar.HOME ? View.VISIBLE : View.GONE);
        apps.setVisibility(s == Sidebar.APPS ? View.VISIBLE : View.GONE);
        settings.setVisibility(s == Sidebar.SETTINGS ? View.VISIBLE : View.GONE);
        if (s == Sidebar.SETTINGS) settings.refresh();
        // Home carries its menu across the top; the other two screens keep the side menu.
        boolean onHome = s == Sidebar.HOME;
        strip.setVisibility(onHome ? View.VISIBLE : View.GONE);
        sidebar.setVisibility(onHome ? View.GONE : View.VISIBLE);
        sidebar.select(s);
        if (s == Sidebar.HOME && customDirty) refreshCustomCards();
    }

    @Override protected void onResume() {
        super.onResume();
        syncLocale();
        applyTheme();
        Loc.get(this).start();
        Media.get(this).start();
        if (settings != null) settings.refresh();
    }

    @Override protected void onPause() {
        Loc.get(this).stop();
        super.onPause();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // The HOME button pressed while the launcher is already in front: go back to the Home screen.
        if (Intent.ACTION_MAIN.equals(i.getAction()) && i.hasCategory(Intent.CATEGORY_HOME)) go(Sidebar.HOME);
    }

    @Override public void onBackPressed() {
        if (screen != Sidebar.HOME) go(Sidebar.HOME);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        Loc.get(this).start();
        if (settings != null) settings.refresh();
    }
}
