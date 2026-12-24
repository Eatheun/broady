package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.MiniPlayer;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Ui;

/**
 * The games to pick from: a card for each, three across, over the mini player; more than three are reached by swiping
 * sideways. The whole card is the button.
 */
final class GameList extends FrameLayout {
    private static final float EDGE = 24, GAP = 16, TOP = 90, PLAYER_H = 90;

    GameList(Context c, float w, float h, Scores scores, Consumer<ArcadeRegistry.Entry> pick) {
        super(c);
        TextView title = Ui.add(this, Ui.text(c, 52, Ui.bold, Ui.TEXT), EDGE + 12, 14, w - 2 * EDGE - 24, 64);
        title.setText(c.getString(R.string.nav_arcade));

        float player = h - PLAYER_H - 8, cardW = (w - 2 * EDGE - 2 * GAP) / 3, cardH = player - 12 - TOP;
        HorizontalScrollView cards = Ui.add(this, new HorizontalScrollView(c), 0, TOP, w, cardH);
        cards.setHorizontalScrollBarEnabled(false);
        FrameLayout row = new FrameLayout(c);
        ArcadeRegistry.Entry[] games = ArcadeRegistry.GAMES;
        cards.addView(row, Env.px(2 * EDGE - GAP + games.length * (cardW + GAP)), Env.px(cardH));
        for (int i = 0; i < games.length; i++) {
            ArcadeRegistry.Entry e = games[i];
            FrameLayout card = Ui.add(row, card(e, scores, cardW, cardH), EDGE + i * (cardW + GAP), 0, cardW, cardH);
            card.setOnClickListener(v -> pick.accept(e));
        }
        Ui.add(this, new MiniPlayer(c), EDGE, player, w - 2 * EDGE, PLAYER_H);
    }

    /** One game: its picture, its name, a few words, and its record or that a game waits to be carried on. */
    private FrameLayout card(ArcadeRegistry.Entry e, Scores scores, float w, float h) {
        Context c = getContext();
        FrameLayout card = new FrameLayout(c);
        card.setBackground(Ui.card());
        float picH = h - 188, room = w - 48, y = picH + 34;
        View picture = Ui.add(card, new Picture(c, e.create(), w - 32, picH), 16, 16, w - 32, picH);
        picture.setBackground(Ui.inner());
        Ui.clip(picture, Ui.cornerInner);
        name(Ui.add(card, Ui.text(c, 34, Ui.bold, Ui.TEXT), 24, y, room, 42), e, 34, room);
        Ui.textIn(Ui.add(card, Ui.text(c, 24, Ui.regular, Ui.TEXT2), 24, y + 48, room, 32), c.getString(e.line), 24, room);
        int record = scores.record(e.id);
        boolean waits = scores.kept(e.id) != null;
        TextView last = Ui.add(card, Ui.text(c, 24, Ui.medium, waits ? Ui.SELECT_FG : Ui.TEXT), 24, y + 94, room, 32);
        String said = waits ? c.getString(e.carry, scores.number(scores.value(e.id)))
                : record > 0 ? c.getString(e.record, scores.number(record)) : "";
        if (waits && !Ui.fits(last, said, 24, room, 32)) said = c.getString(R.string.arcade_carry);
        Ui.textIn(last, said, 24, room);
        card.setContentDescription(Ui.spoken(c.getString(e.name), c.getString(e.line), said));
        Ui.pressable(card, Ui.cornerCard);
        return card;
    }

    /** Show the name of a game at {@code size}, or smaller where a long one has little room. */
    static void name(TextView t, ArcadeRegistry.Entry e, float size, float room) {
        String s = t.getContext().getString(e.name);
        Ui.textIn(t, s, Ui.fits(t, s, size, room, 1.5f * size) ? size : 26, room);
    }

    /** The still picture of a game. It is drawn once and then only shown. */
    private static final class Picture extends View {
        private final ArcadeGame game;
        private final float w, h;

        Picture(Context c, ArcadeGame game, float w, float h) {
            super(c);
            this.game = game;
            this.w = w;
            this.h = h;
        }

        @Override protected void onDraw(Canvas c) {
            c.scale(Env.s, Env.s);
            game.picture(c, w, h);
        }
    }
}
