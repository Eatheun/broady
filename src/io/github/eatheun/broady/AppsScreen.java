package io.github.eatheun.broady;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.github.eatheun.broady.cards.AppGrid;
import io.github.eatheun.broady.cards.MiniPlayer;
import io.github.eatheun.broady.core.AppOrder;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.broady.ui.ScreenRoom;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Choice;
import io.github.eatheun.kit.Field;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Pages;
import io.github.eatheun.kit.Style;

/**
 * The All Apps screen: search, a filter for the kind of app, a paged grid and the mini player, beside the shell the layout
 * places. The shell is the one navigation, so there is no button back to Home here: the shell carries it. The filter stands
 * in the row of the title, and gets a row of its own where that has no room for it.
 *
 * <p>Nothing is typed while the car moves: search works only while GPS says it stands still ({@link Loc#parked}). A search
 * starts among all apps, and a filter tapped after that narrows it. While its keyboard is up, the mini player and a filter in
 * a row of its own make way: the grid stands right under the search field and ends above the keyboard, with one row of apps
 * to a page ({@link #place}).
 */
final class AppsScreen extends FrameLayout implements Apps.Listener, AppGrid.Host, Loc.Listener, Runnable,
        ViewTreeObserver.OnGlobalLayoutListener {
    private static final int[] TAB_CAT = {-1, Apps.NAV, Apps.MEDIA, Apps.SYSTEM};
    /** The keyboard covers more of the window than this, in units, and the navigation bar less. */
    private static final float KEYBOARD_H = 120;
    /** How much wider the filter is in a row of its own than its words need, in units. */
    private static final float FILTER_MORE = 64;

    private final Field search;
    private final Choice filter;
    private final AppGrid grid;
    private final Pages marks;
    private final Label empty;
    private final MiniPlayer mini;
    private final AppMenus menus;
    /** Whether the filter has a row of its own, and where things are without the keyboard. */
    private final boolean filterRow;
    private final AppsRoom rest;
    /** How far down the screen can be seen above the keyboard, in units, 0 without one; and what the grid is placed for. */
    private float seen, placed = -1;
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

    /**
     * The screen on {@code w} by {@code h} units beside the shell. {@code openArcade} opens the arcade from a tile of its
     * own, or is null for none.
     */
    AppsScreen(Context c, float w, float h, Runnable openArcade) {
        super(c);
        setClipChildren(false);
        this.openArcade = openArcade;
        arcade = openArcade == null ? null
                : new Apps.App(new ComponentName(c, "arcade"), c.getString(R.string.nav_arcade), Apps.SYSTEM, null);
        menus = new AppMenus(c, this::refilter, this::say);
        Style style = Theme.style;
        ScreenRoom screen = new ScreenRoom(w, h);
        Label title = new Label(c, style, Label.Kind.STRONG, Style.TITLE, c.getString(R.string.apps_title));
        filter = new Choice(c, style, Style.MID, 0, this::setTab, c.getString(R.string.tab_all), c.getString(R.string.tab_nav),
                c.getString(R.string.tab_media), c.getString(R.string.tab_system));
        String parked = c.getString(R.string.apps_search_parked);
        search = new Field(c, style, c.getDrawable(R.drawable.ic_search), parked)
                .roomFor(parked, c.getString(R.string.apps_search_hint));
        Button manage = Button.words(c, style, Button.Kind.PLAIN, c.getString(R.string.apps_manage))
                .icon(c.getDrawable(R.drawable.ic_sort)).drawn(Style.MID);
        manage.setOnClickListener(v -> menus.arrange());

        // Manage and the search are at the end of the row, and the filter in the middle of what the title leaves.
        float side = ScreenRoom.SIDE, manageW = wide(manage), manageX = w - side - manageW;
        float searchW = wide(search), searchX = manageX - side - searchW;
        float titleX = side + ScreenRoom.TITLE_IN, titleW = wide(title), filterW = wide(filter);
        float middle = titleX + titleW + side, between = searchX - side - middle;
        filterRow = filterW > between;
        float titleRoom = filterRow ? searchX - side - titleX : titleW;
        float bar = filterRow ? Math.min(filterW + FILTER_MORE, screen.wide) : filterW;
        rest = AppsRoom.of(screen, filterRow);
        addView(title, Stage.at(titleX, screen.title, titleRoom, ScreenRoom.TITLE_H));
        addView(filter, Stage.at(filterRow ? (w - bar) / 2 : middle + (between - bar) / 2, rest.filter, bar, ScreenRoom.TITLE_H));
        // This screen does not clip its parts, for their shadows, so a change in one draws all of it again. The field has
        // no shadow and stands in a frame that clips it: its caret, which blinks, draws only the field again.
        FrameLayout frame = new FrameLayout(c);
        frame.addView(search);
        addView(frame, Stage.at(searchX, screen.title, searchW, ScreenRoom.TITLE_H));
        addView(manage, Stage.at(manageX, screen.title, manageW, ScreenRoom.TITLE_H));
        listenToSearch();

        grid = new AppGrid(c, w, side, this);
        addView(grid, Stage.at(0, 0, w, 0));
        marks = new Pages(c, style);
        addView(marks, Stage.at(0, 0, w, AppsRoom.MARKS_H));
        grid.setOnPage(marks::show);
        empty = new Label(c, style, Label.Kind.QUIET, Style.TEXT, c.getString(R.string.apps_empty));
        empty.setTextAlignment(TEXT_ALIGNMENT_CENTER);
        addView(empty, Stage.at(side, 0, screen.wide, 0));
        mini = new MiniPlayer(c);
        addView(mini, Stage.at(side, screen.player, screen.wide, ScreenRoom.PLAYER_H));
        place();
        setTab(0);
    }

    /** How wide a part is with nothing to hold it back, in units. */
    private static float wide(View part) {
        part.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
        return part.getMeasuredWidth() / Env.s;
    }

    private void listenToSearch() {
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        // Without this the landscape keyboard covers the whole screen with its own text box.
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        // Until the first visit asks whether the car is parked.
        search.setEnabled(false);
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
    }

    private void setTab(int i) {
        tab = i;
        filter.choose(i);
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
        if (placed != seen) place();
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
            Rect screen = new Rect();
            int[] at = new int[2], window = new int[2];
            getWindowVisibleDisplayFrame(screen);
            getLocationOnScreen(at);
            getRootView().getLocationOnScreen(window);
            if (window[1] + getRootView().getHeight() - screen.bottom > Env.px(KEYBOARD_H)) free = (screen.bottom - at[1]) / Env.s;
        }
        if (free == seen) return;
        seen = free;
        refilter(false);
    }

    /** Put the grid between the search field and the keyboard, or back in its place without one. */
    private void place() {
        placed = seen;
        boolean typing = seen > 0;
        filter.setVisibility(typing && filterRow ? GONE : VISIBLE);
        mini.setVisibility(typing ? GONE : VISIBLE);
        AppsRoom room = typing ? rest.over(seen) : rest;
        move(grid, room.grid, room.gridH);
        move(empty, room.grid, room.gridH);
        move(marks, room.marks, AppsRoom.MARKS_H);
        grid.setRows(typing ? 1 : AppGrid.ROWS, room.gridH);
    }

    private static void move(View v, float y, float h) {
        LayoutParams lp = (LayoutParams) v.getLayoutParams();
        lp.topMargin = Env.px(y);
        lp.height = Env.px(h);
        v.setLayoutParams(lp);
    }

    /** A short message above the mini player, whose buttons it must not cover. */
    private void say(String text) {
        int[] at = new int[2];
        mini.getLocationInWindow(at);
        Messages.sayAbove(getContext(), text, getRootView().getHeight() - at[1] + Env.px(12));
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

    @Override public Drawable sign(Apps.App a) {
        return a == arcade ? getContext().getDrawable(R.drawable.ic_arcade) : null;
    }

    /** A long press on an app; the arcade's tile is no app and has none of this. */
    @Override public void menu(Apps.App a) {
        if (a != arcade) menus.open(a);
    }

    @Override public void onAppsChanged() {
        menus.onAppsChanged();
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
            seen = 0;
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
