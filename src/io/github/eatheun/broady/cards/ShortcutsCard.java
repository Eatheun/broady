package io.github.eatheun.broady.cards;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;

/**
 * The Shortcuts card: 2x2 apps, each as wide as the card allows so its name has room, that fold down to just its
 * title. The other saved shortcuts stay saved ({@link ShortcutSlots}).
 *
 * <p>The whole title bar is the fold target, not only the little chevron, so it is easy to hit with
 * a thumb while driving. The pencil sits outside that bar and keeps its own meaning.</p>
 */
public final class ShortcutsCard extends FrameLayout implements Apps.Listener, View.OnClickListener,
        SharedPreferences.OnSharedPreferenceChangeListener {

    /** How high the card is when folded away: the title bar and nothing else, at the 76-unit target. */
    private static final float FOLD_H = 76f;

    /** The room for the title in the title bar, and for the name in a cell. */
    private final float titleW, labelW;
    private final FrameLayout[] cells = new FrameLayout[ShortcutSlots.SHOWN];
    private final ImageView[] icons = new ImageView[ShortcutSlots.SHOWN];
    private final TextView[] labels = new TextView[ShortcutSlots.SHOWN];
    /** The saved slot each cell shows. */
    private int[] slots;
    private final TextView title;
    private final ImageView chevron;
    private final ImageView edit;
    private final FrameLayout grid;
    private boolean editing;
    private boolean folded;
    private int openH;        // the height the layout gave this card, so folding can put it back

    /**
     * A shortcuts card filling its area of {@code w} by {@code h} units, at least the 264 by 248 the layout guards: the
     * title bar and the cells take its width, and keep their height, centred in the card.
     */
    public ShortcutsCard(Context c, float w, float h) {
        super(c);
        setBackground(Shapes.card());
        float cw = ShortcutSlots.cellW(w), ch = ShortcutSlots.CELL_H;
        float inW = 2 * ShortcutSlots.EDGE + ShortcutSlots.COLS * cw;
        titleW = inW - 136;
        labelW = ShortcutSlots.labelW(w);
        int py = Env.px(Math.max(0, (h - LayoutFile.min("shortcuts")[1]) / 2));
        setPadding(0, py, 0, py);

        // The title bar. One tap target across its whole width, with the pencil clear of it.
        FrameLayout head = Stage.add(this, new FrameLayout(c), 0, 0, inW - 84, FOLD_H);
        Shapes.pressable(head, -1);
        title = Stage.add(head, Words.text(c, 24, Words.bold, Theme.INK), 16, 20, titleW, 32);
        Words.textIn(title, c.getString(R.string.shortcuts_title), 24, titleW);
        chevron = Stage.add(head, Shapes.icon(c, R.drawable.ic_chevron, Theme.INK_2), inW - 118, 22, 32, 32);
        chevron.setPadding(Env.px(3), Env.px(3), Env.px(3), Env.px(3));
        head.setOnClickListener(this);

        edit = Stage.add(this, Shapes.icon(c, R.drawable.ic_edit, Theme.INK_2), inW - 76, 0, 76, 76);
        edit.setPadding(Env.px(20), Env.px(20), Env.px(20), Env.px(20));
        edit.setContentDescription(c.getString(R.string.cd_edit));
        Shapes.pressable(edit, -1);
        edit.setOnClickListener(this);

        grid = Stage.add(this, new FrameLayout(c), 0, 0, inW, 264);
        for (int i = 0; i < cells.length; i++) {
            final int n = i;
            FrameLayout cell = Stage.add(grid, new FrameLayout(c),
                    ShortcutSlots.EDGE + (i % ShortcutSlots.COLS) * cw, 80 + (i / ShortcutSlots.COLS) * ch, cw, ch);
            icons[i] = Stage.add(cell, new ImageView(c), (cw - 44) / 2, 6, 44, 44);
            icons[i].setScaleType(ImageView.ScaleType.FIT_CENTER);
            labels[i] = Stage.add(cell, Words.text(c, 24, Words.medium, Theme.INK), (cw - labelW) / 2, 50, labelW, 32);
            labels[i].setGravity(Gravity.CENTER_HORIZONTAL);
            Shapes.pressable(cell, 16);
            cell.setOnClickListener(this);
            cell.setOnLongClickListener(v -> {
                pick(slots[n]);
                return true;
            });
            cells[i] = cell;
        }
        refresh();
    }

    /** A tap on the pencil, a cell or the title bar. One listener for them all keeps the APK small. */
    @Override public void onClick(View v) {
        if (v == edit) setEditing(!editing);
        else if (v.getParent() == grid) tap(slots[grid.indexOfChild(v)]);
        else setFolded(!folded);
    }

    private void tap(int slot) {
        Apps.App a = Shortcuts.get(getContext(), slot);
        if (editing || a == null) pick(slot);
        else Apps.get(getContext()).launch(getContext(), a);
    }

    private void pick(final int slot) {
        final Context c = getContext();
        AppPicker.show(c, c.getString(R.string.shortcut_n, slot + 1), Shortcuts.get(c, slot), a -> Shortcuts.set(c, slot, a));
    }

    private void setFolded(boolean on) {
        folded = on;
        Choices.prefs(getContext()).edit().putBoolean("shortcutsFolded", on).apply();
        applyFold();
    }

    private void applyFold() {
        Context c = getContext();
        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null && openH == 0) openH = lp.height;
        if (lp != null && openH > 0) {
            // Folded, the card keeps the space above and below its content, so the title stays whole.
            lp.height = folded ? Env.px(FOLD_H) + getPaddingTop() + getPaddingBottom() : openH;
            requestLayout();
        }
        grid.setVisibility(folded ? GONE : VISIBLE);
        chevron.setRotation(folded ? 180f : 0f);
        head().setContentDescription(c.getString(folded ? R.string.cd_unfold : R.string.cd_fold));
    }

    /** The title bar, which is the fold target. */
    private FrameLayout head() {
        return (FrameLayout) getChildAt(0);
    }

    private void setEditing(boolean on) {
        editing = on;
        edit.setImageResource(on ? R.drawable.ic_check : R.drawable.ic_edit);
        edit.setContentDescription(getContext().getString(on ? R.string.cd_done : R.string.cd_edit));
        edit.setImageTintList(ColorStateList.valueOf(on ? Theme.ACCENT : Theme.INK_2));
        Words.textIn(title, getContext().getString(on ? R.string.shortcuts_choose : R.string.shortcuts_title), 24, titleW);
        for (FrameLayout cell : cells) cell.setBackground(on ? Shapes.quiet(20) : null);
    }

    private void refresh() {
        slots = Shortcuts.shown(getContext());
        for (int i = 0; i < cells.length; i++) {
            Apps.App a = Shortcuts.get(getContext(), slots[i]);
            showIcon(icons[i], a);
            String label = a != null ? a.label : getContext().getString(R.string.shortcut_add);
            Words.textIn(labels[i], label, 24, labelW);
            cells[i].setContentDescription(label);
        }
    }

    /** Show the icon of {@code a}, or a plus on a chip when there is no app or its icon could not be drawn. */
    static void showIcon(ImageView iv, Apps.App a) {
        if (a != null && a.icon != null) {
            iv.setImageTintList(null);
            iv.setImageDrawable(a.icon.drawable(iv.getResources()));
            iv.setBackground(null);
            iv.setPadding(0, 0, 0, 0);
        } else {
            iv.setImageResource(R.drawable.ic_add);
            iv.setImageTintList(ColorStateList.valueOf(Theme.INK_2));
            iv.setBackground(Shapes.quiet(16));
            int pad = Env.px(14);
            iv.setPadding(pad, pad, pad, pad);
        }
    }

    @Override public void onAppsChanged() {
        refresh();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        refresh();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        folded = Choices.prefs(getContext()).getBoolean("shortcutsFolded", false);
        applyFold();
        Apps.get(getContext()).add(this);
        Shortcuts.prefs(getContext()).registerOnSharedPreferenceChangeListener(this);
        refresh();
    }

    @Override protected void onDetachedFromWindow() {
        Apps.get(getContext()).remove(this);
        Shortcuts.prefs(getContext()).unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }
}