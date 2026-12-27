package io.github.eatheun.broady;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.eatheun.broady.cards.ClockCard;
import io.github.eatheun.broady.cards.DriveCard;
import io.github.eatheun.broady.cards.MapBackdrop;
import io.github.eatheun.broady.cards.MediaCard;
import io.github.eatheun.broady.cards.Shell;
import io.github.eatheun.broady.cards.ShortcutsCard;
import io.github.eatheun.broady.cards.SliderCard;
import io.github.eatheun.broady.cards.SpeedCard;
import io.github.eatheun.broady.cards.TurnCard;
import io.github.eatheun.broady.cards.custom.CardStore;
import io.github.eatheun.broady.cards.custom.CustomCard;
import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.HomeSizeCheck;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;

/**
 * The Home screen: the layout's shell, backdrop, panels and cards, where it puts them, in the order it lists them.
 *
 * <p>A format 2 layout fills the whole screen, laid out on the grid {@link LayoutFile} has already checked for this
 * size: the map or a plain backdrop, solid panels, the cards, and the shell on its edge. A card that fills its area
 * (turn, speed, drive, media, shortcuts, custom cards) is built at that size; every other card keeps the size it draws
 * at, centred in its area. When the shell is at the start edge and the menu position puts it on the other side, the
 * whole grid is mirrored so the shell stays next to the cards it was placed beside. A format 1 layout sits on the
 * 1280x720 stage at the positions it gives, under a shell across the top that holds design A's menu.
 *
 * <p>The layout is read once for the size of the screen ({@link Look#layout}), so nothing looks at a file while a
 * screen is drawn. A card that throws while it is built, attached to the screen or measured, or while Home draws it,
 * is left out and the rest are still placed, so one bad card cannot stop the screen from coming up. A card that throws
 * later, when it redraws itself alone, is not caught: that would mean drawing Home in software, which a weak unit
 * cannot afford.
 *
 * <p>While its layout names a custom card, Home watches the cards folder, so saving a file brings the card back even
 * when it is not on screen.
 */
final class HomeScreen extends FrameLayout {
    private static final String TAG = "Broady";
    /** The shell a format 1 layout gets across the top of the stage: design A's menu, every item but favourites and the
     *  volume's minus and plus. */
    static final List<String> MENU = Arrays.asList(LayoutFile.ITEMS).subList(0, 11);
    private final Activity a;
    private final LayoutFile layout;
    private final Shell.Nav nav;
    /** Mirror the grid: a start shell on the end side. Then x is measured from the other edge of a screen this wide. */
    private final boolean mirror;
    private final float width;
    /** The custom cards checked for this Home ({@link #check}), by card id; null when its layout names none. */
    private final Map<String, CardStore.Loaded> checked;
    private boolean watching;

    /**
     * Home for {@code layout}, on a screen {@code width} units wide; {@code menuAtEnd} says the menu position puts a
     * start shell at the end edge. A custom card is built as it was checked in {@code checked}, which may be null, and
     * left out when it is not there: building Home reads no card's files.
     */
    HomeScreen(Activity a, LayoutFile layout, Shell.Nav nav, boolean menuAtEnd, float width,
            Map<String, CardStore.Loaded> checked) {
        super(a);
        this.a = a;
        this.layout = layout;
        this.nav = nav;
        this.width = width;
        this.checked = checked;
        mirror = layout != null && layout.mirrored(menuAtEnd);
        // The cards have shadows, which reach past them.
        setClipChildren(false);
    }

    /** The shell that goes with this layout: its own, or design A's across the top of the stage. */
    static LayoutFile.Card shell(LayoutFile f) {
        return f != null && f.format == LayoutFile.GRID ? f.shell : LayoutFile.topShell(Stage.W);
    }

    /** The items of the shell that goes with this layout, on Home and on every other screen. */
    static List<String> shellItems(Context c, LayoutFile f) {
        boolean arcade = Choices.arcade(c);
        return f != null && f.format == LayoutFile.GRID ? f.shown(arcade) : LayoutFile.shown(MENU, arcade, true, shell(f).w);
    }

    /**
     * Check the custom cards {@code layout} names now, on the calling thread, off the main one, for the Home about to
     * be built from it. A card whose check throws is null in the result, as one that cannot be shown is, so Home leaves
     * it out. What Broady keeps of a card whose folder is gone is deleted first.
     */
    static Map<String, CardStore.Loaded> check(Context c, LayoutFile layout) {
        Map<String, CardStore.Loaded> cards = new HashMap<>();
        if (layout != null) CustomCards.dropRemoved(c);
        for (String id : HomeCards.named(layout)) {
            cards.put(id, null);
            try {
                cards.put(id, CustomCards.load(c, id));
            } catch (RuntimeException e) {
                Log.w(TAG, "custom card " + id + " could not be checked", e);
            }
        }
        return cards;
    }

