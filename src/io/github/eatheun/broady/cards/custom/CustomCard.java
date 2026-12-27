package io.github.eatheun.broady.cards.custom;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewRenderProcess;
import android.webkit.WebViewRenderProcessClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Question;
import io.github.eatheun.kit.Style;

/**
 * A custom card on Home: a web view over the card's {@code index.html}, created only while the card is on screen -
 * Home shown and Broady in front - and destroyed when it is not: when Home is hidden behind another screen of Broady's,
 * another app comes in front, or the card leaves Home. Coming back makes it again, so the page starts over. A dialog
 * over Home does not hide it. A card that is not approved shows a note with its title instead, and asks only when that
 * is tapped, so no prompt comes up by itself, over the first-run card or while driving. The web engine
 * is never touched while no custom card is on screen. The engine is the unit's WebView, whose version is unknown, so
 * only APIs present on Android 7 are called unguarded and the version is logged at first creation. A web view that
 * cannot be made takes the card off Home, never Home itself.
 *
 * <p>The page is served from the card's checked snapshot under a host of its own, {@link CardRequests#host}, never
 * from the folder the user edits, and every request the engine asks about passes through {@link #serve}: the card's
 * own files, the sites its {@code card.json} lists, and nothing else. WebRTC does not ask, so it is not held to that
 * list; the approval prompt says so.
 *
 * <p>A card whose script keeps throwing or whose renderer dies is dropped from Home, and the rest of the dash stays
 * up; {@link PageWatch} holds the rules. A script runs on the engine's own thread, not the UI thread, and a watchdog
 * asks the page for an answer the whole time the card is on screen, while it loads and after: a page that does not
 * answer, such as a script that loops forever, has stopped responding. A page that is only slow to load, waiting on a
 * listed site, still answers and is left alone. On Android 10 and later its renderer is stopped, which also takes any
 * other custom card off Home, since they share it. On older Android nothing can stop it: the card is taken off, the
 * stuck script runs on until Broady restarts, and every custom card after it is stuck behind it until then. A card
 * that was alone on screen when it stopped, with a renderer that was not already stuck, is kept off until its files
 * change.
 *
 * <p>A page can also take Broady down with it where Java sees nothing: on Android 7 it renders inside Broady's own
 * process, and Broady can be killed for not responding. So a mark is on disk from before the web view is made until the
 * card closes, or has loaded and stayed up for {@link #STEADY_MS}; {@link Recovery} counts one left behind as a crash.
 */
public final class CustomCard extends FrameLayout {
    private static final String TAG = "Broady";
    /** How long a page has to answer the watchdog. */
    private static final long WATCH_MS = 10_000L;
    /** How long Broady has to stay up after a page has loaded for the card to count as loaded. Short, because a unit that
     *  ends every app as the ignition goes off, without a restart, looks the same as a crash while the mark is there. */
    private static final long STEADY_MS = 10_000L;
    /**
     * Run in a page about to be drawn, with the theme's text colour. On a page whose html and body have no background, an
     * image or a colour one can see, text that would be the web's black takes that one, as black is not readable on a dark
     * card. It is an inline colour on html, which everything that inherits gets, also under a CSS reset, and which adds no
     * style sheet for the card's scripts to trip on; one the card wrote there itself stays. It goes on only where html's own
     * colour is black, which it is not on a page that is dark through color-scheme. As it hides that colour, it is taken off
     * to look again when a file has loaded or the class of html has changed, but not while html has a transition, which
     * would give a colour on its way for html's own. Once the page has loaded this also says what goes under it: the web's
     * white if it has a background of its own, which may be see-through, or else the theme's card. An image that is still on
     * its way is waited for, as white would show under a dark one until it is there. A style or a script may set a
     * background later, so all of it is looked at again when a file loads, when the class or style of html or body changes,
     * other than by this script, and when body comes, until the page is gone.
     */
    private static final String FIT = "(function(text){"
            + "var d=document,watch=new MutationObserver(function(){fit()}),put,name,last;"
            + "function fit(file){var r=d.documentElement,b=d.body,s=r.style,own=false,images='',left=1,now;"
            + "var h=getComputedStyle(r);"
            + "[r,b].forEach(function(e){if(!e)return;"
            + "watch.observe(e,{attributes:true,attributeFilter:['class','style'],childList:e==r});"
            + "var c=getComputedStyle(e);images+=c.backgroundImage;"
            + "own=own||c.backgroundImage!='none'||!/^rgba\\(.*, 0\\)$/.test(c.backgroundColor)});"
            + "if(s.color==put&&(own||(file||r.className!=name)&&!/[1-9]/.test(h.transitionDuration)))s.color='';"
            + "if(!own&&!s.color&&h.color=='rgb(0, 0, 0)'){s.color=text;put=s.color}"
            + "name=r.className;watch.takeRecords();"
            + "now=own+images;if(d.readyState!='complete'||now==last)return;last=now;"
            + "function ready(){if(!--left&&now==last)broadyBase.white(own)}"
            + "(images.match(/url\\(\".*?\"\\)/g)||[]).forEach(function(u){"
            + "var i=d.createElement('img');i.src=u.slice(5,-2);if(!i.complete){left++;i.onload=i.onerror=ready}});"
            + "if(left>1)broadyBase.white(false);ready()}"
            + "fit();d.addEventListener('load',fit,true);addEventListener('load',fit)})";
    private static boolean engineLogged;
    /** Custom cards with a web view now. They share one renderer, so a hang cannot be told apart between them. */
    private static int withWeb;
    /** A renderer that stopped responding could not be stopped: every page after it waits behind it until Broady
     *  restarts, so no card is blamed from then on. */
    private static boolean rendererStuck;

