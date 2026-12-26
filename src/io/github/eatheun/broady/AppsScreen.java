package io.github.eatheun.broady;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.location.Location;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import io.github.eatheun.broady.cards.AppGrid;
import io.github.eatheun.broady.cards.MiniPlayer;
import io.github.eatheun.broady.cards.Shortcuts;
import io.github.eatheun.broady.core.AppOrder;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.Ui;

/** The All Apps screen: search, category tabs, a paged grid and the mini player, under the shell the layout places.
 *  The shell is the one navigation, so there is no button back to Home here: the shell carries it.
 *  Nothing is typed while the car moves: search works only while GPS says it stands still ({@link Loc#parked}). */
final class AppsScreen extends FrameLayout implements Apps.Listener, AppGrid.Host, Loc.Listener, Runnable {
    private static final int[] TAB_CAT = {-1, Apps.NAV, Apps.MEDIA, Apps.SYSTEM};
    private static final float TAB_W = 164;

    private final EditText search;
    private final TextView[] tabs;
    private final View[] seps;
    private final AppGrid grid;
    private final AppGrid.Dots dots;
    private final TextView empty;
    /** The tile of the arcade, first among all apps, and what opens it; null when the shell has a button for it. */
    private final Apps.App arcade;
    private final Runnable openArcade;
    private int tab;
    private boolean visible;
    /** The next time it is seen goes on with the visit of the screen this one replaced ({@link #resume}). */
    private boolean resumed;
    /** The grid goes to its first page when it is next filled. */
    private boolean toFirst;
    /** When a visit began, in uptime and before the screen was built if it is the first one; 0 once a frame is drawn. */
    long began;

