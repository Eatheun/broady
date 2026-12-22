package io.github.eatheun.broady;

import android.app.Activity;
import android.graphics.Canvas;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;

import io.github.eatheun.broady.cards.ClockCard;
import io.github.eatheun.broady.cards.DriveCard;
import io.github.eatheun.broady.cards.MapBackdrop;
import io.github.eatheun.broady.cards.MediaCard;
import io.github.eatheun.broady.cards.ShortcutsCard;
import io.github.eatheun.broady.cards.SpeedCard;
import io.github.eatheun.broady.cards.TurnCard;
import io.github.eatheun.broady.cards.SliderCard;
import io.github.eatheun.broady.cards.custom.CardStore;
import io.github.eatheun.broady.cards.custom.CustomCard;
import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Ui;

/**
 * The Home screen: the cards layout.json names, where it puts them, and in the order it lists them.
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
    private final Activity a;
    private boolean watching;

    HomeScreen(Activity a) {
        super(a);
        this.a = a;
    }

    /**
     * Put up the cards for a screen of this size. Called once Home is attached to the window, so that each card is
     * attached as it is added, where a card that throws on attach can still be caught.
     */
    void fill(int width, int height) {
        LayoutFile layout = Look.layout(a, width, height);
        if (layout == null) return;
        for (LayoutFile.Card card : layout.cards()) {
            if (!watching && LayoutFile.isCustom(card.id)) {
                watching = true;
                CustomCards.startWatching(a);
            }
            View view = null;
            try {
                view = build(a, card.id);
                if (view != null) Ui.add(this, view, card.x, card.y, card.w, card.h);
            } catch (RuntimeException e) {
                Log.w(TAG, "the " + card.id + " card was left out", e);
                if (view != null) drop(view);
            }
        }
    }

    /** One card by the name layout.json uses, or null when the name is not one Home builds. */
    private static View build(Activity a, String id) {
        String custom = LayoutFile.customCardId(id);
        if (custom != null) {
            // A missing, broken or stopped custom card is left out here; CustomCard decides approval and loading.
            CardStore.Loaded loaded = CustomCards.load(a, custom);
            return loaded == null ? null : new CustomCard(a, loaded);
        }
        switch (id) {
            case "map": return new MapBackdrop(a);
            case "clock": return new ClockCard(a);
            case "drive": return new DriveCard(a);
            case "turn": return new TurnCard(a);
            case "speed": return new SpeedCard(a);
            case "shortcuts": return new ShortcutsCard(a);
            case "media": return new MediaCard(a);
            case "volume": return SliderCard.volume(a);
            case "brightness": return SliderCard.brightness(a);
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