    private final Activity activity;
    /** The card's size, in units. */
    private final float width, height;
    private final String id;
    private final CardStore.Loaded loaded;
    /** Sent with every file of the card, so the engine holds WebSockets and frames to the same rules. */
    private final Map<String, String> policy;
    private WebView web;
    private BroadyBridge bridge;
    /** The web's white goes under the page, and not the theme's card. */
    private boolean whiteBase;
    private Dialog dialog;
    /** The note of a card that is not approved; a tap on it asks. */
    private TextView note;
    private boolean dropped;
    /** On screen now, as {@link #onVisibilityAggregated} last said. */
    private boolean shown;
    private PageWatch page;
    /** Stands for this card's part in the load mark, from just before it loads; null once it needs none. */
    private Object mark;
    /** The page has loaded, so {@link #steady} is waiting or done. */
    private boolean finished;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable watchdog = this::watch;
    private final Runnable appear = this::appear;
    private final Runnable steady = this::unmark;

    /** A card of this size, in units, for a version {@link CustomCards#load} has checked. */
    public CustomCard(Activity activity, CardStore.Loaded loaded, float width, float height) {
        super(activity);
        this.activity = activity;
        this.width = width;
        this.height = height;
        this.loaded = loaded;
        this.id = loaded.card.id;
        this.policy = Collections.singletonMap("Content-Security-Policy",
                CardRequests.contentPolicy(loaded.card.internet));
    }

