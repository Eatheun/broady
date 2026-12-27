package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;

/**
 * A 6x2 app grid per page, or 6x1 while there is room for one row only; swipe left or right, or go past the end of a
 * row with a key, to change page. A page's cells are built when it comes into view, and go again once it is more than
 * one page away or, but for the first page's, once the grid is hidden.
 */
public final class AppGrid extends FrameLayout {
    public interface Host {
        public void open(Apps.App a);

        public void menu(Apps.App a);

        /** Draw the icon of a tile that is no app, which has none of its own. */
        public void icon(Apps.App a, ImageView into);
    }

    public interface PageListener {
        public void onPage(int page, int pages);
    }

    public static final int COLS = GridRules.COLS;
    /** The rows at full size: the margin above them, the step from one to the next, and a cell's height. */
    private static final float TOP = 28, ROW_STEP = 168, CELL_H = 160;
    /** The least margin above a single row. */
    private static final float MIN_TOP = 4;
    /** A page's width in six columns. */
    private final float cellW;
    /** A cell's height and its icon, and the rows, shrunk to fit a shorter page ({@link #setRows}). */
    private float cellH, top, rowStep, iconSize;
    /** The apps on a page. */
    private int per = COLS;
    /** The app that has the focus while the cells are built again at another size, else null. */
    private Apps.App focused;

    private final float pageDesign;
    private final Host host;
    private final FrameLayout strip;
    /** The cells on the strip. An app that is updated or gets another name or icon is another {@link Apps.App}. */
    private final Map<Apps.App, View> cells = new HashMap<>();
    private final int slop;
    /** 1 when the next page lies to the right, -1 when it lies to the left (right-to-left). */
    private final int dir = Stage.rtl ? -1 : 1;
    private PageListener pageListener;
    private VelocityTracker vt;
    private int page, pages = 1;
    /** From {@link #setApps}: the apps on the grid, and which pages have cells. */
    private List<Apps.App> apps = Collections.emptyList();
    private boolean[] built = new boolean[1];
    /** The finger followed, by its pointer id, where it came down, and where the strip was then. */
    private int finger;
    private float downX, downY, startTx;
    /** The page follows the finger; the rest of this touch does nothing, as the app's menu is up. */
    private boolean dragging, ignored;
    /** A touch is under way, or its tap still has to be carried out; and what waits for its end. */
    private boolean held;
    private Runnable waiting;
    private final Runnable released = this::released;

    /** A grid whose pages are {@code pageWidth} by {@code pageHeight} units. */
    public AppGrid(Context c, float pageWidth, float pageHeight, Host host) {
        super(c);
        pageDesign = pageWidth;
        this.host = host;
        cellW = pageWidth / COLS;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        strip = new FrameLayout(c);
        // One finger at a time: a second one never presses another app.
        setMotionEventSplittingEnabled(false);
        strip.setMotionEventSplittingEnabled(false);
        addView(strip, new LayoutParams(Env.px(pageWidth), LayoutParams.MATCH_PARENT));
        setRows(GridRules.ROWS, pageHeight);
    }

    /**
     * Pages of this many rows, one or two, in a height of {@code pageHeight} units. The cells there are have another
     * size, so they go; {@link #setApps} must follow, and shows the page with the same apps, the focus on the one that
     * had it. A single row keeps its size and gives up the margin above it first.
     */
    public void setRows(int rows, float pageHeight) {
        strip.animate().cancel();
        int first = page * per;
        for (Map.Entry<Apps.App, View> cell : cells.entrySet()) {
            if (cell.getValue().isFocused()) focused = cell.getKey();
        }
        if (focused != null) {
            first = apps.indexOf(focused);
            // Else Android moves the focus to the search field, which brings the keyboard up.
            strip.setFocusableInTouchMode(true);
            strip.requestFocus();
        }
        strip.removeAllViews();
        cells.clear();
        built = new boolean[pages];
        per = COLS * rows;
        page = first / per;
        if (rows == 1) {
            top = Math.max(MIN_TOP, Math.min(TOP, pageHeight - CELL_H));
            cellH = Math.min(CELL_H, pageHeight - top);
        } else {
            float fit = Math.min(1f, pageHeight / (TOP + ROW_STEP + CELL_H));
            top = TOP * fit;
            cellH = CELL_H * fit;
            rowStep = ROW_STEP * fit;
        }
        iconSize = cellH - 48;
    }

    public void setOnPage(PageListener l) {
        pageListener = l;
    }

    /** The page in view, from 0, counted in pages of two rows. */
    public int page() {
        return page * per / (COLS * GridRules.ROWS);
    }

    /** Show this page, or the last one there is, when apps next go on without going back to the first. */
    public void startAt(int p) {
        page = p;
    }