    /**
     * Put up the backdrop, panels, cards and shell. Called once Home is attached to the window, so that each card is
     * attached as it is added, where a card that throws on attach can still be caught.
     */
    void fill() {
        LayoutFile f = layout;
        if (f == null) return;
        boolean grid = f.format == LayoutFile.GRID;
        if (grid && f.map) put("map", f.mapPlace());
        if (f.mapCard() == null) for (LayoutFile.Card panel : f.panels) put(panel.id, panel);
        for (LayoutFile.Card card : f.cards()) put(card.id, card);
        put("shell", shell(f));
        // In a debug build, the F13 lint judges the target and text sizes on Home from its next layout on.
        HomeSizeCheck.watch(this);
    }

    private void put(String id, LayoutFile.Card at) {
        put(id, at.x, at.y, at.w, at.h);
    }

    /** Build one part of Home and place it; one that throws is left out, and the rest still go up. */
    private void put(String id, float x, float y, float w, float h) {
        if (!watching && LayoutFile.isCustom(id) && Choices.advanced(a)) {
            watching = true;
            CustomCards.startWatching(a);
        }
        View view = null;
        try {
            view = build(id, w, h);
            if (view == null) return;
            float[] size = layout.format == LayoutFile.GRID && !LayoutFile.fills(id) ? LayoutFile.min(id) : null;
            if (size != null) {
                int px = Env.px((w - size[0]) / 2), py = Env.px((h - size[1]) / 2);
                view.setPadding(px, py, px, py);
            }
            Stage.add(this, view, mirror ? width - x - w : x, y, w, h);
        } catch (RuntimeException e) {
            Log.w(TAG, "the " + id + " card was left out", e);
            if (view != null) drop(view);
        }
    }

    /** One part of Home by the name the layout uses, at its size in units, or null when Home does not build it. */
    private View build(String id, float w, float h) {
        String custom = LayoutFile.customCardId(id);
        if (custom != null) {
            // A missing, broken or stopped custom card is left out here; CustomCard decides approval and loading.
            CardStore.Loaded loaded = checked == null ? null : checked.get(custom);
            return loaded == null ? null : new CustomCard(a, loaded, w, h);
        }
        boolean grid = layout.format == LayoutFile.GRID;
        if ("shell".equals(id)) {
            return new Shell(a, nav, shell(layout).id, shellItems(a, layout), w, h);
        }
        if ("panel".equals(id)) {
            View panel = new View(a);
            panel.setBackgroundColor(Theme.GROUND);
            return panel;
        }
        if (!grid) {
            float[] size = LayoutFile.drawn(id, w, h);
            w = size[0];
            h = size[1];
        }
        // In the order of LayoutFile.CARDS.
        switch (Arrays.asList(LayoutFile.CARDS).indexOf(id)) {
            case 0: return new MapBackdrop(a, grid ? layout.car(mirror) : null, grid && layout.mapCard() != null);
            case 1: return new ClockCard(a);
            case 2: return new DriveCard(a, w, h);
            case 3: return new TurnCard(a, w, h);
            case 4: return new SpeedCard(a, w, h);
            case 5: return new ShortcutsCard(a, w, h);
            case 6: return new MediaCard(a, w, h);
            case 7: return SliderCard.volume(a);
            case 8: return SliderCard.brightness(a);
            default: return null;
        }
    }

    @Override protected void onDetachedFromWindow() {
        if (watching) {
            watching = false;
            CustomCards.stopWatching();
        }
        super.onDetachedFromWindow();
    }

    @Override protected void measureChildWithMargins(View child, int wSpec, int wUsed, int hSpec, int hUsed) {
        try {
            super.measureChildWithMargins(child, wSpec, wUsed, hSpec, hUsed);
        } catch (RuntimeException e) {
            failed(child, e);
        }
    }

    @Override protected boolean drawChild(Canvas canvas, View child, long time) {
        int saved = canvas.getSaveCount();
        try {
            return super.drawChild(canvas, child, time);
        } catch (RuntimeException e) {
            canvas.restoreToCount(saved);
            failed(child, e);
            return false;
        }
    }

    /** A card failed while Home was measuring or drawing it; it is taken off once that pass is over. */
    private void failed(final View card, RuntimeException e) {
        Log.w(TAG, "a card was left out", e);
        post(() -> drop(card));
    }

    /**
     * Take a card off Home. It is told it is going, so it lets go of the listeners it registered; a card that failed
     * half-way may throw again while it does, and is off Home all the same.
     */
    private void drop(View card) {
        if (card.getParent() != this) return;
        detachViewFromParent(card);
        try {
            removeDetachedView(card, false);
        } catch (RuntimeException e) {
            Log.w(TAG, "a card that was left out did not let go cleanly", e);
        }
        requestLayout();
        invalidate();
    }
}