    @Override public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        onScreen(isVisible);
    }

    @Override protected void onDetachedFromWindow() {
        onScreen(false);
        super.onDetachedFromWindow();
    }

    /**
     * The card came on screen or left it. Coming is acted on a moment later, so a Home that is built and hidden in
     * one step never starts the engine. Leaving closes a prompt that is still open, without taking it as an
     * answer, and lets go of the engine.
     */
    private void onScreen(boolean now) {
        if (now == shown) return;
        shown = now;
        main.removeCallbacks(appear);
        if (now) {
            main.post(appear);
            return;
        }
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
        releaseWeb();
    }

    private void appear() {
        if (!shown || dropped) return;
        switch (BridgeRules.loadGate(CustomCards.state(activity, loaded))) {
            case LOAD: start(); break;
            case ASK: if (note == null) showNote(); break;
            case BLOCKED: break; // recovery mode was switched on after Home was built
        }
    }

    // ---------- approval ----------

    /** Say which card is not allowed yet, on a surface like any other card's. A tap asks. */
    private void showNote() {
        note = Words.text(activity, 24, Words.regular, Theme.INK_2);
        note.setSingleLine(false);
        float w = Math.max(1f, width - 40), h = Math.max(1f, height - 40);
        Words.textIn(note, activity.getString(R.string.card_denied, loaded.card.title), 24, w, h);
        int pad = Env.px(20);
        note.setPadding(pad, pad, pad, pad);
        note.setBackground(Plate.card(Theme.style));
        Shapes.pressable(note, Style.CARD_CORNER);
        note.setOnClickListener(v -> askApproval());
        addView(note, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void askApproval() {
        String message = CardPermissions.approvalText(loaded.card, this::permissionName,
                activity.getString(R.string.card_approve_needs), activity.getString(R.string.card_approve_internet));
        Question prompt = new Question(activity, Theme.style, activity.getString(R.string.card_approve_title),
                message.trim());
        if (CardPermissions.readsDrivingData(loaded.card.permissions)) {
            prompt.always(activity.getString(R.string.card_approve_data_warning));
        }
        ask(prompt, R.string.card_approve_button, () -> {
            if (CardPermissions.wantsSystemCommands(loaded.card.permissions)) askSystemApproval();
            else approve(false);
        });
    }

    /**
     * System commands get their own plain warning, separate from the permission list. Saying no here approves the
     * card without them: its other permissions still work, and every system command is denied.
     */
    private void askSystemApproval() {
        Question warning = new Question(activity, Theme.style, activity.getString(R.string.card_sys_warn_title),
                activity.getString(R.string.card_sys_warn_message));
        warning.setOnCancelListener(d -> approve(false));
        ask(warning, R.string.card_sys_allow, () -> approve(true));
    }

    /** Show a prompt with "Not now" beside the way to allow it. */
    private void ask(Question prompt, int allow, Runnable allowed) {
        prompt.answers(activity.getString(R.string.card_deny_button), activity.getString(allow), allowed);
        prompt.setOnDismissListener(this::closed);
        dialog = Dialogs.show(activity, prompt);
    }

    /** A prompt closed without being allowed, by "Not now" or as the Home key closes it: the note stays, and a tap on it
     *  asks again. */
    private void closed(DialogInterface d) {
        if (d != dialog) return;
        dialog = null;
        Log.i(TAG, "card " + id + " was not approved");
    }

    private void approve(boolean systemCommands) {
        dialog = null;
        CustomCards.recordApproval(activity, id, loaded.fingerprint, systemCommands);
        if (shown) start();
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

    /** Show the page, once the load mark is on disk and if the card is still on screen then. */
    private void start() {
        if (web != null || mark != null) return;
        if (note != null) removeView(note);
        note = null;
        Object mine = new Object();
        mark = mine;
        CustomCards.loadStarts(activity, () -> {
            if (mark == mine) show();
        });
    }

    /** The card closed, or has loaded and stayed up: it needs the load mark no more. Safe to call twice. */
    private void unmark() {
        if (mark == null) return;
        mark = null;
        CustomCards.loadEnds(activity);
    }

    /** Make the web view. One that cannot be made, such as on a unit whose WebView is missing or updating, takes the
     *  card off Home; the rest of the dash stays. */
    private void show() {
        try {
            buildWeb();
        } catch (RuntimeException e) {
            Log.w(TAG, "card " + id + " could not make its web view; taken off Home", e);
            releaseWeb();
            drop();
        }
    }

    private void buildWeb() {
        web = new WebView(activity);
        // Until the page has loaded, and behind one with no background of its own, the theme's card and not white.
        web.setBackgroundColor(Theme.CARD);
        withWeb++;
        page = new PageWatch();
        Log.i(TAG, "card " + id + " web view made");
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
        WebView mine = web;
        web.addJavascriptInterface(new Object() {
            /** Called by {@link #FIT}, on the engine's own thread. */
            @JavascriptInterface public void white(boolean white) {
                main.post(() -> {
                    if (mine == web) setBase(white);
                });
            }
        }, "broadyBase");
        web.setWebViewClient(new WebViewClient() {
            /** The page never navigates away from the card's own files, so no other page gets the bridge. */
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                return url == null || !CardRequests.isOwn(id, url.getScheme(), url.getHost());
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return serve(request);
            }

            /** The first page, the same one loaded again or another of the card's: until it has loaded, the theme's card
             *  goes under it. */
            @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
                if (view == web) setBase(false);
            }

            @Override public void onPageCommitVisible(WebView view, String url) {
                if (view != web) return;
                view.evaluateJavascript(FIT + "('" + String.format("#%06X", Theme.INK & 0xFFFFFF) + "')", null);
            }

            @Override public void onPageFinished(WebView view, String url) {
                if (view != web || finished) return;
                finished = true;
                main.postDelayed(steady, STEADY_MS);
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
            private boolean told;

            /** A page's own dialog would cover Home and hold its script until someone answers, so none is shown. */
            private boolean noDialog(JsResult result) {
                result.cancel();
                if (!told) Log.w(TAG, "card " + id + " asked for a dialog, which a card cannot show");
                told = true;
                return true;
            }

            @Override public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                return noDialog(result);
            }

            @Override public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                return noDialog(result);
            }

            @Override public boolean onJsPrompt(WebView view, String url, String message, String value,
                    JsPromptResult result) {
                return noDialog(result);
            }

            /** Only a page that loads itself again asks this; it may. */
            @Override public boolean onJsBeforeUnload(WebView view, String url, String message, JsResult result) {
                result.confirm();
                return true;
            }

            @Override public boolean onConsoleMessage(ConsoleMessage message) {
                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    Log.w(TAG, "card " + id + " script error at line " + message.lineNumber() + ": " + message.message());
                    if (page.error(message.message())) drop();
                }
                return true;
            }
        });
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) watchRenderer();
        addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        main.postDelayed(watchdog, WATCH_MS);
        web.loadUrl(CardRequests.entryUrl(id));
    }

    /** Put the theme's card under the page at once, or the web's white once the page is drawn as it is now. */
    private void setBase(boolean white) {
        whiteBase = white;
        WebView view = web;
        if (!white) {
            view.setBackgroundColor(Theme.CARD);
            return;
        }
        view.postVisualStateCallback(0, new WebView.VisualStateCallback() {
            @Override public void onComplete(long requestId) {
                if (view == web && whiteBase) view.setBackgroundColor(activity.getColor(android.R.color.white));
            }
        });
    }

    /** Android 10 and later also say when the renderer stops taking input: the page has stopped responding. */
    private void watchRenderer() {
        web.setWebViewRenderProcessClient(new WebViewRenderProcessClient() {
            @Override public void onRenderProcessUnresponsive(WebView view, WebViewRenderProcess renderer) {
                stoppedResponding();
            }

            @Override public void onRenderProcessResponsive(WebView view, WebViewRenderProcess renderer) { }
        });
    }

    /**
     * Answer one request of the page, on the engine's own thread. The card's own files come from its snapshot, with
     * the content policy; a listed site over https goes to the network; anything else, and any page but the card's
     * own, is refused.
     */
    private WebResourceResponse serve(WebResourceRequest request) {
        Uri url = request.getUrl();
        String scheme = url == null ? null : url.getScheme(), host = url == null ? null : url.getHost();
        if (CardRequests.isOwn(id, scheme, host)) {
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

    /** The watchdog, every {@link #WATCH_MS} while the card is on screen: a page that did not answer has stopped. */
    private void watch() {
        if (web == null || dropped) return;
        if (page.tick()) {
            stoppedResponding();
            return;
        }
        PageWatch asked = page;
        web.evaluateJavascript("0", value -> asked.answered());
        main.postDelayed(watchdog, WATCH_MS);
    }

    /**
     * The page stopped responding: stop its renderer where Android allows it, and take the card off Home. A card that
     * was the only one with a web view, on a renderer that was not already stuck, is the one that hung, so this
     * version is kept off until its files change.
     */
    private void stoppedResponding() {
        if (web == null || dropped) return;
        Log.w(TAG, "card " + id + " stopped responding; taken off Home");
        if (withWeb == 1 && !rendererStuck) CustomCards.stoppedResponding(activity, loaded);
        boolean stopped = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WebViewRenderProcess renderer = web.getWebViewRenderProcess();
            stopped = renderer != null && renderer.terminate();
        }
        if (!stopped) rendererStuck = true;
        drop();
    }

    /** Take the card off Home; it lets go of the engine as it leaves. Safe to call twice. */
    private void drop() {
        if (dropped || !isAttachedToWindow()) return;
        dropped = true;
        main.removeCallbacks(watchdog);
        main.post(() -> {
            if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
        });
    }

    private void releaseWeb() {
        main.removeCallbacks(watchdog);
        if (bridge != null) bridge.attach(null);
        bridge = null;
        if (web != null) {
            withWeb--;
            try {
                removeView(web);
                web.stopLoading();
                web.destroy();
            } catch (RuntimeException e) {
                Log.w(TAG, "card " + id + " did not let go of its web view cleanly", e);
            }
            web = null;
            Log.i(TAG, "card " + id + " web view let go");
        }
        main.removeCallbacks(steady);
        finished = false;
        unmark();
    }
}
