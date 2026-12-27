package io.github.eatheun.broady;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Label;
import io.github.eatheun.kit.Scroll;
import io.github.eatheun.kit.Style;

/**
 * The Settings screen: a title row that stays, and under it one page ({@link SettingsPage}), which scrolls when it is
 * higher than its room. It is in window units, beside the shell. The activity builds it again for another page, for a
 * choice that changes how it looks, and when the window changes ({@link SettingsRoom}).
 */
final class SettingsScreen extends FrameLayout {
    /** What the screen shows ({@code HomeActivity.page}): its first page, or one of the others. */
    static final int ROWS = 0, PERMISSIONS = 1, LAYOUT = 2, COLOURS = 3, ADVANCED = 4, LANGUAGE = 5;
    /** What scrolls under the title row ends this far over where the cards start, in units. */
    private static final int OVER = 8;

    private final SettingsPage page;
    private final Scroll body;

    /**
     * The page the activity has up, on a screen {@code w} by {@code h} units, with its cards from {@code start} to
     * {@code end} short of the far edge.
     *
     * @param startAt how far down it is scrolled at first, in units
     */
    SettingsScreen(HomeActivity act, float w, float h, float start, float end, float startAt) {
        super(act);
        SettingsRoom room = new SettingsRoom(w - start - end, h);
        page = page(act, room);
        page.setPaddingRelative(Env.px(start), Env.px(OVER), Env.px(end), Env.px(SettingsRoom.GAP));
        page.refresh();
        body = new Scroll(act, Theme.style, page, () -> Env.px(startAt));
        LayoutParams under = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        under.topMargin = Env.px(page.top() - OVER);
        addView(body, under);
        LayoutParams top = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Env.px(SettingsRoom.ROW));
        top.topMargin = Env.px(room.air);
        top.setMarginStart(Env.px(start));
        top.setMarginEnd(Env.px(end));
        // The shadow of its button goes past it, so it has a layer of its own: what scrolls is clipped, and then only that
        // part of the screen is drawn again when it moves, not the bar too.
        Stage.raised(this).addView(titleRow(act), top);
    }

    private static SettingsPage page(HomeActivity act, SettingsRoom room) {
        switch (act.page) {
            case PERMISSIONS: return new PermissionsPage(act, room);
            case LAYOUT: return new LayoutPage(act, room);
            case COLOURS: return new ColoursPage(act, room);
            case ADVANCED: return new AdvancedPage(act, room);
            case LANGUAGE: return new LanguagePage(act, room);
            default: return new EverydayPage(act, room);
        }
    }

    /** The title, what belongs to it, and at the end the version or the way back. */
    private View titleRow(HomeActivity act) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        Label title = new Label(act, Theme.style, Label.Kind.STRONG, Style.TITLE, act.getString(page.title));
        title.setPaddingRelative(Env.px(8), 0, Env.px(24), 0);
        row.addView(title);
        View beside = page.beside();
        if (beside != null) row.addView(beside);
        row.addView(new View(act), new LinearLayout.LayoutParams(0, 0, 1));
        row.addView(page.end());
        return row;
    }

    /** How far down it is scrolled, in units. */
    float position() {
        return body.position() / Env.s;
    }

    void toTop() {
        body.scrollTo(0, 0);
    }

    /** Show every choice and status as it is now. */
    void refresh() {
        page.refresh();
    }
}
