package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Style;

/**
 * What stands beside every field: the name of the game, how to play it, its numbers and its buttons. While a route is
 * on, the next turn takes the place of how to play, because the arcade covers the turn card on Home; the buttons stay
 * where they are.
 */
final class GamePanel extends FrameLayout implements Table, Nav.Listener {
    /** The panel's width, and its width on a screen narrower than {@link #WIDE}. */
    private static final float SIDE = 360, THIN = 232, WIDE = 1200;
    /** A panel lower than this has smaller numbers and, with a route on, no name. */
    private static final float LOW = 520;
    private static final float BUTTON = Style.TOUCH, TURN_H = 100;

    private final ArcadeRegistry.Entry entry;
    private final Session session;
    private final Scores scores;
    /** The margin inside, the room between the margins, what is between two buttons, and the top of the upper row of them. */
    private final float pad, room, gap, buttons;
    private final TurnRow row;
    private final boolean thin, low;
    private final Label name, value, best;
    private final TextView how;
    /** The line and all numbers under it, which move down for the next turn. */
    private final FrameLayout numbers, turn;
    private final float numbersAt, turnAt;
    private final ImageView arrow;
    private final TextView far, road;
    private Balls balls;
    /** How many balls are shown as left. */
    private int standing = -1;
    private Button act;

    static float width() {
        return Stage.screenW < WIDE ? THIN : SIDE;
    }

    GamePanel(Context c, ArcadeRegistry.Entry e, Session session, Scores scores, float w, float h, Runnable list) {
        super(c);
        entry = e;
        this.session = session;
        this.scores = scores;
        thin = w < SIDE;
        low = h < LOW;
        pad = thin ? 16 : 24;
        room = w - 2 * pad;
        gap = thin ? 8 : 12;
        row = new TurnRow(thin, room);
        buttons = h - pad - 2 * BUTTON - gap;
        setBackground(Plate.card(Theme.style));
        setClipChildren(false);

        float size = thin ? Style.LARGE : Style.TITLE, y = low ? 14 : 20;
        name = Stage.add(this, GameList.name(c, e, size, room), pad, y, room, size + 8);
        float under = y + size + 14, numbersH = low ? 120 : 164;
        how = Words.text(c, 24, Words.regular, Theme.INK_2);
        how.setSingleLine(false);
        float space = Math.max(0, buttons - under - numbersH);
        boolean fits = Words.fits(how, c.getString(e.how), 24, room, space);
        if (fits) Words.textIn(how, c.getString(e.how), 24, room, space);
        how.measure(MeasureSpec.makeMeasureSpec(Env.px(room), MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
        float howH = fits ? how.getMeasuredHeight() / Env.s : 0;
        addView(how, Stage.at(pad, under, room, howH));
        how.setVisibility(fits ? VISIBLE : GONE);

        turnAt = low ? y : under + 8;
        turn = Stage.add(this, new FrameLayout(c), pad, turnAt, room, TURN_H);
        turn.setBackground(Plate.well(Theme.style));
        arrow = Stage.add(turn, new ImageView(c), row.arrowX, (TURN_H - row.arrow) / 2, row.arrow, row.arrow);
        arrow.setScaleType(ImageView.ScaleType.FIT_CENTER);
        far = Stage.add(turn, Words.text(c, row.size, Words.medium, Theme.INK), row.wordsX, thin ? 28 : 8, row.words, 44);
        road = Stage.add(turn, Words.text(c, 32, Words.regular, Theme.INK_2), row.wordsX, 52, row.words, 40);
        road.setVisibility(thin ? GONE : VISIBLE);

        numbersAt = under + howH;
        // It clips what is in it, so that a new score draws only itself again and not all of the screen.
        numbers = Stage.add(this, new FrameLayout(c), pad, numbersAt, room, numbersH);
        View line = Stage.add(numbers, new View(c), 0, low ? 8 : 14, room, 2);
        line.setBackgroundColor(Theme.WELL);
        line.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        float at = low ? 14 : 32;
        Stage.add(numbers, quiet(c.getString(e.value)), 0, at, room, 32);
        value = Stage.add(numbers, new Label(c, Theme.style, Label.Kind.STRONG, low ? 36 : 56, ""), 0, at + 32, room,
                low ? 44 : 68);
        best = Stage.add(numbers, quiet(""), 0, at + (low ? 74 : 100), room, 32);

        // The two in the upper row share it by their words.
        LinearLayout upper = Stage.add(this, new LinearLayout(c), pad, buttons, room, BUTTON);
        upper.setClipChildren(false);
        ArcadeGame game = session.game();
        boolean acts = game.action() != 0;
        if (acts) {
            act = button(game.action(), game::onAction);
            upper.addView(act, share(0));
        }
        upper.addView(button(thin && acts ? R.string.arcade_new_short : R.string.arcade_new, this::newGame), share(acts ? gap : 0));
        Stage.add(this, button(R.string.arcade_all, list), pad, buttons + BUTTON + gap, room, BUTTON);
        value(0);
        showRecord();
    }

    private Label quiet(String text) {
        return new Label(getContext(), Theme.style, Label.Kind.QUIET, Style.TEXT, text);
    }

    private Button button(int label, Runnable does) {
        Button b = Button.words(getContext(), Theme.style, Button.Kind.PLAIN, getContext().getString(label));
        b.setOnClickListener(v -> does.run());
        return b;
    }

    /** As wide as its words ask for, and an even part of what is left or lacking then. */
    private static LinearLayout.LayoutParams share(float before) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, 1);
        p.setMarginStart(Env.px(before));
        return p;
    }

