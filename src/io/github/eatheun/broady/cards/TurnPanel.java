package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.res.ColorStateList;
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

/** The next turn, as the turn card and the drive card show it: the arrow, the distance and the instruction. */
class TurnPanel extends FrameLayout {
    private final TurnBox at;
    private final ImageView arrow;
    private final TextView big, small;

    TurnPanel(Context c, float w, float h) {
        super(c);
        setBackground(Shapes.card(18));
        at = new TurnBox(w, h);
        arrow = Stage.add(this, new ImageView(c), at.textX, at.y, at.arrow, at.arrow);
        arrow.setScaleType(ImageView.ScaleType.FIT_CENTER);
        big = text(TurnBox.DRIVING, true, at.bigX, at.y, at.bigW, at.arrow);
        big.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);
        small = text(at.size, false, at.textX, at.textY, at.textW, at.textH);
    }

    /** A text whose box already has room for the large text size, so it is placed as it is. */
    private TextView text(float size, boolean bold, float x, float y, float w, float h) {
        TextView t = Words.text(getContext(), size, bold ? Words.bold : Words.medium, Theme.INK);
        t.setSingleLine(false);
        addView(t, Stage.at(x, y, w, h));
        return t;
    }

    /** Show the instruction held in {@link Nav}. */
    final void showTurn() {
        if (Nav.icon != null) arrow.setImageBitmap(Nav.icon);
        else arrow.setImageResource(R.drawable.ic_turn);
        // An app's arrow is tinted to match the theme; a full picture keeps its own colours.
        arrow.setImageTintList(Nav.picture ? null : ColorStateList.valueOf(Theme.ACCENT));
        String top = Nav.primary, below = Nav.secondary;
        // What is one line beside the arrow, the distance as a rule, goes there, and the other text gets the lines under it.
        float line = below == null ? 0 : besideArrow(top);
        if (below != null && line == 0) {
            line = besideArrow(below);
            below = line > 0 ? top : null;
            top = line > 0 ? Nav.secondary : top + "\n" + Nav.secondary;
        }
        boolean alone = below == null;
        float[] box = alone ? new float[] {at.y, at.allH} : at.big(line);
        place(arrow, at.y, alone ? at.allH : at.arrow);
        place(big, box[0], box[1]);
        small.setVisibility(alone ? GONE : VISIBLE);
        Words.textIn(big, top, TurnBox.DRIVING, at.bigW, box[1]);
        if (alone) return;
        float foot = box[0] + box[1], h = at.textH - (foot - at.textY);
        place(small, foot, h);
        Words.textIn(small, below, at.size, at.textW, h);
    }

    /** The height of the line {@code s} makes beside the arrow, or 0 when it takes more than one there. */
    private float besideArrow(String s) {
        return Words.lineH(big, s, TurnBox.DRIVING, at.bigW);
    }

    /** Give a view another top and height; it is laid out again only when one of them changes. */
    static void place(View v, float y, float h) {
        LayoutParams lp = (LayoutParams) v.getLayoutParams();
        if (lp.topMargin == Env.px(y) && lp.height == Env.px(h)) return;
        lp.topMargin = Env.px(y);
        lp.height = Env.px(h);
        v.setLayoutParams(lp);
    }
}