    /**
     * Run this now, or once the finger on the grid is up and its tap is carried out: cells that change under a finger
     * lose the tap. Only the last one given while a finger is down is run.
     */
    public void whenFree(Runnable r) {
        waiting = r;
        if (!held) released();
    }

    private void released() {
        held = false;
        Runnable r = waiting;
        waiting = null;
        if (r != null) r.run();
    }

    /** The grid is hidden: only the first page, where the next visit starts, keeps its cells. */
    public void letGo() {
        strip.animate().cancel();
        removeCallbacks(released);
        held = false;
        waiting = null;
        keep(0, 0);
    }

    /** Show these apps in this order: only the page in view gets its cells. */
    public void setApps(List<Apps.App> list, boolean reset) {
        strip.animate().cancel();
        Map<Apps.App, View> had = new HashMap<>(cells);
        strip.removeAllViews();
        cells.clear();
        apps = list;
        pages = Math.max(1, (list.size() + per - 1) / per);
        built = new boolean[pages];
        LayoutParams lp = (LayoutParams) strip.getLayoutParams();
        lp.width = Env.px(pageDesign) * pages;
        strip.setLayoutParams(lp);
        page = reset ? 0 : Math.min(page, pages - 1);
        strip.setTranslationX(rest());
        buildPage(page, had);
        if (focused != null) {
            View now = cells.get(focused);
            focused = null;
            if (now != null) now.requestFocus();
            strip.setFocusable(false);
        }
        if (pageListener != null) pageListener.onPage(page, pages);
    }

    /** Take the cells off every page but these. */
    private void keep(int first, int last) {
        for (int p = 0; p < pages; p++) {
            if (!built[p] || p >= first && p <= last) continue;
            built[p] = false;
            for (int i = p * per; i < end(p); i++) strip.removeView(cells.remove(apps.get(i)));
        }
    }

    /** One past the last app of a page. */
    private int end(int p) {
        return Math.min(apps.size(), (p + 1) * per);
    }

    /** Give a page its cells as it comes into view, unless it has them or is past the last. */
    private void buildPage(int p) {
        buildPage(p, Collections.emptyMap());
    }

    /** As {@link #buildPage(int)}, with the cells there already are for some apps. */
    private void buildPage(int p, Map<Apps.App, View> had) {
        if (p >= pages || built[p]) return;
        built[p] = true;
        prepare(p);
        // The next page's icons too, so they are there when it slides in.
        prepare(p + 1);
        for (int i = p * per; i < end(p); i++) {
            Apps.App a = apps.get(i);
            View v = had.get(a);
            if (v == null) v = cell(a);
            cells.put(a, v);
            strip.addView(v, Stage.at(p * pageDesign + i % COLS * cellW, top + i % per / COLS * rowStep, cellW, cellH));
        }
    }

    private void prepare(int p) {
        for (int i = p * per; i < end(p); i++) {
            if (apps.get(i).icon != null) apps.get(i).icon.prepare();
        }
    }

    private View cell(final Apps.App a) {
        Context c = getContext();
        FrameLayout f = new FrameLayout(c) {
            /** Where the cell is drawn: Android's search for the next focus does not count the strip's translation. */
            @Override public void getFocusedRect(Rect r) {
                super.getFocusedRect(r);
                r.offset(Math.round(strip.getTranslationX()), 0);
            }
        };
        f.setContentDescription(a.label);
        ImageView iv = Stage.add(f, new ImageView(c), (cellW - iconSize) / 2f, 0, iconSize, iconSize);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (a.icon != null) iv.setImageDrawable(a.icon.drawable(getResources()));
        else host.icon(a, iv);
        TextView t = Stage.add(f, Words.text(c, 24, Words.medium, Theme.INK), 4, cellH - 36, cellW - 8, 36);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        Words.textIn(t, a.label, 24, cellW - 8);
        Shapes.pressable(f, 24);
        f.setOnClickListener(x -> host.open(a));
        f.setOnLongClickListener(x -> {
            // The menu is up: the finger that is still down moves nothing behind it.
            ignored = true;
            settle();
            host.menu(a);
            return true;
        });
        return f;
    }

    private int pageWidth() {
        return Env.px(pageDesign);
    }

    /** Where the strip is when the page in view is at rest. */
    private float rest() {
        return -page * pageWidth() * dir;
    }

