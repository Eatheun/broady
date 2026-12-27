package io.github.eatheun.sample;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Card;
import io.github.eatheun.kit.Cell;
import io.github.eatheun.kit.Choice;
import io.github.eatheun.kit.Field;
import io.github.eatheun.kit.Fold;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Level;
import io.github.eatheun.kit.Message;
import io.github.eatheun.kit.NameTile;
import io.github.eatheun.kit.Pages;
import io.github.eatheun.kit.Picture;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Question;
import io.github.eatheun.kit.Reading;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Scroll;
import io.github.eatheun.kit.Slider;
import io.github.eatheun.kit.Style;
import io.github.eatheun.kit.Swatch;
import io.github.eatheun.kit.Switch;
import io.github.eatheun.kit.TickBox;
import io.github.eatheun.kit.Tile;

/**
 * A screen of another app, made of the kit alone: a control panel for a greenhouse, with colours, icons and words of its
 * own. {@code build.sh} compiles it with only Android and the kit beside it, so it shows that the kit works without
 * Broady, and how a screen is made of it. It is not in the APK.
 */
public final class GreenhouseActivity extends Activity {
    private Style style;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Configuration now = getResources().getConfiguration();
        boolean night = (now.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        style = new Style.Builder(Fern.colours(night)).night(night).unit(getResources().getDisplayMetrics().widthPixels / 1280f)
                .textScale(now.fontScale).build();
        LinearLayout both = across(16);
        both.addView(controls(), share(1));
        both.addView(beds(), share(1));
        LinearLayout page = down(12);
        page.setBackgroundColor(style.ground);
        int side = style.px(24);
        page.setPadding(side, side, side, side);
        // The field does not take the keys before it is tapped.
        page.setFocusableInTouchMode(true);
        page.addView(header());
        // All of it is more than a small screen holds.
        ScrollView more = new ScrollView(this);
        more.setClipChildren(false);
        more.setClipToPadding(false);
        more.addView(both);
        page.addView(more);
        setContentView(page);
    }

    private View header() {
        LinearLayout l = across(16);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.addView(new Label(this, style, Label.Kind.STRONG, Style.TITLE, "Greenhouse"), share(1));
        l.addView(new Field(this, style, new Icon(Icon.SEARCH), "Find a plant").roomFor("Find a plant", "Nothing planted"), share(1));
        Button alerts = Button.icon(this, style, Button.Kind.BARE, new Icon(Icon.BELL), "Alerts");
        alerts.setSelected(true);
        l.addView(alerts);
        l.addView(fan());
        Button water = Button.words(this, style, Button.Kind.MAIN, "Water now").icon(new Icon(Icon.DROP)).drawn(Style.MID);
        water.setOnClickListener(v -> askToWater());
        l.addView(water);
        return l;
    }

    /** The fan's speed between a minus and a plus, joined by a groove. */
    private View fan() {
        LinearLayout l = across(0);
        l.setBackground(Plate.groove(style, false));
        Reading speed = new Reading(this, style, new Icon(Icon.LEAF), "Fan", true);
        speed.show(.4f);
        l.addView(Button.icon(this, style, Button.Kind.BARE, new Icon(Icon.LESS), "Slower").drawn(Style.MID));
        l.addView(speed);
        l.addView(Button.icon(this, style, Button.Kind.BARE, new Icon(Icon.MORE), "Faster").drawn(Style.MID));
        return l;
    }

