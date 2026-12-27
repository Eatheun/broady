package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Plate;

/** The next turn, as the turn card and the drive card show it: the arrow on a plate, the distance and the instruction. */
class TurnPanel extends FrameLayout {
    /** How large the arrow is on its plate. */
    private static final float ARROW = .62f;
    private final TurnBox[] ways;
    /** Whether it is only as large as what it shows. */
    private final boolean snug;
    private final ImageView arrow;
    private final TextView big, small;
    private final Drawable plate = Plate.main(Theme.style);
    /** The instruction shown last, and how wide the box was for it. */
    private String street;
    private float wide;

    /** @param ways to fill it, the best one first; {@code snug} for a box only as large as what is in it */
    TurnPanel(Context c, TurnBox[] ways, boolean snug) {
        super(c);
        this.ways = ways;
        this.snug = snug;
        setBackground(snug ? Plate.small(Theme.style) : Plate.card(Theme.style));
        TurnBox at = ways[0];
        arrow = Stage.add(Stage.raised(this), new ImageView(c), at.side, 0, at.plate, at.plate);
        arrow.setScaleType(ImageView.ScaleType.FIT_CENTER);
        big = text();
        small = text();
    }

    private TextView text() {
        TextView t = Words.text(getContext(), TurnBox.DRIVING, Words.medium, Theme.INK);
        t.setSingleLine(false);
        t.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);
        addView(t, Stage.at(0, 0, 1, 1));
        return t;
    }

    /** Show the instruction held in {@link Nav}. */
    final void showTurn() {
        if (Nav.icon != null) arrow.setImageBitmap(Nav.icon);
        else arrow.setImageResource(R.drawable.ic_turn);
        // An app's arrow gets the colour of what is on a plate; a full picture keeps its own colours and has no plate.
        arrow.setImageTintList(Nav.picture ? null : ColorStateList.valueOf(Theme.ON_ACCENT));
        arrow.setBackground(Nav.picture ? null : plate);

        String top = Nav.primary, below = Nav.secondary;
        // What is one line beside the arrow, the distance as a rule, goes there, and the other text gets the lines under it.
        if (below != null && !beside(top, ways[0])) {
            boolean turned = beside(below, ways[0]);
            top = turned ? Nav.secondary : top + "\n" + Nav.secondary;
            below = turned ? Nav.primary : null;
        }
        if (below == null) alone(top);
        else both(top, below);
    }

    /** Whether a text is one line of driving text beside the arrow. */
    private boolean beside(String s, TurnBox at) {
        return Words.lineH(big, s, TurnBox.DRIVING, at.bigW) > 0;
    }

    /** The distance over the instruction, in the first way that shows all of it in driving text, or else in the last one. */
    private void both(String far, String text) {
        TurnBox at = ways[ways.length - 1];
        for (int i = ways.length - 1; i >= 0; i--) if (fits(far, text, ways[i])) at = ways[i];
        float size = farSize(far, text, at), line = Words.lineH(big, far, size, at.bigW);
        Words.textIn(big, far, size, at.bigW, Math.max(line * Words.scale, at.under(0) - TurnBox.TWO));
        line = Words.box(big, far, at.bigW)[1];
        float room = at.under(line);
        Words.textIn(small, text, room >= TurnBox.TWO || fits(far, text, at) ? TurnBox.DRIVING : TurnBox.OTHER, at.textW, room,
                true);
        float[] box = Words.box(small, text, at.textW);
        float words = Math.min(room, box[1]), farW = Words.box(big, far, at.bigW)[0];
        // While the instruction stays the same the box only grows, so that a new distance moves nothing.
        float w = Math.max(at.bigX + farW, at.textX + box[0]) + at.side + 2;
        wide = text.equals(street) ? Math.max(wide, w) : w;
        street = text;
        float h = snug ? at.tops(at.h, line, words)[3] : at.h;
        float over = snug ? Math.max(0, at.w - wide) : 0;
        size(at.w - over, h);
        float[] y = at.tops(h, line, words);
        plate(at, y[0]);
        place(big, at.bigX, y[1], at.bigW - over, line);
        place(small, at.textX, y[2], at.textW - over, words);
        small.setVisibility(VISIBLE);
    }

    private boolean fits(String far, String text, TurnBox at) {
        float line = Words.lineH(big, far, farSize(far, text, at), at.bigW);
        return line > 0 && Words.fits(small, text, TurnBox.DRIVING, at.textW, at.under(line));
    }

    /** The distance is larger than other driving text where it and two lines of the instruction have room for that. */
    private float farSize(String far, String text, TurnBox at) {
        float line = Words.lineH(big, far, TurnBox.FAR, at.bigW);
        return line > 0 && at.plate >= 56 && Words.fits(small, text, TurnBox.DRIVING, at.textW, at.under(line))
                ? TurnBox.FAR : TurnBox.DRIVING;
    }

    /** One text beside the arrow. */
    private void alone(String text) {
        TurnBox at = ways[ways.length - 1];
        for (int i = ways.length - 1; i >= 0; i--) {
            if (Words.fits(big, text, TurnBox.DRIVING, ways[i].bigW, ways[i].h)) at = ways[i];
        }
        small.setVisibility(GONE);
        Words.textIn(big, text, TurnBox.DRIVING, at.bigW, at.h);
        float h = Math.min(at.h, Words.box(big, text, at.bigW)[1]);
        float all = snug ? Math.min(at.h, Math.max(h, at.plate) + 24) : at.h;
        street = null;
        size(at.w, all);
        plate(at, (all - at.plate) / 2);
        place(big, at.bigX, (all - h) / 2, at.bigW, h);
    }

    private void size(float w, float h) {
        if (snug) place(this, TurnBox.AT, TurnBox.AT, w, h);
    }

    private void plate(TurnBox at, float y) {
        place(arrow, at.side, y, at.plate, at.plate);
        int in = Nav.picture ? 0 : Env.px(at.plate * (1 - ARROW) / 2);
        arrow.setPadding(in, in, in, in);
    }

    /** Give a view another place; it is laid out again only when that changes. */
    private static void place(View v, float x, float y, float w, float h) {
        LayoutParams to = Stage.at(x, y, w, h), at = (LayoutParams) v.getLayoutParams();
        if (to.leftMargin != at.leftMargin || to.rightMargin != at.rightMargin || to.topMargin != at.topMargin
                || to.width != at.width || to.height != at.height) v.setLayoutParams(to);
    }
}
