package io.github.eatheun.broady.cards;

import android.content.Context;
import android.view.Gravity;
import android.widget.FrameLayout;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Style;

/**
 * The previous, play or pause, and next buttons of the player card and the mini player: play in the middle of the width
 * they get, and the other two at its ends. They keep their order in every language: previous on the left, next on the
 * right.
 */
public final class Controls extends FrameLayout {
    /** How high they are, and the least width they need, in units. */
    static final float HEIGHT = Style.TOUCH, LEAST = 3 * Style.TOUCH;

    private final Button play;
    private boolean playing;

    public Controls(Context c) {
        super(c);
        setClipChildren(false);
        Media m = Media.get(c);
        add(Button.Kind.BARE, R.drawable.ic_prev, R.string.cd_prev, Gravity.LEFT, m::prev);
        play = add(Button.Kind.ROUND, R.drawable.ic_play, R.string.cd_play, Gravity.CENTER_HORIZONTAL, m::playPause);
        add(Button.Kind.BARE, R.drawable.ic_next, R.string.cd_next, Gravity.RIGHT, m::next);
    }

    private Button add(Button.Kind kind, int icon, int label, int side, Runnable does) {
        Context c = getContext();
        Button b = Button.icon(c, Theme.style, kind, c.getDrawable(icon), c.getString(label));
        b.setOnClickListener(v -> press(does));
        int size = Env.px(HEIGHT);
        addView(b, new LayoutParams(size, size, side));
        return b;
    }

    /** Do what a button says; with no player open, each of them opens the last one. */
    private void press(Runnable does) {
        Context c = getContext();
        if (Media.get(c).has()) {
            does.run();
        } else if (!Media.openPlayer(c)) {
            Messages.say(c, c.getString(R.string.toast_play_first));
        }
    }

    public void setPlaying(boolean p) {
        if (p == playing) return;
        playing = p;
        Context c = getContext();
        play.icon(c.getDrawable(p ? R.drawable.ic_pause : R.drawable.ic_play));
        play.setContentDescription(c.getString(p ? R.string.cd_pause : R.string.cd_play));
    }
}
