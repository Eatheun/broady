package io.github.eatheun.broady;

import android.app.Activity;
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
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Ui;

/**
 * The Home screen: the cards layout.json names, where it puts them, and in the order it lists them.
 *
 * <p>The layout is read once for the size of the screen ({@link Look#layout}), so nothing looks at a file while a
 * screen is drawn. A card that cannot be built is left out and the rest are still placed, so one bad card cannot stop
 * the screen from coming up.
 */
final class HomeScreen extends FrameLayout {
    HomeScreen(Activity a, int width, int height) {
        super(a);
        LayoutFile layout = Look.layout(a, width, height);
        if (layout == null) return;
        for (LayoutFile.Card card : layout.cards()) {
            View view = build(a, card.id);
            if (view != null) Ui.add(this, view, card.x, card.y, card.w, card.h);
        }
    }

    /** One card by the name layout.json uses, or null when it cannot be built. */
    private static View build(Activity a, String id) {
        try {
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
        } catch (RuntimeException e) {
            // A card that throws on this unit is left out rather than taking the screen with it.
            android.util.Log.w("Broady", "the " + id + " card was not built");
            return null;
        }
    }
}