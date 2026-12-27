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
import io.github.eatheun.broady.ui.Shapes;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Button;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Style;

/**
 * The Shortcuts card: 2x2 apps, each as wide as the card allows so its name has room, that fold down to just its
 * title. The other saved shortcuts stay saved ({@link ShortcutSlots}).
 *
 * <p>The whole title bar is the fold target, not only the little chevron, so it is easy to hit with
 * a thumb while driving. The pencil sits outside that bar and keeps its own meaning.</p>
 */
public final class ShortcutsCard extends FrameLayout implements Apps.Listener, View.OnClickListener,
        SharedPreferences.OnSharedPreferenceChangeListener {

    /** Where the title starts, and the size of the chevron and of the plus of an empty slot, in units. */
    private static final float TITLE_X = 24, ICON = 32;
    /** The corner of an empty slot, about that of an app's icon. */
    private static final int SLOT_CORNER = 15;

    /** The room beside the title bar, and the height of the line of a name. */
    private static final float EDGE = 8, LABEL_H = 30;

    /** The room for the title in the title bar, and for the name in a cell. */
    private final float titleW, labelW;
    /** How high the card is when folded away: the title bar and nothing else. */
    private final float foldH;
    private final FrameLayout[] cells = new FrameLayout[ShortcutSlots.SHOWN];
    private final ImageView[] icons = new ImageView[ShortcutSlots.SHOWN];
    private final TextView[] labels = new TextView[ShortcutSlots.SHOWN];
    /** The saved slot each cell shows. */
    private int[] slots;
    private final TextView title;
    private final ImageView chevron;
    private final Button edit;
    private final FrameLayout grid;
    private boolean editing;
    private boolean folded;
    private int openH;        // the height the layout gave this card, so folding can put it back

    /**
     * A shortcuts card filling its area of {@code w} by {@code h} units, at least the 264 by 228 the layout guards: the
     * title bar at its top, and the cells share what is left.
     */
    public ShortcutsCard(Context c, float w, float h) {
        super(c);
        setBackground(Plate.card(Theme.style));
        setClipChildren(false);
        float cw = ShortcutSlots.cellW(w), ch = ShortcutSlots.cellH(h), name = LABEL_H * Words.scale;
        float size = ShortcutSlots.icon(h, name);
        float headY = ShortcutSlots.headY(h), key = Style.TOUCH, headW = w - 2 * EDGE - key;
        foldH = 2 * headY + key;
        // On a narrow card the chevron makes room for the title.
        float chevronX = headW - (w < 300 ? ICON : (key + ICON) / 2);
        titleW = chevronX - TITLE_X + EDGE;
        labelW = ShortcutSlots.labelW(w);

        // The title bar. One tap target across its whole width, with the pencil clear of it.
        FrameLayout head = Stage.add(this, new FrameLayout(c), EDGE, headY, headW, key);
        head.setBackground(Plate.bare(Theme.style, Style.BUTTON_CORNER));
        title = Stage.add(head, Words.text(c, 24, Words.medium, Theme.INK), TITLE_X - EDGE, 0, titleW, key);
        title.setGravity(Stage.start() | Gravity.CENTER_VERTICAL);
        Words.textIn(title, c.getString(R.string.shortcuts_title), 24, titleW);
        chevron = Stage.add(head, Shapes.icon(c, R.drawable.ic_chevron, Theme.INK_2), chevronX, (key - ICON) / 2,
                ICON, ICON);
        head.setOnClickListener(this);

        edit = Button.icon(c, Theme.style, Button.Kind.BARE, c.getDrawable(R.drawable.ic_edit), c.getString(R.string.cd_edit))
                .quiet();
        Stage.add(this, edit, EDGE + headW, headY, key, key);
        edit.setOnClickListener(this);

        float top = ShortcutSlots.gridY(h);
        grid = Stage.add(this, new FrameLayout(c), 0, top, w, h - top);
        grid.setClipChildren(false);
        for (int i = 0; i < cells.length; i++) {
            final int n = i;
            FrameLayout cell = Stage.add(grid, new FrameLayout(c),
                    ShortcutSlots.EDGE + (i % ShortcutSlots.COLS) * cw, (i / ShortcutSlots.COLS) * ch, cw, ch);
            cell.setClipChildren(false);
            // The icon and the name under it are in the middle of the cell together.
            float gap = Math.min(4, (ch - size - name) / 3), y = (ch - size - gap - name) / 2;
            icons[i] = Stage.add(cell, new ImageView(c), (cw - size) / 2, y, size, size);
            icons[i].setScaleType(ImageView.ScaleType.FIT_CENTER);
            labels[i] = Stage.add(cell, Words.text(c, 24, Words.medium, Theme.INK), (cw - labelW) / 2, y + size + gap, labelW,
                    ch - y - size - gap);
            labels[i].setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(Plate.bare(Theme.style, Style.BUTTON_CORNER));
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
            lp.height = folded ? Env.px(foldH) : openH;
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
        edit.icon(getContext().getDrawable(on ? R.drawable.ic_check : R.drawable.ic_edit));
        edit.setContentDescription(getContext().getString(on ? R.string.cd_done : R.string.cd_edit));
        edit.setSelected(on);
        Words.textIn(title, getContext().getString(on ? R.string.shortcuts_choose : R.string.shortcuts_title), 24, titleW);
        for (FrameLayout cell : cells) {
            cell.setBackground(on ? Plate.raised(Theme.style, Style.BUTTON_CORNER)
                    : Plate.bare(Theme.style, Style.BUTTON_CORNER));
        }
    }

    private void refresh() {
        slots = Shortcuts.shown(getContext());
        for (int i = 0; i < cells.length; i++) {
            Apps.App a = Shortcuts.get(getContext(), slots[i]);
            icons[i].setBackground(showIcon(icons[i], a, 0) ? null : Plate.raised(Theme.style, SLOT_CORNER));
            String label = a != null ? a.label : getContext().getString(R.string.shortcut_add);
            Words.textIn(labels[i], label, 24, labelW);
            cells[i].setContentDescription(label);
        }
    }

    /**
     * Show the icon of {@code a} with {@code in} units free around it, or a plus when there is no app or its icon could not
     * be drawn; false then.
     */
    static boolean showIcon(ImageView iv, Apps.App a, float in) {
        boolean own = a != null && a.icon != null;
        iv.setImageDrawable(own ? a.icon.drawable(iv.getResources()) : iv.getContext().getDrawable(R.drawable.ic_add));
        iv.setImageTintList(own ? null : ColorStateList.valueOf(Theme.INK_2));
        int pad = own ? Env.px(in) : Math.max(0, (iv.getLayoutParams().width - Env.px(ICON)) / 2);
        iv.setPadding(pad, pad, pad, pad);
        return own;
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
