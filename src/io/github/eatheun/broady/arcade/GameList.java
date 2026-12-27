package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.function.Consumer;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.MiniPlayer;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Style;

/**
 * The games to pick from: a card for each, three across, over the mini player. The whole card is the button.
 */
final class GameList extends FrameLayout {
    private static final float GAP = LayoutFile.GAP, TOP = 90, PLAYER_H = 90;

    /** The size of the field a game opens on. */
    private final float fieldW, fieldH;

    GameList(Context c, float w, float h, float fieldW, float fieldH, Scores scores,
            Consumer<ArcadeRegistry.Entry> pick) {
        super(c);
        this.fieldW = fieldW;
        this.fieldH = fieldH;
        TextView title = Stage.add(this, Words.text(c, 52, Words.bold, Theme.INK), GAP + 12, 14, w - 2 * GAP - 24, 64);
        title.setText(c.getString(R.string.nav_arcade));

        float player = h - PLAYER_H - 8, cardW = (w - 4 * GAP) / 3, cardH = player - 12 - TOP;
        ArcadeRegistry.Entry[] games = ArcadeRegistry.GAMES;
        for (int i = 0; i < games.length; i++) {
            ArcadeRegistry.Entry e = games[i];
            FrameLayout card = Stage.add(this, card(e, scores, cardW, cardH), GAP + i * (cardW + GAP), TOP, cardW, cardH);
            card.setOnClickListener(v -> pick.accept(e));
        }
        Stage.add(this, new MiniPlayer(c, w - 2 * GAP), GAP, player, w - 2 * GAP, PLAYER_H);
    }

    /** One game: its picture, its name, a few words, and its record or that a game waits to be carried on. */
    private FrameLayout card(ArcadeRegistry.Entry e, Scores scores, float w, float h) {
        Context c = getContext();
        ArcadeGame game = e.create();
        FrameLayout card = new FrameLayout(c);
        card.setBackground(Shapes.card());
        float picH = h - 188, room = w - 48, y = picH + 34;
        View picture = Stage.add(card, new Picture(c, game, w - 32, picH), 16, 16, w - 32, picH);
        picture.setBackground(Shapes.quiet());
        Shapes.clip(picture, Style.BUTTON_CORNER);
        name(Stage.add(card, Words.text(c, 34, Words.bold, Theme.INK), 24, y, room, 42), e, 34, room);
        Words.textIn(Stage.add(card, Words.text(c, 24, Words.regular, Theme.INK_2), 24, y + 48, room, 32),
                c.getString(e.line), 24, room);
        int record = scores.record(e.id);
        boolean waits = Session.waits(scores, e.id, game, fieldW, fieldH);
        TextView last = Stage.add(card, Words.text(c, 24, Words.medium, waits ? Theme.ACCENT : Theme.INK),
                24, y + 94, room, 32);
        String said = waits ? c.getString(e.carry, scores.number(scores.value(e.id)))
                : record > 0 ? c.getString(e.record, scores.number(record)) : "";
        if (waits && !Words.fits(last, said, 24, room, 32)) said = c.getString(R.string.arcade_carry);
        Words.textIn(last, said, 24, room);
        card.setContentDescription(Words.spoken(c.getString(e.name), c.getString(e.line), said));
        Shapes.pressable(card, Style.CARD_CORNER);
        return card;
    }

    /** Show the name of a game at {@code size}, or smaller where a long one has little room. */
    static void name(TextView t, ArcadeRegistry.Entry e, float size, float room) {
        String s = t.getContext().getString(e.name);
        Words.textIn(t, s, Words.fits(t, s, size, room, 1.5f * size) ? size : 26, room);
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
