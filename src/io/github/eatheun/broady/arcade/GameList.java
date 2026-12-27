package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.function.Consumer;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.MiniPlayer;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.ScreenRoom;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Style;

/**
 * The games to pick from: a card for each, side by side, over the mini player. The whole card is the button.
 */
final class GameList extends FrameLayout {
    /** What is between two cards, what a card has around its picture, and its words beside that. */
    private static final float GAP = ScreenRoom.SIDE, INSIDE = 8, WORDS = 16;
    private static final float UNDER_NAME = 4;

    private final Scores scores;
    /** The size of the field a game opens on. */
    private final float fieldW, fieldH;
    /** The air around the picture of a game in its groove, over the words of a card, and under them. */
    private final float around, over, under;

    GameList(Context c, float w, float h, float fieldW, float fieldH, Scores scores,
            Consumer<ArcadeRegistry.Entry> pick) {
        super(c);
        this.scores = scores;
        this.fieldW = fieldW;
        this.fieldH = fieldH;
        setClipChildren(false);
        ScreenRoom screen = new ScreenRoom(w, h);
        around = screen.tight ? 8 : 16;
        over = screen.tight ? 12 : 16;
        under = screen.tight ? 8 : 20;
        Stage.add(this, new Label(c, Theme.style, Label.Kind.STRONG, Style.TITLE, c.getString(R.string.nav_arcade)),
                GAP + ScreenRoom.TITLE_IN, screen.title, screen.wide - ScreenRoom.TITLE_IN, ScreenRoom.TITLE_H);

        ArcadeRegistry.Entry[] games = ArcadeRegistry.GAMES;
        float cardW = (screen.wide + GAP) / games.length - GAP, cardH = screen.player - GAP - screen.content;
        for (int i = 0; i < games.length; i++) {
            ArcadeRegistry.Entry e = games[i];
            View card = Stage.add(this, card(e, cardW), GAP + i * (cardW + GAP), screen.content, cardW, cardH);
            card.setOnClickListener(v -> pick.accept(e));
        }
        Stage.add(this, new MiniPlayer(c), GAP, screen.player, screen.wide, ScreenRoom.PLAYER_H);
    }

    /** One game: its picture, its name, a few words, and its record or that a game waits to be carried on. */
    private View card(ArcadeRegistry.Entry e, float w) {
        Context c = getContext();
        ArcadeGame game = e.create();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Plate.card(Theme.style));
        int in = Env.px(INSIDE), side = Env.px(WORDS);
        card.setPadding(in, in, in, in);
        card.addView(new Picture(c, game), new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));

        float room = w - 2 * (INSIDE + WORDS);
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(side, Env.px(over), side, Env.px(under));
        Label name = name(c, e, Style.LARGE, room), line = quiet(c.getString(e.line)), last = quiet("");
        int record = scores.record(e.id);
        if (Session.waits(scores, e.id, game, fieldW, fieldH)) {
            last.setText(c.getString(e.carry, scores.number(scores.value(e.id))));
            if (!last.fits(room)) last.setText(c.getString(R.string.arcade_carry));
        } else if (record > 0) {
            last.setText(c.getString(e.record, scores.number(record)));
        }
        words.addView(name);
        words.addView(line);
        words.addView(last);
        ((LinearLayout.LayoutParams) line.getLayoutParams()).topMargin = Env.px(UNDER_NAME);
        card.addView(words);
        card.setContentDescription(Words.spoken(name.getText(), line.getText(), last.getText()));
        return card;
    }

    private Label quiet(String text) {
        return new Label(getContext(), Theme.style, Label.Kind.QUIET, Style.TEXT, text);
    }

    /** The name of a game at {@code size}, or as large as other text where a long one has little room. */
    static Label name(Context c, ArcadeRegistry.Entry e, float size, float room) {
        String name = c.getString(e.name);
        Label l = new Label(c, Theme.style, Label.Kind.STRONG, size, name);
        return l.fits(room) ? l : new Label(c, Theme.style, Label.Kind.STRONG, Style.TEXT, name);
    }

    /** The still picture of a game, in a groove. It is drawn once and then only shown. */
    private final class Picture extends View {
        private final ArcadeGame game;

        Picture(Context c, ArcadeGame game) {
            super(c);
            this.game = game;
            setBackground(Plate.well(Theme.style));
        }

        @Override protected void onDraw(Canvas c) {
            c.scale(Env.s, Env.s);
            c.translate(around, around);
            game.picture(c, getWidth() / Env.s - 2 * around, getHeight() / Env.s - 2 * around);
        }
    }
}
