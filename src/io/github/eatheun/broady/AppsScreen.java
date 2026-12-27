package io.github.eatheun.broady;

import android.app.Activity;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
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
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import io.github.eatheun.broady.cards.AppGrid;
import io.github.eatheun.broady.cards.MiniPlayer;
import io.github.eatheun.broady.cards.Shortcuts;
import io.github.eatheun.broady.core.AppOrder;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Choice;
import io.github.eatheun.kit.Popup;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Style;
import io.github.eatheun.kit.TickBox;

/** The All Apps screen: search, category tabs, a paged grid and the mini player, under the shell the layout places.
 *  The shell is the one navigation, so there is no button back to Home here: the shell carries it.
 *  Nothing is typed while the car moves: search works only while GPS says it stands still ({@link Loc#parked}).
 *  A search starts among all apps, and a tab tapped after that narrows it. While its keyboard is up, the tabs and the
 *  mini player make way: the card starts right under the search field and ends above the keyboard, with one row of apps
 *  to a page ({@link #place}). */
final class AppsScreen extends FrameLayout implements Apps.Listener, AppGrid.Host, Loc.Listener, Runnable,
        ViewTreeObserver.OnGlobalLayoutListener {
    private static final int[] TAB_CAT = {-1, Apps.NAV, Apps.MEDIA, Apps.SYSTEM};
    private static final float TAB_W = 164;
    /** The strip for the page dots at the bottom of the card. */
    private static final float DOTS_H = 20;
    /** The keyboard covers more of the window than this, in units, and the navigation bar less. */
    private static final float KEYBOARD_H = 120;
    /** The least height of the card over a tall keyboard: a row of apps no lower than a touch target, and the dots. */
    private static final float CARD_MIN = 84 + DOTS_H;

    private final EditText search;
    private final TextView[] tabs;
    private final View[] seps;
    private final AppGrid grid;
    private final AppGrid.Dots dots;
    private final TextView empty;
    private final View bar, card, mini;
    /** Where the card is without the keyboard, and with it, and where the mini player is, in units. */
    private final float cardY, cardH, typingY, miniY;
    /** How far down the screen can be seen above the keyboard, in units, 0 without one; and what the card is placed for. */
    private float room, placed;
    /** The menu of an app, or its list of shortcuts, while it is up, and that app. */
    private Dialog menu;
    private Apps.App menuOf;
    /** The tile of the arcade, first among all apps, and what opens it; null when the shell has a button for it. */
    private final Apps.App arcade;
    private final Runnable openArcade;
    private int tab;
    /** What is typed in search, as {@link Apps#query} gives it. */
    private String query = "";
    private boolean visible;
    /** The next time it is seen goes on with the visit of the screen this one replaced ({@link #resume}). */
    private boolean resumed;
    /** The grid goes to its first page when it is next filled. */
    private boolean toFirst;
    /** When a visit began, in uptime and before the screen was built if it is the first one; 0 once a frame is drawn. */
    long began;

    /** The screen is {@code w} wide; the content runs from {@code edge} to {@code far} short of the far edge.
     *  {@code topClear} and {@code bottomClear} are what a shell along the top or the bottom covers of the screen, else
     *  0: the content is laid out below or above it, and the grid's rows fit the height that leaves. {@code openArcade} opens the arcade from a tile of its own,
     *  or is null for none. */
    AppsScreen(Context c, float w, float edge, float far, float topClear, float bottomClear, Runnable openArcade) {
        super(c);
        this.openArcade = openArcade;
        arcade = openArcade == null ? null
                : new Apps.App(new ComponentName(c, "arcade"), c.getString(R.string.nav_arcade), Apps.SYSTEM, null);
        String[] tabNames = {c.getString(R.string.tab_all), c.getString(R.string.tab_nav),
            c.getString(R.string.tab_media), c.getString(R.string.tab_system)};
        tabs = new TextView[tabNames.length];
        seps = new View[tabNames.length - 1];
        TextView aturText = Words.text(c, 24, Words.medium, Theme.INK);
        aturText.setText(c.getString(R.string.apps_manage));
        // The Manage button is 108 wide, or wider for a longer label; the search field then moves towards the title.
        float more = Math.max(0, Math.min(120, Words.width(aturText) + 10 - 54));
        float wide = w - far - edge, end = w - far;
        // The search and Manage row, 76 deep, then the tabs and the card; with a top or bottom shell the rows pack
        // tighter so the card and the mini player still fit beside it.
        float rowY = topClear > 0 ? topClear + 4 : 24, tabsY = rowY + 90;
        cardY = tabsY + 98;
        typingY = rowY + 76 + 4;
        miniY = bottomClear > 0 ? Stage.H - bottomClear - 98 : topClear > 0 ? Stage.H - 98 : 606;
        TextView title = Stage.add(this, Words.text(c, 52, Words.bold, Theme.INK), edge + 12, rowY + 6,
                end - 548 - edge - more, 64);
        title.setText(c.getString(R.string.apps_title));

        FrameLayout box = Stage.add(this, new FrameLayout(c), end - 504 - more, rowY, 382, 76);
        box.setBackground(Shapes.card(32));
        Stage.add(box, Shapes.icon(c, R.drawable.ic_search, Theme.INK), 22, 22, 32, 32);
        search = new EditText(c);
        search.setBackground(null);
        // The field fills its box, so a tap on the magnifier is one on the field.
        search.setPaddingRelative(Env.px(64), 0, Env.px(18), 0);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_PX, Env.pxf(24) * Words.scale);
        search.setTypeface(Words.regular);
        search.setTextColor(Theme.INK);
        search.setHintTextColor(Theme.INK_2);
        search.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        // Without this the landscape keyboard covers the whole screen with its own text box.
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        Stage.add(box, search, 0, 0, 382, 76);
        // Until the first visit asks whether the car is parked.
        search.setEnabled(false);
        search.setHint(c.getString(R.string.apps_search_parked));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { }

            @Override public void onTextChanged(CharSequence s, int a, int b, int n) { }

            @Override public void afterTextChanged(Editable s) {
                boolean searching = !query.isEmpty();
                query = Apps.query(s.toString());
                if (!searching && !query.isEmpty()) setTab(0);
                else refilter(true);
            }
        });
        // Keys can leave the field with the keyboard up.
        search.setOnFocusChangeListener((v, on) -> {
            if (!on) closeKeyboard();
            post(this::onGlobalLayout);
        });
        search.setOnEditorActionListener((v, id, ev) -> {
            hideKeyboard();
            return true;
        });

        FrameLayout atur = Stage.add(this, new FrameLayout(c), end - 108 - more, rowY, 108 + more, 76);
        atur.setBackground(Shapes.card(22));
        Stage.add(atur, Shapes.icon(c, R.drawable.ic_sort, Theme.INK), 16, 24, 28, 28);
        Stage.add(atur, aturText, 52, 0, 54 + more, 76);
        aturText.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);
        atur.setContentDescription(c.getString(R.string.apps_manage));
        Shapes.pressable(atur, 22);
        atur.setOnClickListener(v -> arrange());

        FrameLayout tabBar = Stage.add(this, new FrameLayout(c), edge + 12, tabsY, TAB_W * tabNames.length, 84);
        bar = tabBar;
        bar.setBackground(Shapes.card(28));
        for (int i = 0; i < tabNames.length; i++) {
            final int k = i;
            TextView t = Stage.add(tabBar, Words.text(c, 24, Words.medium, Theme.INK_2), i * TAB_W + 4, 4, TAB_W - 8, 76);
            t.setGravity(Gravity.CENTER);
            t.setText(tabNames[i]);
            t.setOnClickListener(v -> setTab(k));
            tabs[i] = t;
        }
        for (int i = 0; i < seps.length; i++) {
            seps[i] = Stage.add(tabBar, new View(c), (i + 1) * TAB_W, 25, 1.5f, 34);
            seps[i].setBackgroundColor(Theme.EDGE);
            seps[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        cardH = miniY - 12 - cardY;
        FrameLayout list = Stage.add(this, new FrameLayout(c), edge, cardY, wide, cardH);
        card = list;
        card.setBackground(Shapes.card());
        grid = Stage.add(list, new AppGrid(c, wide, cardH - DOTS_H, this), 0, 0, wide, cardH - DOTS_H);
        dots = Stage.add(list, new AppGrid.Dots(c), 0, cardH - DOTS_H, wide, DOTS_H);
        empty = Words.text(c, 24, Words.medium, Theme.INK_2);
        list.addView(empty, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        empty.setGravity(Gravity.CENTER);
        empty.setText(c.getString(R.string.apps_empty));
        grid.setOnPage(dots::set);

        mini = Stage.add(this, new MiniPlayer(c, wide), edge, miniY, wide, 90);

        setTab(0);
    }

    private void setTab(int i) {
        tab = i;
        for (int k = 0; k < tabs.length; k++) {
            boolean on = k == i;
            tabs[k].setSelected(on);
            tabs[k].setBackground(on ? Shapes.accent(24) : null);
            tabs[k].setTextColor(on ? Theme.ON_ACCENT : Theme.INK_2);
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
        // Text is there only while the car is parked, and goes when it moves off.
        allowSearch(was.search.isEnabled());
        search.setText(was.search.getText().toString());
        setTab(was.tab);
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
        if (placed != room) place();
        Apps apps = Apps.get(getContext());
        int cat = TAB_CAT[tab];
        final List<Apps.App> out = new ArrayList<>();
        for (Apps.App a : apps.visible()) {
            if (cat >= 0 && a.cat != cat) continue;
            if (!a.matches(query)) continue;
            out.add(a);
        }
        if (apps.prefs().getBoolean("byUse", false)) {
            // Stable order: apps with the same open count stay in alphabetical order.
            Collections.sort(out, (x, y) -> Integer.compare(apps.count(y), apps.count(x)));
        } else {
            AppOrder.recentFirst(out, apps.recent(), AppGrid.COLS);
        }
        if (arcade != null && cat < 0 && arcade.matches(query)) out.add(0, arcade);
        grid.setApps(out, toFirst);
        toFirst = false;
        empty.setVisibility(out.isEmpty() && apps.loaded() ? View.VISIBLE : View.GONE);
    }

    /** Every change of the layout while shown, as the keyboard makes when it comes or goes: see what it leaves free. */
    @Override public void onGlobalLayout() {
        float free = 0;
        if (visible && search.hasFocus()) {
            Rect seen = new Rect();
            int[] at = new int[2], window = new int[2];
            getWindowVisibleDisplayFrame(seen);
            getLocationOnScreen(at);
            getRootView().getLocationOnScreen(window);
            float unit = Env.pxf(Stage.scale());
            if (window[1] + getRootView().getHeight() - seen.bottom > KEYBOARD_H * unit) free = (seen.bottom - at[1]) / unit;
        }
        if (free == room) return;
        room = free;
        refilter(false);
    }

    /** Put the card between the search field and the keyboard, or back in its place under the tabs without one. */
    private void place() {
        placed = room;
        boolean typing = room > 0;
        bar.setVisibility(typing ? GONE : VISIBLE);
        mini.setVisibility(typing ? GONE : VISIBLE);
        float y = typing ? typingY : cardY, h = typing ? Math.max(CARD_MIN, Math.min(cardH, room - 4 - y)) : cardH;
        move(card, y, h);
        move(grid, 0, h - DOTS_H);
        move(dots, h - DOTS_H, DOTS_H);
        grid.setRows(typing ? 1 : 2, h - DOTS_H);
    }

    private static void move(View v, float y, float h) {
        LayoutParams lp = (LayoutParams) v.getLayoutParams();
        lp.topMargin = Env.px(y);
        lp.height = Env.px(h);
        v.setLayoutParams(lp);
    }

    /** A short message above the mini player, whose buttons it must not cover. */
    private void say(String text) {
        // The stage is in the middle of the window, scaled about it.
        float up = Stage.H / 2 - miniY + 12;
        Messages.sayAbove(getContext(), text, Env.px(Stage.screenH / 2 + up * Stage.scale()));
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
        closeKeyboard();
        search.clearFocus();
    }

    private void closeKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    @Override public void open(Apps.App a) {
        hideKeyboard();
        if (a == arcade) openArcade.run();
        else Apps.get(getContext()).launch(getContext(), a);
    }

    @Override public void icon(Apps.App a, ImageView into) {
        if (a != arcade) return;
        into.setBackground(Shapes.accent(28));
        into.setImageResource(R.drawable.ic_arcade);
        into.setImageTintList(ColorStateList.valueOf(Theme.ON_ACCENT));
        int pad = into.getLayoutParams().height / 5;
        into.setPadding(pad, pad, pad, pad);
    }

    /** A long press on an app; the arcade's tile is no app and has none of this. */
    @Override public void menu(final Apps.App a) {
        if (a == arcade) return;
        final Context c = getContext();
        Popup p = new Popup(c, Theme.style, a.label).wide(480)
                .add(Row.title(c, Theme.style, a.label).picture(picture(a), 48));
        menu(a, p.rows(Arrays.asList(
                p.row(c.getString(R.string.menu_add_shortcut), ifInstalled(a, () -> addToShortcut(a))),
                p.row(c.getString(R.string.menu_app_info), ifInstalled(a, () -> Env.start(c, new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg(), null))))),
                p.row(c.getString(R.string.menu_hide), ifInstalled(a, () -> {
                    Apps.get(c).setHidden(a, true);
                    refilter(false);
                    say(c.getString(R.string.toast_app_hidden, a.label));
                })))));
    }

    private Drawable picture(Apps.App a) {
        return a.icon == null ? null : a.icon.drawable(getResources());
    }

    private Runnable ifInstalled(Apps.App a, Runnable does) {
        return () -> {
            if (Apps.get(getContext()).installed(a)) does.run();
        };
    }

    /** Show a dialog about {@code a}, which closes when that app is removed. */
    private void menu(Apps.App a, Dialog d) {
        menuOf = a;
        menu = d;
        d.setOnDismissListener(x -> {
            if (menu == d) menu = null;
        });
        Dialogs.show(getContext(), d);
    }

    private void addToShortcut(final Apps.App a) {
        final Context c = getContext();
        String which = c.getString(R.string.replace_which);
        Popup p = new Popup(c, Theme.style, which).add(Row.title(c, Theme.style, which));
        List<Row> slots = new ArrayList<>();
        int[] shown = Shortcuts.shown(c);
        for (int i = 0; i < Shortcuts.N; i++) {
            Apps.App cur = Shortcuts.get(c, i);
            String name = cur != null ? cur.label : c.getString(R.string.shortcut_empty);
            boolean onCard = Arrays.binarySearch(shown, i) >= 0;
            int slot = i;
            slots.add(p.row((i + 1) + ". " + (onCard ? name : c.getString(R.string.shortcut_not_on_card, name)),
                    () -> putInSlot(a, slot)));
        }
        menu(a, p.rows(slots));
    }

    private void putInSlot(Apps.App a, int slot) {
        Context c = getContext();
        if (!Shortcuts.set(c, slot, a)) return;
        boolean onCard = Arrays.binarySearch(Shortcuts.shown(c), slot) >= 0;
        say(onCard ? c.getString(R.string.toast_added_shortcut, a.label)
                : c.getString(R.string.toast_saved_shortcut, a.label, slot + 1));
    }

    /** The order of the apps, and the way to those that are hidden. */
    private void arrange() {
        final Context c = getContext();
        final SharedPreferences prefs = Apps.get(c).prefs();
        Popup p = new Popup(c, Theme.style, c.getString(R.string.apps_manage));
        p.add(new Choice(c, Theme.style, Style.MID, prefs.getBoolean("byUse", false) ? 1 : 0, i -> p.closeAnd(() -> {
            prefs.edit().putBoolean("byUse", i == 1).apply();
            refilter(true);
        }), c.getString(R.string.sort_az), c.getString(R.string.sort_most_used)), 24, 12, 0);
        String hidden = NumberFormat.getInstance(Env.locale(c)).format(Apps.get(c).hiddenApps().size());
        Dialogs.show(c, p.add(new Row(c, Theme.style, c.getString(R.string.hidden_apps), null)
                .opens(hidden, () -> p.closeAnd(this::hiddenDialog))));
    }

    private void hiddenDialog() {
        final Context c = getContext();
        final List<Apps.App> hidden = Apps.get(c).hiddenApps();
        if (hidden.isEmpty()) {
            say(c.getString(R.string.toast_no_hidden));
            return;
        }
        String untick = c.getString(R.string.untick_to_show);
        List<Row> rows = new ArrayList<>();
        List<Apps.App> show = new ArrayList<>();
        for (Apps.App a : hidden) {
            TickBox hide = new TickBox(c, Theme.style, a.label);
            hide.setChecked(true);
            hide.onChange(on -> {
                if (on) show.remove(a);
                else show.add(a);
            });
            rows.add(new Row(c, Theme.style, a.label, null).picture(picture(a), Style.LOW).toggles(hide));
        }
        Popup p = new Popup(c, Theme.style, untick).add(Row.title(c, Theme.style, untick)).rows(rows)
                .answers(c.getString(R.string.action_cancel), c.getString(R.string.action_save), () -> {
                    for (Apps.App a : show) Apps.get(c).setHidden(a, false);
                    refilter(false);
                });
        // Only this list shows the icons of the hidden apps.
        p.setOnDismissListener(d -> Apps.letGoUnused());
        Dialogs.show(c, p);
    }

    @Override public void onAppsChanged() {
        if (menu != null && Apps.get(getContext()).byKey(menuOf.key()) == null) menu.dismiss();
        refilter(false);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Apps.get(getContext()).add(this);
    }

    /**
     * Every visit starts on the first page, where the apps opened last lead, and with an empty search, unless it goes on from a screen this one
     * replaced. The speed is followed only while shown.
     */
    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        if (v == visible) return;
        if (v) {
            if (!resumed && search.length() > 0) search.setText("");
            // The window keeps its size over the keyboard, but tells what that covers. It slides nothing: the field is
            // at the top.
            keyboardMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
            getViewTreeObserver().addOnGlobalLayoutListener(this);
            Loc.get(getContext()).add(this);
            visible = true;
            postDelayed(this, 2000);
            // Filling in the screen this one replaced asked for the first page, but that visit goes on where it was.
            toFirst = !resumed;
            resumed = false;
            refilter(toFirst);
        } else {
            visible = false;
            getViewTreeObserver().removeOnGlobalLayoutListener(this);
            keyboardMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
            room = 0;
            grid.letGo();
            removeCallbacks(this);
            Loc.get(getContext()).remove(this);
        }
    }

    private void keyboardMode(int adjust) {
        ((Activity) getContext()).getWindow().setSoftInputMode(adjust | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
    }

    @Override protected void onDetachedFromWindow() {
        Apps.get(getContext()).remove(this);
        super.onDetachedFromWindow();
    }
}
