package io.github.eatheun.broady.cards.custom;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import java.util.Locale;

import io.github.eatheun.broady.cards.SliderCard;
import io.github.eatheun.broady.cards.SpeedGauge;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.GpsSpeed;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.core.Weather;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.units.LocalAdb;
import io.github.eatheun.broady.units.Units;

/**
 * The {@code broady} object a card's JavaScript talks to, one method group per permission. Every method checks
 * {@link BridgeRules} afresh on every call, from the card's own permission list, the approval for these exact
 * files, and whether USB debugging is on, so a card can never reach further than the user approved. A denied call
 * returns an error object or {@code false}, never throws into the page, and nothing here is exposed until the
 * card is on screen and approved (or developer mode is on).
 *
 * <p>The page calls in on the engine's own thread. Getters read there and return JSON strings; actions are allowed
 * or denied there, then run on the UI thread, and return {@code true} when they were allowed and queued.
 * {@link #systemCommand} is the one exception: it returns a request id and the result comes back as a
 * {@code broadyResult(id, ok, output)} call into the page, because a shell command over the unit's own ADB takes
 * seconds. It runs only with its separate approval or while developer mode is on, and only while USB debugging is
 * on.
 */
public final class BroadyBridge {
    private static final String TAG = "Broady";
    private static final int MAX_COMMAND = 256;

    private final Activity activity;
    private final CardStore.Loaded loaded;
    private final Handler main = new Handler(Looper.getMainLooper());
    /** One volume and one brightness for the card's whole life, as the built-in sliders have, set on the UI thread. */
    private final SliderCard.Source volume, brightness;
    private volatile WebView web;
    private int nextId;

    /** Made on the UI thread, when the card's web view is built. */
    BroadyBridge(Activity activity, CardStore.Loaded loaded) {
        this.activity = activity;
        this.loaded = loaded;
        this.volume = Units.get(activity).volume(activity);
        this.brightness = Units.get(activity).brightness(activity);
    }

    /** The web view results are sent to, or null once it is released. */
    void attach(WebView web) {
        this.web = web;
    }

    /** Whether this call may run. The state is gathered fresh, so a file change or a recovery switch is seen now. */
    private BridgeRules.Decision allow(String permission) {
        return BridgeRules.check(CustomCards.state(activity, loaded), permission);
    }

    private static String denied(BridgeRules.Decision d) {
        String reason = d.name().substring("DENY_".length()).toLowerCase(Locale.ROOT).replace('_', '-');
        return "{\"error\":\"denied\",\"reason\":\"" + reason + "\"}";
    }

    // ---------- reading ----------

    /** Current speed in the speed unit {@link #getSpeedUnit} reports, or null while it is not known, as with no recent GPS fix. */
    @JavascriptInterface public String getSpeed() {
        BridgeRules.Decision d = allow(CardPermissions.SPEED);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        try {
            int kmh = Loc.get(activity).speedKmh();
            if (kmh == GpsSpeed.UNKNOWN) return "{\"speed\":null}";
            return "{\"speed\":" + (Choices.speedKmh(activity) ? kmh : Math.round(kmh * SpeedGauge.KMH_TO_MPH)) + "}";
        } catch (RuntimeException e) {
            return "{\"error\":\"unavailable\"}";
        }
    }

    @JavascriptInterface public String getSpeedUnit() {
        BridgeRules.Decision d = allow(CardPermissions.SPEED);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        return Choices.speedKmh(activity) ? "\"kmh\"" : "\"mph\"";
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

    /** Current weather: temperature in degrees Celsius (null when {@link Weather#now} has none), code, city and day or night. */
    @JavascriptInterface public String getWeather() {
        BridgeRules.Decision d = allow(CardPermissions.WEATHER);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        Weather.load(activity);
        Weather.Result w = Weather.now();
        if (w == null) return "{\"temperature\":null,\"code\":-1,\"description\":null,\"city\":null,\"day\":true}";
        return "{\"temperature\":" + w.temp + ",\"code\":" + w.code + ",\"description\":" + json(Weather.descKey(w.code))
                + ",\"city\":" + json(w.city) + ",\"day\":" + w.day + "}";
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
        return "{\"dark\":" + Theme.dark + ",\"setting\":" + json(Choices.theme(activity))
                + ",\"accent\":\"#" + String.format("%06X", Theme.alpha(Theme.ACCENT, 0)) + "\"}";
    }

    // ---------- actions ----------

    /** Open an installed app by package name. */
    @JavascriptInterface public boolean openApp(String pkg) {
        if (allow(CardPermissions.OPEN_APPS) != BridgeRules.Decision.ALLOW || !validPackage(pkg)) return false;
        return onMain(() -> {
            Apps.App app = Apps.get(activity).find(pkg);
            if (app != null) Apps.get(activity).launch(activity, app);
        });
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
        return allow(permission) == BridgeRules.Decision.ALLOW && onMain(run);
    }

    /** Run an allowed action on the UI thread, where the views, the window and the media controls live. */
    private boolean onMain(Runnable run) {
        activity.runOnUiThread(() -> {
            try {
                run.run();
            } catch (RuntimeException e) {
                Log.w(TAG, "card " + loaded.card.id + ": an action failed", e);
            }
        });
        return true;
    }

    @JavascriptInterface public String getVolume() {
        BridgeRules.Decision d = allow(CardPermissions.VOLUME);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        try {
            return "{\"volume\":" + volume.get() + "}";
        } catch (RuntimeException e) {
            return "{\"error\":\"unavailable\"}";
        }
    }

    /** Set the volume as a 0..1 value; false, and nothing changes, for one that is not a number. */
    @JavascriptInterface public boolean setVolume(String value) {
        final float v = BridgeRules.level(value);
        return v >= 0 && control(CardPermissions.VOLUME, () -> volume.set(v));
    }

    @JavascriptInterface public String getBrightness() {
        BridgeRules.Decision d = allow(CardPermissions.BRIGHTNESS);
        if (d != BridgeRules.Decision.ALLOW) return denied(d);
        try {
            return "{\"brightness\":" + brightness.get() + "}";
        } catch (RuntimeException e) {
            return "{\"error\":\"unavailable\"}";
        }
    }

    /** Set the screen brightness as a 0..1 value; false, and nothing changes, for one that is not a number. */
    @JavascriptInterface public boolean setBrightness(String value) {
        final float v = BridgeRules.level(value);
        return v >= 0 && control(CardPermissions.BRIGHTNESS, () -> brightness.set(v));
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