    /** The content runs from {@code edge} to 24 short of the far edge. {@code topClear} and {@code bottomClear} are
     *  what a shell along the top or the bottom covers of the screen, else 0: the content is laid out below or above
     *  it, and the grid's rows fit the height that leaves. {@code openArcade} opens the arcade from a tile of its own,
     *  or is null for none. */
    AppsScreen(Context c, float edge, float topClear, float bottomClear, Runnable openArcade) {
        super(c);
        this.openArcade = openArcade;
        arcade = openArcade == null ? null
                : new Apps.App(new ComponentName(c, "arcade"), c.getString(R.string.nav_arcade), Apps.SYSTEM, null);
        String[] tabNames = {c.getString(R.string.tab_all), c.getString(R.string.tab_nav),
            c.getString(R.string.tab_media), c.getString(R.string.tab_system)};
        tabs = new TextView[tabNames.length];
        seps = new View[tabNames.length - 1];
        TextView aturText = Ui.text(c, 24, Ui.medium, Ui.TEXT);
        aturText.setText(c.getString(R.string.apps_manage));
        // The Manage button is 108 wide, or wider for a longer label; the search field then moves towards the title.
        float more = Math.max(0, Math.min(120, Ui.width(aturText) + 10 - 54));
        float wide = Ui.W - 24 - edge;
        // The search and Manage row, 76 deep, then the tabs and the card; with a top or bottom shell the rows pack
        // tighter so the card and the mini player still fit beside it.
        float rowY = topClear > 0 ? topClear + 4 : 24, tabsY = rowY + 90, cardY = tabsY + 98;
        float miniY = bottomClear > 0 ? Ui.H - bottomClear - 98 : topClear > 0 ? Ui.H - 98 : 606;
        TextView title = Ui.add(this, Ui.text(c, 52, Ui.bold, Ui.TEXT), edge + 12, rowY + 6, 708 - edge - more, 64);
        title.setText(c.getString(R.string.apps_title));

        FrameLayout box = Ui.add(this, new FrameLayout(c), 752 - more, rowY, 382, 76);
        box.setBackground(Ui.field(32));
        Ui.add(box, Ui.icon(c, R.drawable.ic_search, Ui.TEXT), 22, 22, 32, 32);
        search = new EditText(c);
        search.setBackground(null);
        search.setPadding(0, 0, 0, 0);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pxf(24) * Ui.fontScale);
        search.setTypeface(Ui.regular);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.TEXT3);
        search.setGravity(Ui.textStart() | Gravity.CENTER_VERTICAL);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        // Without this the landscape keyboard covers the whole screen with its own text box.
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        Ui.add(box, search, 64, 0, 300, 76);
        // Until the first visit asks whether the car is parked.
        search.setEnabled(false);
        search.setHint(c.getString(R.string.apps_search_parked));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { }

            @Override public void onTextChanged(CharSequence s, int a, int b, int n) { }

            @Override public void afterTextChanged(Editable s) {
                refilter(true);
            }
        });
        search.setOnEditorActionListener((v, id, ev) -> {
            hideKeyboard();
            return true;
        });

        FrameLayout atur = Ui.add(this, new FrameLayout(c), 1148 - more, rowY, 108 + more, 76);
        atur.setBackground(Ui.field(22));
        Ui.add(atur, Ui.icon(c, R.drawable.ic_sort, Ui.TEXT), 16, 24, 28, 28);
        Ui.add(atur, aturText, 52, 0, 54 + more, 76);
        aturText.setGravity(Ui.textStart() | Gravity.CENTER_VERTICAL);
        atur.setContentDescription(c.getString(R.string.apps_manage));
        Ui.pressable(atur, 22);
        atur.setOnClickListener(v -> arrange());

        FrameLayout bar = Ui.add(this, new FrameLayout(c), edge + 12, tabsY, TAB_W * tabNames.length, 84);
        bar.setBackground(Ui.field(28));
        for (int i = 0; i < tabNames.length; i++) {
            final int k = i;
            TextView t = Ui.add(bar, Ui.text(c, 24, Ui.medium, Ui.TEXT2), i * TAB_W + 4, 4, TAB_W - 8, 76);
            t.setGravity(Gravity.CENTER);
            t.setText(tabNames[i]);
            t.setOnClickListener(v -> setTab(k));
            tabs[i] = t;
        }
        for (int i = 0; i < seps.length; i++) {
            seps[i] = Ui.add(bar, new View(c), (i + 1) * TAB_W, 25, 1.5f, 34);
            seps[i].setBackgroundColor(Ui.LINE);
            seps[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        float cardH = miniY - 12 - cardY;
        FrameLayout card = Ui.add(this, new FrameLayout(c), edge, cardY, wide, cardH);
        card.setBackground(Ui.card());
        grid = Ui.add(card, new AppGrid(c, wide, cardH - 20, this), 0, 0, wide, cardH - 20);
        dots = Ui.add(card, new AppGrid.Dots(c), 0, cardH - 20, wide, 20);
        empty = Ui.add(card, Ui.text(c, 24, Ui.medium, Ui.TEXT2), 0, 170, wide, 36);
        empty.setGravity(Gravity.CENTER_HORIZONTAL);
        empty.setText(c.getString(R.string.apps_empty));
        grid.setOnPage(dots::set);

        Ui.add(this, new MiniPlayer(c), edge, miniY, wide, 90);

        setTab(0);
    }

    private void setTab(int i) {
        tab = i;
        for (int k = 0; k < tabs.length; k++) {
            boolean on = k == i;
            tabs[k].setSelected(on);
            tabs[k].setBackground(on ? Ui.accent(24) : null);
            tabs[k].setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT2);
        }
        for (int k = 0; k < seps.length; k++) seps[k].setVisibility(k == i || k + 1 == i ? View.INVISIBLE : View.VISIBLE);
        refilter(true);
    }

    /** Whether a visit is going on: only then does a screen built in its place go on with it. */
    boolean visited() {
        return visible;
    }

    /** Go on with the visit to {@code was}, which this one replaces: the same tab, page and search text. */
    void resume(AppsScreen was) {
        resumed = true;
        setTab(was.tab);
        // Text is there only while the car is parked, and goes when it moves off.
        allowSearch(was.search.isEnabled());
        search.setText(was.search.getText().toString());
        grid.startAt(was.grid.page());
    }

    /**
     * Put the apps that match on the grid, in order, once no finger is on it; while the screen is hidden this waits for
     * the next visit.
     */
    private void refilter(boolean resetPage) {
        toFirst |= resetPage;
        if (visible) grid.whenFree(this::fill);
    }

    private void fill() {
        Apps apps = Apps.get(getContext());
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int cat = TAB_CAT[tab];
        final List<Apps.App> out = new ArrayList<>();
        for (Apps.App a : apps.visible()) {
            if (cat >= 0 && a.cat != cat) continue;
            if (!q.isEmpty() && !a.label.toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(a);
        }
        if (apps.prefs().getBoolean("byUse", false)) {
            // Stable order: apps with the same open count stay in alphabetical order.
            Collections.sort(out, (x, y) -> Integer.compare(apps.count(y), apps.count(x)));
        } else {
            AppOrder.recentFirst(out, apps.recent(), AppGrid.COLS);
        }
        if (arcade != null && cat < 0 && arcade.label.toLowerCase(Locale.ROOT).contains(q)) out.add(0, arcade);
        grid.setApps(out, toFirst);
        toFirst = false;
        empty.setVisibility(out.isEmpty() && apps.loaded() ? View.VISIBLE : View.GONE);
    }

    /** Switch search on or off when that changes; switched off, the keyboard goes and the whole list is back. */
    private void allowSearch(boolean on) {
        if (on == search.isEnabled()) return;
        search.setEnabled(on);
        search.setHint(getContext().getString(on ? R.string.apps_search_hint : R.string.apps_search_parked));
        if (on) return;
        hideKeyboard();
        if (search.length() > 0) search.setText("");
    }

    @Override public void onLocation(Location l) {
        allowSearch(Loc.get(getContext()).parked());
    }

    /** Every 2 s while shown: fixes can stop arriving, as in a tunnel, and then nothing says the car is parked. */
    @Override public void run() {
        onLocation(null);
        postDelayed(this, 2000);
    }

    /** The first frame of a visit logs how long the visit took to show; CI times it. */
    @Override protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (began == 0) return;
        Log.i("Broady", "All Apps drawn, ms: " + (SystemClock.uptimeMillis() - began));
        began = 0;
    }

    void hideKeyboard() {
        if (!search.hasFocus()) return;
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    @Override public void open(Apps.App a) {
        hideKeyboard();
        if (a == arcade) openArcade.run();
        else Apps.get(getContext()).launch(getContext(), a);
    }

    @Override public void icon(Apps.App a, ImageView into) {
        if (a != arcade) return;
        into.setBackground(Ui.accent(28));
        into.setImageResource(R.drawable.ic_arcade);
        into.setImageTintList(ColorStateList.valueOf(Ui.ON_ACCENT));
        int pad = into.getLayoutParams().height / 5;
        into.setPadding(pad, pad, pad, pad);
    }

    /** A long press on an app; the arcade's tile is no app and has none of this. */
    @Override public void menu(final Apps.App a) {
        if (a == arcade) return;
        final Context c = getContext();
        String[] items = {c.getString(R.string.menu_add_shortcut), c.getString(R.string.menu_app_info),
            c.getString(R.string.menu_hide)};
        Dialogs.show(c, new AlertDialog.Builder(c, Ui.DIALOG).setTitle(a.label).setItems(items, (d, w) -> {
            if (w == 0) {
                addToShortcut(a);
            } else if (w == 1) {
                Env.start(c, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg(), null)));
            } else {
                Apps.get(c).setHidden(a, true);
                refilter(false);
                Toast.makeText(c, c.getString(R.string.toast_app_hidden, a.label), Toast.LENGTH_SHORT).show();
            }
        }).create());
    }

    private void addToShortcut(final Apps.App a) {
        final Context c = getContext();
        String[] slots = new String[Shortcuts.N];
        int[] shown = Shortcuts.shown(c);
        for (int i = 0; i < slots.length; i++) {
            Apps.App cur = Shortcuts.get(c, i);
            String name = cur != null ? cur.label : c.getString(R.string.shortcut_empty);
            boolean onCard = Arrays.binarySearch(shown, i) >= 0;
            slots[i] = (i + 1) + ". " + (onCard ? name : c.getString(R.string.shortcut_not_on_card, name));
        }
        Dialogs.show(c, new AlertDialog.Builder(c, Ui.DIALOG).setTitle(c.getString(R.string.replace_which)).setItems(slots, (d, w) -> {
            Shortcuts.set(c, w, a);
            boolean onCard = Arrays.binarySearch(Shortcuts.shown(c), w) >= 0;
            Toast.makeText(c, onCard ? c.getString(R.string.toast_added_shortcut, a.label)
                    : c.getString(R.string.toast_saved_shortcut, a.label, w + 1), Toast.LENGTH_SHORT).show();
        }).setNegativeButton(c.getString(R.string.action_cancel), null).create());
    }

    private void arrange() {
        final Context c = getContext();
        final SharedPreferences p = Apps.get(c).prefs();
        boolean byUse = p.getBoolean("byUse", false);
        String[] items = {
            (byUse ? "" : "✓ ") + c.getString(R.string.sort_az),
            (byUse ? "✓ " : "") + c.getString(R.string.sort_most_used),
            c.getString(R.string.hidden_apps_count, Apps.get(c).hiddenApps().size()),
        };
        Dialogs.show(c, new AlertDialog.Builder(c, Ui.DIALOG).setTitle(c.getString(R.string.apps_manage)).setItems(items, (d, w) -> {
            if (w < 2) {
                p.edit().putBoolean("byUse", w == 1).apply();
                refilter(true);
            } else {
                hiddenDialog();
            }
        }).create());
    }

    private void hiddenDialog() {
        final Context c = getContext();
        final List<Apps.App> hidden = Apps.get(c).hiddenApps();
        if (hidden.isEmpty()) {
            Toast.makeText(c, c.getString(R.string.toast_no_hidden), Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[hidden.size()];
        final boolean[] keep = new boolean[hidden.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = hidden.get(i).label;
            keep[i] = true;
        }
        Dialogs.show(c, new AlertDialog.Builder(c, Ui.DIALOG).setTitle(c.getString(R.string.untick_to_show))
                .setMultiChoiceItems(names, keep, (d, w, on) -> keep[w] = on)
                .setPositiveButton(c.getString(R.string.action_save), (d, w) -> {
                    for (int i = 0; i < keep.length; i++) if (!keep[i]) Apps.get(c).setHidden(hidden.get(i), false);
                    refilter(false);
                })
                .setNegativeButton(c.getString(R.string.action_cancel), null)
                .create());
    }

    @Override public void onAppsChanged() {
        refilter(false);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Apps.get(getContext()).add(this);
    }

    /**
     * Every visit starts on the first page, where the apps opened last lead, unless it goes on from a screen this one
     * replaced. The speed is followed only while shown.
     */
    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        if (v == visible) return;
        if (v) {
            Loc.get(getContext()).add(this);
            visible = true;
            postDelayed(this, 2000);
            // Filling in the screen this one replaced asked for the first page, but that visit goes on where it was.
            toFirst = !resumed;
            resumed = false;
            refilter(toFirst);
        } else {
            visible = false;
            grid.letGo();
            removeCallbacks(this);
            Loc.get(getContext()).remove(this);
        }
    }

    @Override protected void onDetachedFromWindow() {
        Apps.get(getContext()).remove(this);
        super.onDetachedFromWindow();
    }
}