    /** What the sun does now, on a disc, a small card and a strong plate: the surfaces for views an app makes itself. */
    private View weather() {
        LinearLayout l = across(12);
        Drawable[] plates = {Plate.disc(style, 0), Plate.small(style), Plate.main(style), Plate.raised(style, Style.BUTTON_CORNER)};
        for (Drawable plate : plates) {
            View v = new View(this);
            v.setBackground(plate);
            l.addView(v, new LinearLayout.LayoutParams(style.px(Style.LOW), style.px(Style.LOW)));
        }
        Button more = Button.icon(this, style, Button.Kind.BARE, new Icon(Icon.SUN), "The next days").quiet();
        l.addView(more);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** A question, and a short message as the answer to it. */
    void askToWater() {
        new Question(this, style, null, "Water every bed for five minutes? The pump is loud, and the beds were watered this morning.")
                .answers("Cancel", "Water now", () -> new Message(this, style, "Watering for five minutes").show()).show();
    }

    private View controls() {
        Switch morning = new Switch(this, style, "Water by itself");
        morning.setChecked(true);
        TickBox frost = new TickBox(this, style, "Warn me of frost");
        frost.setChecked(true);
        Card settings = new Card(this, style).with(
                new Row(this, style, "Water by itself", "Every morning at 6").toggles(morning),
                new Row(this, style, "Warn me of frost", null).toggles(frost),
                new Row(this, style, "Lamps", null).end(Slider.toTheSide(this, style, "Lamps", new Lamps())),
                new Row(this, style, "Season", null).end(new Choice(this, style, Style.LOW, 1, i -> { }, "Spring", "Summer", "Autumn")),
                new Row(this, style, "Door", null).opens("Closed", () -> new Message(this, style, "The door is closed").show()),
                new Row(this, style, "Colours", null).opens(new Swatch(style), "Fern",
                        () -> new Message(this, style, "There is only one").show()));
        Row heater = new Row(this, style, "Heater", "Not connected").toggles(new Switch(this, style, "Heater"));
        heater.setEnabled(false);
        Card access = new Card(this, style).with(
                new Row(this, style, "Camera", "It looks at the leaves, and it is on for as long as the door is open. Nobody else "
                        + "sees its pictures.").end(Button.words(this, style, Button.Kind.FAINT, "Allowed").drawn(Style.LOW)),
                new Row(this, style, "Microphone", "It hears the pump. The pump is loud.").warns().end(
                        Button.words(this, style, Button.Kind.FAINT, "Allowed").tight().drawn(Style.LOW)),
                new Row(this, style, "Names of plants", "Latin").end(
                        new Label(this, style, Label.Kind.QUIET, Style.TEXT, "In use").ticked()),
                heater);
        // The lists go on under the edge of the screen.
        return new Scroll(this, style, down(16, settings, plants(), access), () -> 0);
    }

    /**
     * A look at the plants, and then each as a picture with its name, one empty, a sign to add one, and the first of three
     * pages of them.
     */
    private View plants() {
        View camera = new View(this);
        camera.setBackground(new ColorDrawable(0xFF4F8F5B));
        camera.setContentDescription("Camera");
        camera.setOnClickListener(v -> new Message(this, style, "Nothing moves").show());
        camera.setMinimumHeight(style.px(Style.TOUCH));
        Plate.pane(camera, style, Style.BUTTON_CORNER);
        LinearLayout cells = across(0);
        String[] names = {"Fern", "Moss", "Basil"};
        for (int i = 0; i < names.length; i++) {
            Drawable leaf = i == 2 ? null : picture(0xFF7FA650 - i * 0x201810);
            cells.addView(new Cell(this, style, 60, 8).show(names[i], leaf), share(1));
        }
        cells.addView(new Cell(this, style, 60, 8).sign("Add", new Icon(Icon.LEAF)), share(1));
        Pages pages = new Pages(this, style);
        pages.show(0, 3);
        LinearLayout l = down(8, camera, cells, pages);
        l.setBackground(Plate.card(style));
        int side = style.px(12);
        l.setPadding(side, side, side, side);
        return l;
    }

    private View beds() {
        LinearLayout tiles = across(16);
        String[] names = {"Herbs", "Ferns", "Seeds"};
        for (int i = 0; i < names.length; i++) {
            Tile t = new Tile(this, style, new ColorDrawable(0xFF4F8F5B + i * 0x181000), names[i]);
            t.setSelected(i == 0);
            tiles.addView(t, share(1));
        }

        LinearLayout soil = across(24);
        soil.setGravity(Gravity.CENTER_VERTICAL);
        int side = style.px(24);
        soil.setPadding(side, side / 2, side, side / 2);
        Level ring = Level.ring(this, style, 8);
        ring.show(.62f);
        ring.setBackground(Plate.well(style));
        Picture leaf = new Picture(this, style, new Icon(Icon.LEAF));
        soil.addView(leaf, new LinearLayout.LayoutParams(style.px(Style.TOUCH), style.px(Style.TOUCH)));
        soil.addView(ring, new LinearLayout.LayoutParams(style.px(108), style.px(108)));
        LinearLayout words = down(10);
        words.addView(new Label(this, style, Label.Kind.STRONG, Style.LARGE, "Soil 62% wet"));
        words.addView(new Label(this, style, Label.Kind.QUIET, Style.TEXT, "Next water at 6:00"));
        Level tank = Level.line(this, style);
        tank.show(.8f);
        words.addView(tank, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.px(8)));
        soil.addView(words, share(1));
        soil.addView(Button.icon(this, style, Button.Kind.ROUND, new Icon(Icon.DROP), "Water this bed"));

        Row sun = new Row(this, style, "Sun until 17:40", null).picture(tinted(Icon.SUN), 32).end(weather());
        LinearLayout keys = across(16);
        keys.setPadding(side, 0, side, side / 2);
        keys.addView(Button.words(this, style, Button.Kind.PLAIN, "Open roof"));
        Button closed = Button.words(this, style, Button.Kind.PLAIN, "Close roof");
        closed.setEnabled(false);
        keys.addView(closed);
        Fold roof = new Fold(this, style, "Roof", down(0, sun, keys));
        roof.open(true);

        return down(16, tiles, new Card(this, style).with(soil), roof, seeds());
    }