    @Override public void value(int n) {
        session.value(n);
        value.setText(scores.number(n));
    }

    @Override public int record() {
        return session.record();
    }

    @Override public void record(int n) {
        if (session.record(n)) showRecord();
    }

    @Override public void keep() {
        session.keep();
    }

    private void showRecord() {
        // The balls stand there on a thin panel.
        boolean up = record() > 0 && !(thin && balls != null);
        best.setVisibility(up ? VISIBLE : GONE);
        if (up) best.setText(getContext().getString(entry.record, scores.number(record())));
    }

    /** The balls stand beside the score, or under it on a thin panel. */
    @Override public void left(int n, int all) {
        if (n == standing) return;
        standing = n;
        Context c = getContext();
        if (balls == null) {
            float wide = Balls.width(all), x = thin ? 0 : room - wide, y = low ? 90 : thin ? 136 : 84;
            if (!thin) {
                value.getLayoutParams().width = Env.px(x - gap);
                Stage.add(numbers, quiet(c.getString(R.string.arcade_balls)), x, low ? 14 : 32, wide, 32);
            }
            balls = Stage.add(numbers, new Balls(c, all), x, y, wide, Balls.SIZE);
            showRecord();
        }
        balls.show(n);
        balls.setContentDescription(Words.spoken(c.getString(R.string.arcade_balls), scores.number(n)));
    }

    @Override public void action(boolean on) {
        act.setEnabled(on);
    }

    @Override public void newGame() {
        session.newGame();
    }

    @Override public void onNavChanged() {
        boolean on = Nav.active;
        turn.setVisibility(on ? VISIBLE : GONE);
        how.setVisibility(on || how.length() == 0 ? GONE : VISIBLE);
        name.setVisibility(on && low ? GONE : VISIBLE);
        numbers.setTranslationY(on ? Env.pxf(turnAt + TURN_H - numbersAt) : 0);
        if (!on) return;
        if (Nav.icon != null) arrow.setImageBitmap(Nav.icon);
        else arrow.setImageResource(R.drawable.ic_turn);
        arrow.setImageTintList(Nav.picture ? null : ColorStateList.valueOf(Theme.ACCENT));
        Words.textIn(far, Nav.primary, row.size, row.words);
        Words.textIn(road, Nav.secondary == null ? "" : Nav.secondary, 32, row.words);
        turn.setContentDescription(Words.spoken(Nav.primary, Nav.secondary, Nav.footer));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Nav.add(this);
        onNavChanged();
    }

    @Override protected void onDetachedFromWindow() {
        Nav.remove(this);
        super.onDetachedFromWindow();
    }
}
