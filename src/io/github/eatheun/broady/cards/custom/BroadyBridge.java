package io.github.eatheun.broady.cards.custom;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import java.util.List;

import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.core.Weather;
import io.github.eatheun.broady.ui.Ui;
import io.github.eatheun.broady.units.LocalAdb;
import io.github.eatheun.broady.units.Units;

/**
 * The {@code broady} object a card's JavaScript talks to, one method group per permission. Every method checks
 * {@link BridgeRules} afresh on every call, from the card's own permission list, the approval for these exact
 * files, and whether USB debugging is on, so a card can never reach further than the user approved. A denied call
 * returns an error object or {@code false}, never throws into the page, and nothing here is exposed until the
 * card is on screen and approved (or developer mode is on).
 *
 * <p>Getters return JSON strings; actions return {@code true} when they ran. {@link #systemCommand} is the one
 * exception: it returns a request id and the result comes back as a {@code broadyResult(id, ok, output)} call
 * into the page, because a shell command over the unit's own ADB takes seconds. It runs only with its separate
 * approval and only while USB debugging is on.
 */
public final class BroadyBridge {
    private static final int MAX_COMMAND = 256;

    private final Activity activity;
    private final CustomCards.Loaded loaded;
    private final Handler main = new Handler(Looper.getMainLooper());
    private WebView web;
    private int nextId;

    BroadyBridge(Activity activity, CustomCards.Loaded loaded) {
        this.activity = activity;
        this.loaded = loaded;
    }

    void attach(WebView web) {
        this.web = web;
    }

    /** Whether this call may run. The state is gathered fresh, so a file change or a recovery switch is seen now. */
    private BridgeRules.Decision allow(String permission) {
        return BridgeRules.check(CustomCards.state(activity, loaded), permission);
    }

    private static String denied(BridgeRules.Decision d) {
        return "{\"error\":\"denied\",\"reason\":\"" + d.name().toLowerCase().replace('_', '-') + "\"}";
    }

    // ---------- reading ----------

    /** Current speed in the speed unit {@link #getSpeedUnit} reports, or 0 when there is no GPS fix. */
    @JavascriptInterface public String getSpeed() {
        BridgeRules.Decision d = allow(CardPermissions.SPEED);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        try {
            return "{\"speed\":" + Loc.get(activity).speedKmh() + "}";
        } catch (RuntimeException e) {
            return "{\"error\":\"unavailable\"}";
        }
    }

    @JavascriptInterface public String getSpeedUnit() {
        BridgeRules.Decision d = allow(CardPermissions.SPEED);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        return Ui.speedKmh(activity) ? "\"kmh\"" : "\"mph\"";
    }

    /** What is playing: title, artist, package, position and duration in milliseconds. */
    @JavascriptInterface public String getMusic() {
        BridgeRules.Decision d = allow(CardPermissions.MUSIC);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        try {
            Media m = Media.get(activity);
            return "{\"playing\":" + m.playing() + ",\"title\":" + json(m.title()) + ",\"artist\":" + json(m.artist())
                    + ",\"package\":" + json(m.pkg()) + ",\"position\":" + m.position() + ",\"duration\":" + m.duration() + "}";
        } catch (RuntimeException e) {
            return "{\"error\":\"unavailable\"}";
        }
    }

    /** Current weather: temperature in degrees Celsius (null when unknown), code, city and day or night. */
    @JavascriptInterface public String getWeather() {
        BridgeRules.Decision d = allow(CardPermissions.WEATHER);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        Weather.load(activity);
        return "{\"temperature\":" + (Weather.temp == Weather.NO_TEMP ? "null" : Integer.toString(Weather.temp))
                + ",\"code\":" + Weather.code + ",\"description\":" + json(Weather.descKey())
                + ",\"city\":" + json(Weather.city) + ",\"day\":" + Weather.day + "}";
    }

    /** The last turn instruction from a navigation notification, or {@code active:false} when none is running. */
    @JavascriptInterface public String getNavigation() {
        BridgeRules.Decision d = allow(CardPermissions.NAVIGATION);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        return "{\"active\":" + Nav.active + ",\"primary\":" + json(Nav.primary)
                + ",\"secondary\":" + json(Nav.secondary) + ",\"footer\":" + json(Nav.footer) + "}";
    }

    /** The theme now: whether it is dark, the setting behind it, and the accent colour as {@code #RRGGBB}. */
    @JavascriptInterface public String getTheme() {
        BridgeRules.Decision d = allow(CardPermissions.THEME);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        return "{\"dark\":" + Ui.dark + ",\"setting\":" + json(Ui.themePref(activity))
                + ",\"accent\":\"#" + String.format("%06X", Ui.ACCENT & 0xFFFFFF) + "\"}";
    }

