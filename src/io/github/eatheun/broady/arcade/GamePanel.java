package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;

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
    private static final float BUTTON = 76, GAP = 12, TURN_H = 100;

    private final ArcadeRegistry.Entry entry;
    private final Session session;
    private final Scores scores;
    /** The margin inside, the room between the margins, and the top of the upper row of buttons. */
    private final float pad, room, buttons;
    private final TurnRow row;
    private final boolean thin, low;
    private final TextView name, how, value, best;
    /** The line and all numbers under it, which move down for the next turn. */
    private final FrameLayout numbers, turn;
    private final float numbersAt, turnAt;
    private final ImageView arrow;
    private final TextView far, road;
    private View[] balls;
    /** How many balls are shown as left. */
    private int standing = -1;
    private TextView act;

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
        row = new TurnRow(thin, room);
        buttons = h - pad - 2 * BUTTON - GAP;
        setBackground(Shapes.card());

        float size = thin ? 32 : 40, y = low ? 14 : 20;
        name = Stage.add(this, Words.text(c, size, Words.bold, Theme.INK), pad, y, room, size + 8);
        GameList.name(name, e, size, room);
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
        turn.setBackground(Shapes.quiet());
        arrow = Stage.add(turn, new ImageView(c), row.arrowX, (TURN_H - row.arrow) / 2, row.arrow, row.arrow);
        arrow.setScaleType(ImageView.ScaleType.FIT_CENTER);
        far = Stage.add(turn, Words.text(c, row.size, Words.bold, Theme.INK), row.wordsX, thin ? 28 : 8, row.words, 44);
        road = Stage.add(turn, Words.text(c, 32, Words.regular, Theme.INK_2), row.wordsX, 52, row.words, 40);
        road.setVisibility(thin ? GONE : VISIBLE);

        numbersAt = under + howH;
        numbers = Stage.add(this, new FrameLayout(c), pad, numbersAt, room, numbersH);
        numbers.setClipChildren(false);
        View line = Stage.add(numbers, new View(c), 0, low ? 8 : 14, room, 2);
        line.setBackgroundColor(Theme.EDGE);
        line.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        float at = low ? 14 : 32;
        Words.textIn(Stage.add(numbers, Words.text(c, 24, Words.regular, Theme.INK_2), 0, at, room, 32),
                c.getString(e.value), 24, room);
        value = Stage.add(numbers, Words.text(c, low ? 36 : 56, Words.bold, Theme.INK), 0, at + 32, room, low ? 44 : 68);
        best = Stage.add(numbers, Words.text(c, 24, Words.regular, Theme.INK_2), 0, at + (low ? 74 : 100), room, 32);

        button(R.string.arcade_all, 0, buttons + BUTTON + GAP, room).setOnClickListener(v -> list.run());
        ArcadeGame game = session.game();
        float own = game.action() == 0 ? 0 : thin ? (room - GAP) / 2 : 130;
        if (own > 0) {
            act = button(game.action(), 0, buttons, own);
            act.setOnClickListener(v -> game.onAction());
            own += GAP;
        }
        button(thin && own > 0 ? R.string.arcade_new_short : R.string.arcade_new, own, buttons, room - own)
                .setOnClickListener(v -> newGame());
        value(0);
        showRecord();
    }

    private TextView button(int label, float x, float y, float w) {
        TextView b = Stage.add(this, Words.text(getContext(), 24, Words.medium, Theme.INK), pad + x, y, w, BUTTON);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Shapes.quiet(26));
        Words.textIn(b, getContext().getString(label), 24, w - 16);
        Shapes.pressable(b, 26);
        return b;
    }

    @Override public void value(int n) {
        session.value(n);
        Words.textIn(value, scores.number(n), low ? 36 : 56, thin || balls == null ? room : room - 130);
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
        if (up) Words.textIn(best, getContext().getString(entry.record, scores.number(record())), 24, room);
    }

    /** The balls stand beside the score, or under it on a thin panel. */
    @Override public void left(int n, int all) {
        if (n == standing) return;
        standing = n;
        Context c = getContext();
        if (balls == null) {
            balls = new View[all];
            float x = thin ? 0 : room - 38 * all + 8, y = low ? 90 : thin ? 136 : 84;
            if (!thin) {
                Words.textIn(Stage.add(numbers, Words.text(c, 24, Words.regular, Theme.INK_2),
                        x, low ? 14 : 32, 38 * all, 32), c.getString(R.string.arcade_balls), 24, 38 * all - 8);
            }
            for (int i = 0; i < all; i++) balls[i] = Stage.add(numbers, new View(c), x + i * 38, y, 26, 26);
            showRecord();
        }
        for (int i = 0; i < all; i++) {
            GradientDrawable dot = Shapes.round(i < n ? Theme.INK : Theme.alpha(Theme.INK, 0), -1);
            dot.setStroke(Env.px(3), i < n ? Theme.INK : Theme.INK_2);
            balls[i].setBackground(dot);
        }
        balls[0].setContentDescription(Words.spoken(c.getString(R.string.arcade_balls), scores.number(n)));
    }

    @Override public void action(boolean on) {
        act.setEnabled(on);
        act.setTextColor(on ? Theme.INK : Theme.INK_2);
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
