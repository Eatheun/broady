package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.ui.Ui;

/** The next turn, as the turn card and the drive card show it: the arrow, the distance and the instruction. */
class TurnPanel extends FrameLayout {
    private final TurnBox at;
    private final ImageView arrow;
    private final TextView big, small;

    TurnPanel(Context c, float w, float h) {
        super(c);
        setBackground(Ui.over(18));
        at = new TurnBox(w, h);
        arrow = Ui.add(this, new ImageView(c), at.textX, at.y, at.arrow, at.arrow);
        arrow.setScaleType(ImageView.ScaleType.FIT_CENTER);
        big = text(TurnBox.DRIVING, true, at.bigX, at.y, at.bigW, at.arrow);
        big.setGravity(Ui.textStart() | Gravity.CENTER_VERTICAL);
        small = text(at.size, false, at.textX, at.textY, at.textW, at.textH);
    }

    /** A text whose box already has room for the large text size, so it is placed as it is. */
    private TextView text(float size, boolean bold, float x, float y, float w, float h) {
        TextView t = Ui.text(getContext(), size, bold ? Ui.bold : Ui.medium, Ui.TEXT);
        t.setSingleLine(false);
        addView(t, Ui.at(x, y, w, h));
        return t;
    }

    /** Show the instruction held in {@link Nav}. */
    final void showTurn() {
        if (Nav.icon != null) arrow.setImageBitmap(Nav.icon);
        else arrow.setImageResource(R.drawable.ic_turn);
        // An app's arrow is tinted to match the theme; a full picture keeps its own colours.
        arrow.setImageTintList(Nav.picture ? null : ColorStateList.valueOf(Ui.ACCENT));
        String top = Nav.primary, below = Nav.secondary;
        // What fits beside the arrow, the distance as a rule, goes there, and the other text gets the lines under it.
        if (below != null && !besideArrow(top)) {
            boolean swap = besideArrow(below);
            below = swap ? top : null;
            top = swap ? Nav.secondary : top + "\n" + Nav.secondary;
        }
        boolean alone = below == null;
        height(arrow, alone ? at.allH : at.arrow);
        height(big, alone ? at.allH : at.arrow);
        small.setVisibility(alone ? GONE : VISIBLE);
        Ui.textIn(big, top, TurnBox.DRIVING, at.bigW, alone ? at.allH : at.arrow);
        if (!alone) Ui.textIn(small, below, at.size, at.textW, at.textH);
    }

    private boolean besideArrow(String s) {
        return Ui.fits(big, s, TurnBox.DRIVING, at.bigW, at.arrow);
    }

    private static void height(View v, float h) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp.height == Env.px(h)) return;
        lp.height = Env.px(h);
        v.setLayoutParams(lp);
    }
}
