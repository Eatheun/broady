package io.github.eatheun.broady;

import android.app.Activity;
import android.widget.FrameLayout;

import io.github.eatheun.broady.cards.ClockCard;
import io.github.eatheun.broady.cards.DriveCard;
import io.github.eatheun.broady.cards.MediaCard;
import io.github.eatheun.broady.cards.ShortcutsCard;
import io.github.eatheun.broady.cards.SliderCard;
import io.github.eatheun.broady.ui.Ui;

/** The Home screen: card layout following the mockup (left column 410, right column 704, in design units). */
final class HomeScreen extends FrameLayout {
    HomeScreen(Activity a) {
        super(a);
        Ui.add(this, new ClockCard(a), 128, 36, 410, 270);
        Ui.add(this, new DriveCard(a), 552, 36, 704, 270);
        Ui.add(this, new ShortcutsCard(a), 128, 320, 410, 372);
        Ui.add(this, new MediaCard(a), 552, 320, 704, 272);
        Ui.add(this, SliderCard.volume(a), 552, 606, 345, 86);
        Ui.add(this, SliderCard.brightness(a), 911, 606, 345, 86);
    }
}
