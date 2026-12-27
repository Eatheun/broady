package io.github.eatheun.broady;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.eatheun.broady.core.AppLanguages;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.LanguageRow;
import io.github.eatheun.broady.core.LanguageShelf;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.NameTile;
import io.github.eatheun.kit.Scroll;
import io.github.eatheun.kit.Style;

/**
 * The first thing after a fresh install, over the whole window: the languages by their own names, and an arrow that goes on
 * once one is picked. One in the app or on the unit is used at once, which builds the screen again. Another one is
 * downloaded first. When that fails the arrow goes on without it, and it comes later ({@link LanguageShelf#again}).
 */
final class LanguageStep extends FrameLayout {
    /** The room over the tiles for their shadows, and how far those at the foot fade where there are more. */
    private static final int AROUND = 24, FADE = 44;

    private final LanguageShelf shelf;
    private final Runnable goOn;
    private final Map<String, NameTile> tiles = new HashMap<>();
    private final Label said;
    private final Button next;
    private View list;
    private String picked;
    /** Whether the picked one was asked for, and whether it could not be had, which it is tried again after. */
    private boolean asked, failed;

    /** @param goOn is run when the picked language did not come and the person goes on without it */
    LanguageStep(Context c, Runnable goOn) {
        super(c);
        shelf = AppLanguages.get(c);
        this.goOn = goOn;
        setBackgroundColor(Theme.GROUND);
        setClipChildren(false);
        LanguageStepRoom room = new LanguageStepRoom(Stage.screenW, Stage.screenH, 0);
        said = new Label(c, Theme.style, Label.Kind.QUIET, Style.TEXT, "").whole();
        said.setMaxLines(2);
        said.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        Stage.add(this, said, room.side, room.next - LanguageStepRoom.WORDS_OVER, room.words(Stage.screenW),
                LanguageStepRoom.NEXT_H + 2 * LanguageStepRoom.WORDS_OVER);
        next = Button.next(c, Theme.style, c.getString(R.string.action_next));
        next.setOnClickListener(v -> next());
        next.setEnabled(false);
        Stage.add(this, next, Stage.screenW - room.side - LanguageStepRoom.NEXT_W, room.next, LanguageStepRoom.NEXT_W,
                LanguageStepRoom.NEXT_H);
        listed();
        shelf.onScreen();
    }

    /** Show the languages there are now, all at once: none before it was read which there are. */
    void listed() {
        if (!shelf.known()) return;
        if (list != null) removeView(list);
        tiles.clear();
        List<String> tags = shelf.offered(inApp());
        if (!tags.contains(picked)) {
            picked = null;
            asked = failed = false;
        }
        LanguageStepRoom room = new LanguageStepRoom(Stage.screenW, Stage.screenH, tags.size());
        FrameLayout all = new FrameLayout(getContext());
        all.setMinimumHeight(Env.px(AROUND + room.all + room.foot));
        all.setClipChildren(false);
        for (int i = 0; i < tags.size(); i++) {
            String tag = tags.get(i);
            NameTile t = new NameTile(getContext(), Theme.style, LanguageNames.of(getContext(), tag));
            t.setOnClickListener(v -> pick(tag));
            tiles.put(tag, t);
            Stage.add(all, t, room.x(i), AROUND + room.y(i), room.tileW, room.tileH);
        }
        Scroll scroll = new Scroll(getContext(), Theme.style, all, () -> 0);
        scroll.setVerticalFadingEdgeEnabled(room.all > room.seen);
        scroll.setFadingEdgeLength(Env.px(FADE));
        list = scroll;
        addView(list, 0, Stage.at(0, room.top - AROUND, Stage.screenW, AROUND + room.seen + room.foot));
        show();
    }

    private Map<String, String> inApp() {
        Map<String, String> names = new LinkedHashMap<>();
        for (String tag : Languages.TAGS) names.put(tag, LanguageNames.of(getContext(), tag).toString());
        return names;
    }

    /** This language is doing something else now. */
    void changed(String tag) {
        if (tiles.containsKey(tag)) show();
    }

    private void pick(String tag) {
        if (asked) shelf.waitForNone();
        asked = failed = false;
        picked = tag;
        show();
    }

    private void next() {
        if (failed) {
            goOn.run();
            return;
        }
        asked = true;
        shelf.use(picked);
        show();
    }

    private void show() {
        for (Map.Entry<String, NameTile> t : tiles.entrySet()) {
            t.getValue().setSelected(t.getKey().equals(picked));
            t.getValue().sign(shelf.here(t.getKey()) ? null : getContext().getDrawable(R.drawable.ic_download));
        }
        LanguageRow.Line now = asked ? shelf.row(picked).line : LanguageRow.Line.NONE;
        failed |= now == LanguageRow.Line.FAILED;
        said.setText(now == LanguageRow.Line.LOADING ? getContext().getString(R.string.lang_loading)
                : failed ? getContext().getString(R.string.lang_later) : "");
        next.setEnabled(picked != null && (!asked || failed));
    }

    /** It takes every touch in the window, so nothing on Home behind it is pressed by mistake. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        return true;
    }
}
