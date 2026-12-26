package io.github.eatheun.broady.cards;

import android.content.Context;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.ui.Ui;

/** The previous / play-pause / next buttons, used by the player card and the mini player. */
public final class Controls extends FrameLayout {
    /** The smallest touch target, in design units: the car-size default, 76. */
    private static final float MIN_TOUCH = 76;

    private final ImageView play;
    private final FrameLayout pb;

    /** How far the touch target of previous and next reaches past the icon on each side. */
    private static float pad(float iconSize) {
        return Math.max(0, (MIN_TOUCH - iconSize) / 2f);
    }

    /** The gap between the play button and each outer icon: at least the pad, so no touch target reaches into play. */
    private static float gap(float iconSize, float gap) {
        return Math.max(gap, pad(iconSize));
    }

    /** Total width in design units, from the touch target of one outer button to that of the other. */
    public static float width(float playSize, float iconSize, float gap) {
        return (pad(iconSize) + iconSize + gap(iconSize, gap)) * 2 + playSize;
    }

    public Controls(Context c, float playSize, float iconSize, float gap) {
        super(c);
        // Previous and next get a touch target of MIN_TOUCH units with the icon centred inside it, so the icon and
        // the play button stay where they were.
        float pad = pad(iconSize), touch = iconSize + pad * 2;
        gap = gap(iconSize, gap);
        float ty = (playSize - touch) / 2f, playX = pad + iconSize + gap;
        // Player buttons keep their order in every language: previous on the left, next on the right.
        float end = playX + playSize + gap - pad;
        ImageView prev = Ui.add(this, Ui.icon(c, R.drawable.ic_prev, Ui.TEXT), Ui.layoutRtl ? end : 0, ty, touch, touch);
        prev.setPadding(Env.px(pad), Env.px(pad), Env.px(pad), Env.px(pad));
        prev.setContentDescription(c.getString(R.string.cd_prev));
        Ui.pressable(prev, -1);
        prev.setOnClickListener(v -> press(Media.get(c)::prev));

        pb = Ui.add(this, new FrameLayout(c), playX, 0, playSize, playSize);
        pb.setBackground(Ui.surface(-1, Ui.BUTTON_T, Ui.BUTTON_B));
        float is = playSize * 0.46f;
        play = Ui.add(pb, Ui.icon(c, R.drawable.ic_play, Ui.TEXT), (playSize - is) / 2f, (playSize - is) / 2f, is, is);
        pb.setContentDescription(c.getString(R.string.cd_play));
        Ui.pressable(pb, -1);
        pb.setOnClickListener(v -> press(Media.get(c)::playPause));

        ImageView next = Ui.add(this, Ui.icon(c, R.drawable.ic_next, Ui.TEXT), Ui.layoutRtl ? 0 : end, ty, touch, touch);
        next.setPadding(Env.px(pad), Env.px(pad), Env.px(pad), Env.px(pad));
        next.setContentDescription(c.getString(R.string.cd_next));
        Ui.pressable(next, -1);
        next.setOnClickListener(v -> press(Media.get(c)::next));
    }

    /** Do what a button says; with no player open, each of them opens the last one. */
    private void press(Runnable does) {
        Context c = getContext();
        if (Media.get(c).has()) {
            does.run();
        } else if (!Media.openPlayer(c)) {
            Toast.makeText(c, c.getString(R.string.toast_play_first), Toast.LENGTH_SHORT).show();
        }
    }

    public void setPlaying(boolean p) {
        play.setImageResource(p ? R.drawable.ic_pause : R.drawable.ic_play);
        pb.setContentDescription(getContext().getString(p ? R.string.cd_pause : R.string.cd_play));
    }
}