    private void snap(int target) {
        page = Math.max(0, Math.min(pages - 1, target));
        buildPage(page);
        strip.animate().translationX(rest()).setDuration(Theme.still ? 0 : 220)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> keep(page - 1, page + 1)).start();
        if (pageListener != null) pageListener.onPage(page, pages);
    }

    /** Go on to the page in view when a touch stopped the slide to it. */
    private void settle() {
        if (strip.getTranslationX() != rest()) snap(page);
    }

    /** Every touch on the grid comes through here first, whether an app or the grid itself takes it. */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) down(e);
        if (action == MotionEvent.ACTION_POINTER_UP) lifted(e);
        if (vt != null) vt.addMovement(e);
        boolean taken = super.dispatchTouchEvent(e);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) up(e, action == MotionEvent.ACTION_UP);
        return taken;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        return e.getActionMasked() == MotionEvent.ACTION_MOVE ? move(e) : dragging;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) move(e);
        return true;
    }

    private void down(MotionEvent e) {
        finger = e.getPointerId(0);
        downX = e.getX();
        downY = e.getY();
        dragging = false;
        ignored = false;
        held = true;
        removeCallbacks(released);
        recycle();
        vt = VelocityTracker.obtain();
        strip.animate().cancel();
        startTx = strip.getTranslationX();
    }

    /** One of several fingers is up: when it was the one followed, another goes on from where that one was. */
    private void lifted(MotionEvent e) {
        int was = e.getActionIndex();
        if (e.getPointerId(was) != finger) return;
        int now = was == 0 ? 1 : 0;
        finger = e.getPointerId(now);
        downX += e.getX(now) - e.getX(was);
        downY += e.getY(now) - e.getY(was);
    }

    /** Follow the finger; true when the touch is no press of an app any more. */
    private boolean move(MotionEvent e) {
        int at = e.findPointerIndex(finger);
        if (ignored || at < 0) return false;
        float dx = e.getX(at) - downX, dy = Math.abs(e.getY(at) - downY);
        if (!dragging && Math.abs(dx) > slop && Math.abs(dx) > dy) dragging = true;
        // Nothing moves up or down here, so a press may wobble that way more than sideways before it is no tap.
        if (!dragging) return dy > 4 * slop;
        float tx = (startTx + dx) * dir, min = -(pages - 1) * pageWidth();
        // Hold at the ends: a swipe past the first/last page only moves a third of the way.
        if (tx > 0) tx /= 3f;
        else if (tx < min) tx = min + (tx - min) / 3f;
        strip.setTranslationX(tx * dir);
        // The one or two pages in view.
        int first = Math.max(0, (int) (-tx / pageWidth()));
        buildPage(first);
        if (tx < -first * pageWidth()) buildPage(first + 1);
        return true;
    }

    /** The last finger is up, or Android took the touch over, which turns no page. */
    private void up(MotionEvent e, boolean done) {
        int at = e.findPointerIndex(finger);
        if (dragging && done && at >= 0) {
            vt.computeCurrentVelocity(1000);
            snap(page + GridRules.turn((e.getX(at) - downX) * dir, vt.getXVelocity(finger) * dir, pageWidth()));
        } else {
            settle();
        }
        dragging = false;
        recycle();
        // The tap itself was posted just now, so this comes after it.
        post(released);
    }

    private void recycle() {
        if (vt != null) {
            vt.recycle();
            vt = null;
        }
    }

    /** Keys reach only the apps of the page in view; the page beside it may have cells too. */
    @Override public void addFocusables(ArrayList<View> views, int direction, int mode) {
        if (page >= pages || !built[page]) return;
        for (int i = page * per; i < end(page); i++) cells.get(apps.get(i)).addFocusables(views, direction, mode);
    }

    /** Left and right go along the row and on to the page beside it; next and previous go through all the apps. */
    @Override public View focusSearch(View focused, int direction) {
        boolean ahead = direction == FOCUS_FORWARD, inOrder = ahead || direction == FOCUS_BACKWARD;
        if (inOrder || direction == FOCUS_LEFT || direction == FOCUS_RIGHT) {
            int step = inOrder ? (ahead ? 1 : -1) : direction == FOCUS_RIGHT ? dir : -dir;
            for (int i = page * per; i < end(page); i++) {
                if (cells.get(apps.get(i)) != focused) continue;
                int to = inOrder ? i + step : GridRules.beside(i, step, apps.size(), per);
                if (to < 0 || to >= apps.size()) break;
                if (to / per != page) snap(to / per);
                return cells.get(apps.get(to));
            }
        }
        return super.focusSearch(focused, direction);
    }

    /** Page indicator dots below the grid. */
    public static final class Dots extends View {
        private final Paint on = new Paint(Paint.ANTI_ALIAS_FLAG), off = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int page, pages = 1;

        public Dots(Context c) {
            super(c);
            // A decorative page indicator.
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            on.setColor(Theme.ACCENT);
            off.setColor(Theme.OFF);
        }

        public void set(int p, int n) {
            page = p;
            pages = n;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            if (pages <= 1) return;
            float r = Env.pxf(5), gap = Env.pxf(12), w = pages * 2 * r + (pages - 1) * gap;
            float x = (getWidth() - w) / 2f + r, cy = getHeight() / 2f;
            int at = Stage.rtl ? pages - 1 - page : page;
            for (int i = 0; i < pages; i++, x += 2 * r + gap) c.drawCircle(x, cy, r, i == at ? on : off);
        }
    }
}
