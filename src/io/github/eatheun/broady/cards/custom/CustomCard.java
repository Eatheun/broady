package io.github.eatheun.broady.cards.custom;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.File;
import java.util.List;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.Ui;

/**
 * A custom card on Home: a web view over the card's own {@code index.html}, created only when the card is on
 * screen and released when it leaves. The web engine is never touched while no custom card is on screen -
 * this class is not even loaded then - and the view is destroyed on detach, so a card that leaves costs no
 * memory. The engine is Android 10's WebView; only APIs present since Android 5 are used, and the version is
 * logged at first creation, because the unit's engine version is unknown.
 *
 * <p>A card that throws in its script, whose page does not finish, or whose renderer dies is dropped from Home
 * and the rest of the dash stays up. A script that loops forever runs on the engine's own thread, not the UI
 * thread, and the load watchdog drops a page that never finishes.
 */
public final class CustomCard extends FrameLayout {
    private static final String TAG = "Broady";
    /** How long a page may take before it is reloaded once, then dropped. */
    private static final long LOAD_TIMEOUT_MS = 10_000L;
    private static boolean engineLogged;

    private final Activity activity;
    private final String id;
    private CustomCards.Loaded loaded;
    private WebView web;
    private BroadyBridge bridge;
    private boolean pageFinished, reloaded;
    private int consoleErrors;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable loadWatchdog = this::watchLoad;

    public CustomCard(Activity activity, String id) {
        super(activity);
        this.activity = activity;
        this.id = id;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        CustomCards.startWatching(activity);
        if (loaded == null) loaded = CustomCards.load(activity, id);
        if (loaded == null) return; // missing, broken with no last working version, or recovery mode
        switch (BridgeRules.loadGate(CustomCards.state(activity, loaded))) {
            case LOAD: buildWeb(); break;
            case ASK: askApproval(); break;
            case BLOCKED: break; // recovery: load() already returned null, so this is not reached
        }
    }

    @Override protected void onDetachedFromWindow() {
        CustomCards.stopWatching();
        releaseWeb();
        super.onDetachedFromWindow();
    }

    // ---------- approval ----------

    private void askApproval() {
        StringBuilder message = new StringBuilder();
        message.append(loaded.card.title).append("\n\n");
        if (!loaded.card.permissions.isEmpty()) {
            message.append(activity.getString(R.string.card_approve_needs)).append("\n");
            for (String perm : loaded.card.permissions)
                message.append("- ").append(permissionName(perm)).append("\n");
        }
        if (!loaded.card.internet.isEmpty()) {
            message.append("\n").append(activity.getString(R.string.card_approve_internet)).append("\n");
            for (String host : loaded.card.internet) message.append("- ").append(host).append("\n");
        }
        new AlertDialog.Builder(activity, Ui.DIALOG)
                .setTitle(R.string.card_approve_title)
                .setMessage(message.toString())
                .setNegativeButton(R.string.card_deny_button, (d, w) -> denied())
                .setPositiveButton(R.string.card_approve_button, (d, w) -> {
                    if (CardPermissions.wantsSystemCommands(loaded.card.permissions)) askSystemApproval();
                    else approve(false);
                })
                .setOnCancelListener(d -> denied())
                .show();
    }

    /** System commands get their own plain warning, separate from the permission list. */
    private void askSystemApproval() {
        new AlertDialog.Builder(activity, Ui.DIALOG)
                .setTitle(R.string.card_sys_warn_title)
                .setMessage(R.string.card_sys_warn_message)
                .setNegativeButton(R.string.card_deny_button, (d, w) -> denied())
                .setPositiveButton(R.string.card_sys_allow, (d, w) -> approve(true))
                .setOnCancelListener(d -> denied())
                .show();
    }

    private void approve(boolean systemCommands) {
        CustomCards.recordApproval(activity, loaded.card.id, loaded.fingerprint, systemCommands);
        if (isAttachedToWindow()) buildWeb();
    }

    private void denied() {
        Log.i(TAG, "card " + id + " was not approved");
        TextView note = Ui.add(this, Ui.text(activity, 18, Ui.regular, Ui.TEXT2),
                20, 20, getWidth() > 0 ? getWidth() - 40 : 200, 40);
        Ui.textIn(note, activity.getString(R.string.card_denied), 18, 200);
        note.setText(activity.getString(R.string.card_denied));
    }

