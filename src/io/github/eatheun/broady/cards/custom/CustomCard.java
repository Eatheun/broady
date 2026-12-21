package io.github.eatheun.broady.cards.custom;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.Ui;

/**
 * A custom card on Home: a web view over the card's entry file, created only when the card is on screen and released
 * when it leaves. The web engine is never touched while no custom card is on screen - this class is not even loaded
 * then - and the view is destroyed on detach, so a card that leaves costs no memory. The engine is the unit's
 * WebView, whose version is unknown, so only APIs present on Android 7 are called unguarded and the version is
 * logged at first creation.
 *
 * <p>The page is served from the card's checked snapshot under {@link CardRequests#ORIGIN}, never from the folder the
 * user edits, and every request it makes passes through {@link #serve}: the card's own files, the sites its
 * {@code card.json} lists, and nothing else. A card that keeps throwing in its script, whose page does not finish, or
 * whose renderer dies is dropped from Home and the rest of the dash stays up. A script that loops forever runs on the
 * engine's own thread, not the UI thread, and the load watchdog drops a page that never finishes.
 */
public final class CustomCard extends FrameLayout {
    private static final String TAG = "Broady";
    /** How long a page may take before it is reloaded once, then dropped. */
    private static final long LOAD_TIMEOUT_MS = 10_000L;
    /** Script errors a card may make before it is dropped. */
    private static final int MAX_SCRIPT_ERRORS = 3;
    private static boolean engineLogged;

    private final Activity activity;
    private final String id;
    private final CardStore.Loaded loaded;
    /** Sent with every file of the card, so the engine holds WebSockets and frames to the same rules. */
    private final Map<String, String> policy;
    private WebView web;
    private BroadyBridge bridge;
    private AlertDialog dialog;
    private boolean pageFinished, reloaded;
    private int consoleErrors;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable loadWatchdog = this::watchLoad;

    /** A card for a version {@link CustomCards#load} has checked. */
    public CustomCard(Activity activity, CardStore.Loaded loaded) {
        super(activity);
        this.activity = activity;
        this.loaded = loaded;
        this.id = loaded.card.id;
        this.policy = Collections.singletonMap("Content-Security-Policy",
                CardRequests.contentPolicy(loaded.card.internet));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        CustomCards.startWatching(activity);
        switch (BridgeRules.loadGate(CustomCards.state(activity, loaded))) {
            case LOAD: buildWeb(); break;
            case ASK: askApproval(); break;
            case BLOCKED: break; // recovery mode was switched on after Home was built
        }
    }

    @Override protected void onDetachedFromWindow() {
        CustomCards.stopWatching();
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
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
        dialog = new AlertDialog.Builder(activity, Ui.DIALOG)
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

    /**
     * System commands get their own plain warning, separate from the permission list. Saying no here approves the
     * card without them: its other permissions still work, and every system command is denied.
     */
    private void askSystemApproval() {
        dialog = new AlertDialog.Builder(activity, Ui.DIALOG)
                .setTitle(R.string.card_sys_warn_title)
                .setMessage(R.string.card_sys_warn_message)
                .setNegativeButton(R.string.card_deny_button, (d, w) -> approve(false))
                .setPositiveButton(R.string.card_sys_allow, (d, w) -> approve(true))
                .setOnCancelListener(d -> approve(false))
                .show();
    }

    private void approve(boolean systemCommands) {
        dialog = null;
        CustomCards.recordApproval(activity, id, loaded.fingerprint, systemCommands);
        if (isAttachedToWindow()) buildWeb();
    }

    private void denied() {
        dialog = null;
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
        if (web != null) return;
        web = new WebView(activity);
        if (!engineLogged) {
            engineLogged = true;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    Log.i(TAG, "WebView " + WebView.getCurrentWebViewPackage().versionName
                            + " (API " + Build.VERSION.SDK_INT + ")");
                } catch (RuntimeException e) {
                    Log.w(TAG, "WebView version unknown", e);
                }
            } else {
                Log.i(TAG, "WebView on API " + Build.VERSION.SDK_INT);
            }
        }
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(false);
        settings.setDatabaseEnabled(false);
        settings.setAllowFileAccess(false);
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
            /** The page never navigates away from the card's own files, so no other page gets the bridge. */
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                return url == null || !CardRequests.isOwn(url.getScheme(), url.getHost());
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return serve(request);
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
                    if (++consoleErrors > MAX_SCRIPT_ERRORS) drop();
                }
                return true;
            }
        });
        addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        load();
    }

    /**
     * Answer one request of the page, on the engine's own thread. The card's own files come from its snapshot, with
     * the content policy; a listed site over https goes to the network; anything else, and any page but the card's
     * own, is refused.
     */
    private WebResourceResponse serve(WebResourceRequest request) {
        Uri url = request.getUrl();
        String scheme = url == null ? null : url.getScheme(), host = url == null ? null : url.getHost();
        if (CardRequests.isOwn(scheme, host)) {
            String path = CardRequests.localPath(url.getPath());
            File file = path == null ? null : new File(loaded.dir, path);
            if (file == null || !file.isFile()) return status(404, "Not Found");
            String mime = CardRequests.mimeType(path);
            try {
                return new WebResourceResponse(mime, CardRequests.encoding(mime), 200, "OK", policy,
                        new FileInputStream(file));
            } catch (IOException e) {
                return status(404, "Not Found");
            }
        }
        if (!request.isForMainFrame() && CardRequests.allowsSite(loaded.card.internet, scheme, host)) return null;
        return status(403, "Forbidden");
    }

    private WebResourceResponse status(int code, String reason) {
        return new WebResourceResponse("text/plain", "utf-8", code, reason, policy,
                new ByteArrayInputStream(new byte[0]));
    }

    private void load() {
        if (web == null) return;
        pageFinished = false;
        main.postDelayed(loadWatchdog, LOAD_TIMEOUT_MS);
        web.loadUrl(CardRequests.entryUrl(loaded.card.entry));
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

    /** Take the card off Home and release the engine. Safe to call twice. */
    private void drop() {
        if (!isAttachedToWindow()) return;
        main.post(() -> {
            if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
        });
    }

    private void releaseWeb() {
        main.removeCallbacks(loadWatchdog);
        if (bridge != null) bridge.attach(null);
        bridge = null;
        if (web != null) {
            try {
                web.stopLoading();
                web.destroy();
            } catch (RuntimeException e) {
                Log.w(TAG, "card " + id + " did not let go of its web view cleanly", e);
            }
            web = null;
        }
    }
}