    /** What to sow next, one of several names: the chosen one, one that has to be ordered first, and the way on. */
    private View seeds() {
        LinearLayout l = across(12);
        String[] names = {"Tomato", "Pepper"};
        for (int i = 0; i < names.length; i++) {
            NameTile t = new NameTile(this, style, names[i]).sign(new Icon(Icon.DROP));
            t.setSelected(i == 0);
            l.addView(t, share(1));
        }
        l.addView(Button.next(this, style, "Next"), new LinearLayout.LayoutParams(style.px(120), style.px(Style.TOUCH)));
        return l;
    }

    /** A picture for a {@link Cell}, cut to its shape. */
    private Drawable picture(int colour) {
        int size = style.px(60);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Cell.cut(c, size);
        c.drawColor(colour);
        return new BitmapDrawable(getResources(), b);
    }

    private Drawable tinted(float[][] icon) {
        Drawable d = new Icon(icon);
        d.setTint(style.accent);
        return d;
    }

    // ---------- plain Android layouts ----------

    private LinearLayout across(int gap) {
        return line(this, LinearLayout.HORIZONTAL, style.px(gap));
    }

    private LinearLayout down(int gap, View... views) {
        LinearLayout l = line(this, LinearLayout.VERTICAL, style.px(gap));
        for (View v : views) {
            l.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return l;
    }

    /** A line of views with a gap between them. A shadow falls outside its part, so nothing here clips its children. */
    private static LinearLayout line(Context c, int orientation, int gap) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(orientation);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        GradientDrawable space = new GradientDrawable();
        space.setSize(gap, gap);
        l.setDividerDrawable(space);
        l.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        return l;
    }

    private static LinearLayout.LayoutParams share(float of) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, of);
    }

    /** The lamps, which in a real app would be a device. */
    private static final class Lamps implements Slider.Source {
        private float level = .7f;

        @Override public float get() {
            return level;
        }

        @Override public void set(float v) {
            level = v;
        }

        @Override public float stepSize() {
            return .05f;
        }

        @Override public void release() { }
    }
}
