package io.github.eatheun.broady;

import android.view.View;
import android.widget.LinearLayout;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Card;
import io.github.eatheun.kit.Choice;
import io.github.eatheun.kit.Row;
import io.github.eatheun.kit.Style;
import io.github.eatheun.kit.Switch;

/**
 * A page of {@link SettingsScreen}: what stands under its title row, as cards of rows one under the other. Every page
 * makes its cards, rows and controls here, so all of them look and work the same. What a tap changes shows at once in the
 * control itself; what can change elsewhere is in {@link #state}.
 */
abstract class SettingsPage extends LinearLayout {
    final HomeActivity act;
    final SettingsRoom room;
    final Style style = Theme.style;
    /** Its title, as a string resource. */
    final int title;
    private final int rowH;
    private Object shown;

    /** @param rowH the least height of its rows, in units */
    SettingsPage(HomeActivity act, SettingsRoom room, int title, int rowH) {
        super(act);
        this.act = act;
        this.room = room;
        this.title = title;
        this.rowH = rowH;
        setOrientation(VERTICAL);
        // The cards have shadows around them.
        setClipChildren(false);
        setClipToPadding(false);
    }

    /** Where its cards start, in units from the top of the screen. */
    int top() {
        return room.pageTop();
    }

    /** How much of it is in sight under the title row, in pixels. */
    final int seen() {
        return Env.px(room.h) - Env.px(top() - SettingsRoom.OVER);
    }

    /** The air under its cards comes on top of what they need. */
    @Override protected void onMeasure(int w, int h) {
        super.onMeasure(w, h);
        int high = getMeasuredHeight();
        setMeasuredDimension(getMeasuredWidth(), high + SettingsRoom.foot(high, seen(), Env.px(SettingsRoom.GAP)));
    }

    /** Add its cards, with everything as it is now. */
    abstract void build();

    /** What it shows that can change while it is up without a tap on it. When this is another one it is built again. */
    Object state() {
        return null;
    }

    /** One of the things it shows is another one now, such as the state of a language. */
    void changed(String what) { }

    /** What stands right after the title, or null. */
    View beside() {
        return null;
    }

    /** What stands at the end of the title row: the way back to the first page. */
    View end() {
        return button(Button.Kind.PLAIN, R.string.action_go_back, () -> act.showPage(SettingsScreen.ROWS)).drawn(Style.MID);
    }

    /** Show every choice and status as it is now. */
    final void refresh() {
        Object now = state();
        if (getChildCount() > 0 && Objects.equals(now, shown)) return;
        shown = now;
        removeAllViews();
        build();
    }

    // ---------- what the pages are made of ----------

    /** Add something under what is there, as wide as the page. */
    final <T extends View> T under(T v) {
        LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        if (getChildCount() > 0) p.topMargin = Env.px(SettingsRoom.GAP);
        addView(v, p);
        return v;
    }

    final Card card(Row... rows) {
        return under(new Card(act, style).with(rows));
    }

    /** Two lists of rows: a card each side by side, where each is at least so many units wide, else under each other. */
    final void cards(int wide, Row[] first, Row[] second) {
        if (!room.two(wide)) {
            card(first);
            card(second);
            return;
        }
        LinearLayout both = under(new LinearLayout(act));
        both.setClipChildren(false);
        both.addView(new Card(act, style).with(first), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        LayoutParams p = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        p.setMarginStart(Env.px(SettingsRoom.GAP));
        both.addView(new Card(act, style).with(second), p);
    }

    /** @param line what stands under the title of the row, or null */
    final Row row(CharSequence title, CharSequence line) {
        Row r = new Row(act, style, title, line);
        r.setMinimumHeight(Env.px(rowH));
        return r;
    }

    final Row row(int title) {
        return row(act.getString(title), null);
    }

    final Row row(int title, int line) {
        return row(act.getString(title), act.getString(line));
    }

    /** Make a row turn something on and off. */
    final Row turns(Row r, int title, boolean on, Consumer<Boolean> does) {
        return r.toggles(turns(title, on, does));
    }

    final Switch turns(int title, boolean on, Consumer<Boolean> does) {
        Switch s = new Switch(act, style, act.getString(title));
        s.setChecked(on);
        s.onChange(does);
        return s;
    }

    /** One of a few, all in sight. */
    final Choice choice(int chosen, IntConsumer pick, int... options) {
        String[] words = new String[options.length];
        for (int i = 0; i < words.length; i++) words[i] = act.getString(options[i]);
        return new Choice(act, style, Style.LOW, chosen, pick, words);
    }

    /** A button as low as it is at the end of a row. */
    final Button button(Button.Kind kind, int words, Runnable does) {
        Button b = Button.words(act, style, kind, act.getString(words)).drawn(Style.LOW);
        b.setOnClickListener(v -> does.run());
        return b;
    }
}