    /** The card itself: its id and title. No permission is needed to know what the card is. */
    @JavascriptInterface public String getCardInfo() {
        return "{\"id\":" + json(loaded.card.id) + ",\"title\":" + json(loaded.card.title) + "}";
    }

    // ---------- actions ----------

    /** Open an installed app by package name. */
    @JavascriptInterface public boolean openApp(String pkg) {
        if (allow(CardPermissions.OPEN_APPS) != BridgeRules.Decision.ALLOW) return false;
        if (!validPackage(pkg)) return false;
        try {
            Apps.App app = Apps.get(activity).find(pkg);
            return app != null && Apps.get(activity).launch(activity, app);
        } catch (RuntimeException e) {
            return false;
        }
    }

    @JavascriptInterface public boolean playPause() {
        return control(CardPermissions.MUSIC_CONTROL, () -> Media.get(activity).playPause());
    }

    @JavascriptInterface public boolean next() {
        return control(CardPermissions.MUSIC_CONTROL, () -> Media.get(activity).next());
    }

    @JavascriptInterface public boolean prev() {
        return control(CardPermissions.MUSIC_CONTROL, () -> Media.get(activity).prev());
    }

    private boolean control(String permission, Runnable run) {
        if (allow(permission) != BridgeRules.Decision.ALLOW) return false;
        try {
            run.run();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @JavascriptInterface public String getVolume() {
        BridgeRules.Decision d = allow(CardPermissions.VOLUME);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        try {
            return "{\"volume\":" + Units.get(activity).volume(activity).get() + "}";
        } catch (RuntimeException e) {
            return "{\"error\":\"unavailable\"}";
        }
    }

    /** Set the volume as a 0..1 value. */
    @JavascriptInterface public boolean setVolume(float value) {
        if (allow(CardPermissions.VOLUME) != BridgeRules.Decision.ALLOW) return false;
        try {
            Units.get(activity).volume(activity).set(clamp(value));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @JavascriptInterface public String getBrightness() {
        BridgeRules.Decision d = allow(CardPermissions.BRIGHTNESS);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        try {
            return "{\"brightness\":" + Units.get(activity).brightness(activity).get() + "}";
        } catch (RuntimeException e) {
            return "{\"error\":\"unavailable\"}";
        }
    }

    /** Set the screen brightness as a 0..1 value. */
    @JavascriptInterface public boolean setBrightness(float value) {
        if (allow(CardPermissions.BRIGHTNESS) != BridgeRules.Decision.ALLOW) return false;
        try {
            Units.get(activity).brightness(activity).set(clamp(value));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ---------- system commands ----------

    /**
     * Run a shell command through the unit's own ADB. Returns a request id such as {@code sys-1}, or an error
     * object when the call is denied. The result arrives as a {@code broadyResult(id, ok, output)} call into the
     * page once the command finishes; {@code ok} is false when USB debugging is off, adbd refuses, or the
     * command could not be run.
     */
    @JavascriptInterface public String systemCommand(String cmd) {
        BridgeRules.Decision d = allow(CardPermissions.SYSTEM_COMMANDS);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        if (cmd == null || cmd.trim().isEmpty() || cmd.length() > MAX_COMMAND || cmd.indexOf('\0') >= 0)
            return "{\"error\":\"bad-command\"}";
        final String id = "sys-" + (++nextId);
        Units.get(activity).systemCommand(activity, cmd, null, (result, output) -> main.post(() -> {
            WebView w = web;
            if (w == null) return;
            w.evaluateJavascript("window.broadyResult && broadyResult(" + json(id) + ","
                    + (result == LocalAdb.DONE) + "," + json(output == null ? "" : output) + ");", null);
        }));
        return "{\"request\":" + json(id) + "}";
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static boolean validPackage(String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.length() > 128) return false;
        for (int i = 0; i < pkg.length(); i++) {
            char c = pkg.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' || c == '.'))
                return false;
        }
        return Character.isLetter(pkg.charAt(0));
    }

    /** A JSON string literal, or {@code null} for a null value. */
    private static String json(String value) {
        if (value == null) return "null";
        StringBuilder out = new StringBuilder(value.length() + 2);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default: out.append(c < 0x20 ? String.format("\\u%04x", (int) c) : c);
            }
        }
        return out.append('"').toString();
    }
}