    private String permissionName(String perm) {
        int res;
        switch (perm) {
            case CardPermissions.SPEED: res = R.string.card_perm_speed; break;
            case CardPermissions.MUSIC: res = R.string.card_perm_music; break;
            case CardPermissions.WEATHER: res = R.string.card_perm_weather; break;
            case CardPermissions.NAVIGATION: res = R.string.card_perm_navigation; break;
            case CardPermissions.THEME: res = R.string.card_perm_theme; break;
            case CardPermissions.OPEN_APPS: res = R.string.card_perm_open_apps; break;
            case CardPermissions.MUSIC_CONTROL: res = R.string.card_perm_music_control; break;
            case CardPermissions.VOLUME: res = R.string.card_perm_volume; break;
            case CardPermissions.BRIGHTNESS: res = R.string.card_perm_brightness; break;
            case CardPermissions.SYSTEM_COMMANDS: res = R.string.card_perm_system_commands; break;
            default: res = 0;
        }
        return res == 0 ? perm : activity.getString(res);
    }

    // ---------- the web view ----------

    private void buildWeb() {
        if (web != null || loaded == null) return;
        web = new WebView(activity);
        if (!engineLogged) {
            engineLogged = true;
            try {
                Log.i(TAG, "WebView " + WebView.getCurrentWebViewPackage().versionName
                        + " (API " + Build.VERSION.SDK_INT + ")");
            } catch (RuntimeException e) {
                Log.w(TAG, "WebView version unknown", e);
            }
        }
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(false);
        settings.setDatabaseEnabled(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        bridge = new BroadyBridge(activity, loaded);
        bridge.attach(web);
        web.addJavascriptInterface(bridge, "broady");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl() == null ? "" : request.getUrl().toString();
                return !allowedUrl(url);
            }

            @Override public void onPageFinished(WebView view, String url) {
                pageFinished = true;
                main.removeCallbacks(loadWatchdog);
            }

            @Override public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                Log.w(TAG, "card " + id + " failed to load " + failingUrl + ": " + description);
            }

            @Override public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail details) {
                Log.w(TAG, "card " + id + " lost its renderer");
                drop();
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage message) {
                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    Log.w(TAG, "card " + id + " script error at line " + message.lineNumber() + ": " + message.message());
                    if (++consoleErrors > 3) drop();
                }
                return true;
            }
        });
        addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        load();
    }

    private void load() {
        if (web == null || loaded == null) return;
        pageFinished = false;
        main.postDelayed(loadWatchdog, LOAD_TIMEOUT_MS);
        web.loadUrl("file://" + new File(loaded.dir, loaded.card.entry).getAbsolutePath());
    }

    /** A page that never finishes is reloaded once, then the card is dropped so the rest of the dash keeps going. */
    private void watchLoad() {
        if (web == null || pageFinished) return;
        if (!reloaded) {
            reloaded = true;
            Log.w(TAG, "card " + id + " did not finish loading; reloading once");
            load();
        } else {
            Log.w(TAG, "card " + id + " did not finish loading; dropped");
            drop();
        }
    }

    /** Local files inside the card's folder, and http(s) only to the sites {@code card.json} lists. */
    private boolean allowedUrl(String url) {
        if (url.startsWith("file://")) {
            String path = url.substring("file://".length());
            return path.startsWith(loaded.dir.getAbsolutePath() + File.separator);
        }
        if (url.startsWith("http://") || url.startsWith("https://")) {
            String host = hostOf(url);
            for (String allowed : loaded.card.internet) {
                if (allowed.startsWith("*.") ? host.endsWith(allowed.substring(1)) && !host.equals(allowed.substring(2))
                        : host.equals(allowed)) return true;
            }
        }
        return false;
    }

    private static String hostOf(String url) {
        int at = url.indexOf("://") + 3;
        int end = url.indexOf('/', at);
        String host = end < 0 ? url.substring(at) : url.substring(at, end);
        int colon = host.indexOf(':');
        return colon < 0 ? host.toLowerCase() : host.substring(0, colon).toLowerCase();
    }

    /** Take the card off Home and release the engine. Safe to call twice. */
    private void drop() {
        if (!isAttachedToWindow()) return;
        main.post(() -> {
            if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
        });
    }

    private void releaseWeb() {
        main.removeCallbacks(loadWatchdog);
        if (web != null) {
            try {
                web.stopLoading();
                web.destroy();
            } catch (RuntimeException e) {
                Log.w(TAG, "card " + id + " did not let go of its web view cleanly", e);
            }
            web = null;
            bridge = null;
        }
    }
}
