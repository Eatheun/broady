package io.github.eatheun.broady.cards;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Ui;

/** A 6x2 app grid per page; swipe left/right to change page. A page's cells are built when the page first shows. */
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

    public static final int COLS = 6, ROWS = 2, PER = COLS * ROWS;
    /** The rows at full size: the margin above them, the step from one to the next, and a cell's height. */
    private static final float TOP = 28, ROW_STEP = 168, CELL_H = 160;
    /** A cell and its icon, and the rows: a page's width in six columns, the rows shrunk to fit a shorter page. */
    private final float cellW, cellH, top, rowStep, iconSize;

    private final float pageDesign;
    private final Host host;
    private final FrameLayout strip;
    private final Map<String, View> cells = new HashMap<>();
    private final int slop;
    /** 1 when the next page lies to the right, -1 when it lies to the left (right-to-left). */
    private final int dir = Ui.layoutRtl ? -1 : 1;
    private PageListener pageListener;
    private VelocityTracker vt;
    private int page, pages = 1;
    /** From {@link #setApps}: the apps on the grid, and which pages have cells. */
    private List<Apps.App> apps;
    private boolean[] built;
    private float downX, downY, startTx;
    private boolean dragging;

    /** A grid whose pages are {@code pageWidth} by {@code pageHeight} units. */
    public AppGrid(Context c, float pageWidth, float pageHeight, Host host) {
        super(c);
        pageDesign = pageWidth;
        this.host = host;
        float fit = Math.min(1f, pageHeight / (TOP + ROW_STEP + CELL_H));
        cellW = pageWidth / COLS;
        cellH = CELL_H * fit;
        top = TOP * fit;
        rowStep = ROW_STEP * fit;
        iconSize = cellH - 48;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        strip = new FrameLayout(c);
        addView(strip, new LayoutParams(Env.px(pageWidth), LayoutParams.MATCH_PARENT));
    }

    public void setOnPage(PageListener l) {
        pageListener = l;
    }

    /** The page in view, from 0. */
    public int page() {
        return page;
    }

    /** Show this page, or the last one there is, when apps next go on without going back to the first. */
    public void startAt(int p) {
        page = p;
    }

    /** Let go of the apps and their cells when the app list changes: an update can change icons and labels. */
    public void clearCache() {
        strip.removeAllViews();
        cells.clear();
        apps = Collections.emptyList();
    }

    /** Show these apps in this order: only the page in view gets its cells. */
    public void setApps(List<Apps.App> list, boolean reset) {
        strip.removeAllViews();
        apps = list;
        pages = Math.max(1, (list.size() + PER - 1) / PER);
        built = new boolean[pages];
        LayoutParams lp = (LayoutParams) strip.getLayoutParams();
        lp.width = Env.px(pageDesign) * pages;
        strip.setLayoutParams(lp);
        page = reset ? 0 : Math.min(page, pages - 1);
        strip.animate().cancel();
        strip.setTranslationX(-page * pageWidth() * dir);
        buildPage(page);
        if (pageListener != null) pageListener.onPage(page, pages);
    }

    /** Give a page its cells as it comes into view, unless it has them or is past the last. */
    private void buildPage(int p) {
        if (p >= pages || built[p]) return;
        built[p] = true;
        prepare(p);
        // The next page's icons too, so they are there when it slides in.
        prepare(p + 1);
        for (int i = p * PER; i < Math.min(apps.size(), (p + 1) * PER); i++) {
            strip.addView(cell(apps.get(i)),
                    Ui.at(p * pageDesign + i % COLS * cellW, top + i % PER / COLS * rowStep, cellW, cellH));
        }
    }

    private void prepare(int p) {
        for (int i = p * PER; i < Math.min(apps.size(), (p + 1) * PER); i++) {
            if (apps.get(i).icon != null) apps.get(i).icon.prepare();
        }
    }

    private View cell(final Apps.App a) {
        View v = cells.get(a.key());
        if (v != null) return v;
        Context c = getContext();
        FrameLayout f = new FrameLayout(c);
        f.setContentDescription(a.label);
        ImageView iv = Ui.add(f, new ImageView(c), (cellW - iconSize) / 2f, 0, iconSize, iconSize);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (a.icon != null) iv.setImageDrawable(a.icon.drawable(getResources()));
        else host.icon(a, iv);
        TextView t = Ui.add(f, Ui.text(c, 24, Ui.medium, Ui.TEXT), 4, cellH - 36, cellW - 8, 36);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        Ui.textIn(t, a.label, 24, cellW - 8);
        Ui.pressable(f, 24);
        f.setOnClickListener(x -> host.open(a));
        f.setOnLongClickListener(x -> {
            host.menu(a);
            return true;
        });
        cells.put(a.key(), f);
        return f;
    }

    private int pageWidth() {
        return Env.px(pageDesign);
    }

    private void snap(int target) {
        page = Math.max(0, Math.min(pages - 1, target));
        buildPage(page);
        strip.animate().translationX(-page * pageWidth() * dir).setDuration(Ui.reduceMotion ? 0 : 220)
                .setInterpolator(new DecelerateInterpolator()).start();
        if (pageListener != null) pageListener.onPage(page, pages);
    }

    private void track(MotionEvent e) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(e);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        track(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(e.getX() - downX), dy = Math.abs(e.getY() - downY);
                if (!dragging && pages > 1 && dx > slop && dx > dy) dragging = true;
                return dragging;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                recycle();
                return false;
            default:
                return dragging;
        }
    }

    private void down(MotionEvent e) {
        downX = e.getX();
        downY = e.getY();
        dragging = false;
        strip.animate().cancel();
        startTx = strip.getTranslationX();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        track(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down(e);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = (e.getX() - downX) * dir;
                if (!dragging && pages > 1 && Math.abs(dx) > slop) dragging = true;
                if (dragging) {
                    float tx = startTx * dir + dx, min = -(pages - 1) * pageWidth();
                    // Hold at the ends: a swipe past the first/last page only moves a third of the way.
                    if (tx > 0) tx /= 3f;
                    else if (tx < min) tx = min + (tx - min) / 3f;
                    strip.setTranslationX(tx * dir);
                    // The one or two pages in view.
                    int first = (int) (-tx / pageWidth());
                    buildPage(first);
                    if (tx < -first * pageWidth()) buildPage(first + 1);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    float dx = (e.getX() - downX) * dir, vx = 0;
                    if (vt != null) {
                        vt.computeCurrentVelocity(1000);
                        vx = vt.getXVelocity() * dir;
                    }
                    int target = page;
                    if (dx < -pageWidth() / 4f || vx < -800) target++;
                    else if (dx > pageWidth() / 4f || vx > 800) target--;
                    snap(target);
                }
                dragging = false;
                recycle();
                return true;
            default:
                return true;
        }
    }

    private void recycle() {
        if (vt != null) {
            vt.recycle();
            vt = null;
        }
    }

    /** Page indicator dots below the grid. */
    public static final class Dots extends View {
        private final Paint on = new Paint(Paint.ANTI_ALIAS_FLAG), off = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int page, pages = 1;

        public Dots(Context c) {
            super(c);
            // A decorative page indicator.
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            on.setColor(Ui.ACCENT);
            off.setColor(Ui.OFF);
        }

        public void set(int p, int n) {
            page = p;
            pages = n;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            if (pages <= 1) return;
            float r = Ui.pxf(5), gap = Ui.pxf(12), w = pages * 2 * r + (pages - 1) * gap;
            float x = (getWidth() - w) / 2f + r, cy = getHeight() / 2f;
            int at = Ui.layoutRtl ? pages - 1 - page : page;
            for (int i = 0; i < pages; i++, x += 2 * r + gap) c.drawCircle(x, cy, r, i == at ? on : off);
        }
    }
}
