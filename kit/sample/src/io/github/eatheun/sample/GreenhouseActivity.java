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
import io.github.eatheun.kit.Pages;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Question;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Slider;
import io.github.eatheun.kit.Style;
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
        Button water = Button.words(this, style, Button.Kind.MAIN, "Water now").icon(new Icon(Icon.DROP)).drawn(Style.MID);
        water.setOnClickListener(v -> askToWater());
        l.addView(water);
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
                new Row(this, style, "Camera", null).end(
                        Button.words(this, style, Button.Kind.FAINT, "Allowed").icon(new Icon(Icon.LEAF)).drawn(Style.LOW)));
        return down(16, settings, plants());
    }

    /** The plants there are, as pictures with names, one empty, a sign to add one, and the first of three pages of them. */
    private View plants() {
        LinearLayout cells = across(0);
        String[] names = {"Fern", "Moss", "Basil"};
        for (int i = 0; i < names.length; i++) {
            Drawable leaf = i == 2 ? null : picture(0xFF7FA650 - i * 0x201810);
            cells.addView(new Cell(this, style, 60, 8).show(names[i], leaf), share(1));
        }
        cells.addView(new Cell(this, style, 60, 8).sign("Add", new Icon(Icon.LEAF)), share(1));
        Pages pages = new Pages(this, style);
        pages.show(0, 3);
        LinearLayout l = down(8, cells, pages);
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
        Level ring = Level.ring(this, style);
        ring.show(.62f);
        ring.setBackground(Plate.well(style));
        soil.addView(ring, new LinearLayout.LayoutParams(style.px(108), style.px(108)));
        LinearLayout words = down(10);
        words.addView(new Label(this, style, Label.Kind.STRONG, Style.LARGE, "Soil 62% wet"));
        words.addView(new Label(this, style, Label.Kind.QUIET, Style.TEXT, "Next water at 6:00"));
        Level tank = Level.line(this, style);
        tank.show(.8f);
        words.addView(tank, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.px(8)));
        soil.addView(words, share(1));
        soil.addView(Button.icon(this, style, Button.Kind.ROUND, new Icon(Icon.DROP), "Water this bed"));

        Row sun = new Row(this, style, "Sun until 17:40", null).picture(tinted(Icon.SUN), 32);
        LinearLayout keys = across(16);
        keys.setPadding(side, 0, side, side / 2);
        keys.addView(Button.words(this, style, Button.Kind.PLAIN, "Open roof"));
        Button closed = Button.words(this, style, Button.Kind.PLAIN, "Close roof");
        closed.setEnabled(false);
        keys.addView(closed);
        Fold roof = new Fold(this, style, "Roof", down(0, sun, keys));
        roof.open(true);

        return down(16, tiles, new Card(this, style).with(soil), roof);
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
