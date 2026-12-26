package io.github.eatheun.kit;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.widget.ImageView;

/** A card that folds: a header, and what it hides until it is tapped. */
public final class Fold extends Card {
    private final ImageView arrow;
    private final View inside;

    public Fold(Context c, Style style, CharSequence name, View inside) {
        super(c, style, style.card, Style.CARD_CORNER);
        this.inside = inside;
        arrow = new ImageView(c);
        arrow.setImageDrawable(new Mark(Mark.DOWN, style.ink));
        int size = style.px(32);
        arrow.setMinimumWidth(size);
        arrow.setMinimumHeight(size);
        Row header = new Row(c, style, name, null).end(arrow).onTap(() -> open(!isOpen()));
        header.setMinimumHeight(style.px(Style.TOUCH));
        header.setAccessibilityDelegate(new Spoken());
        with(header, inside);
        open(false);
    }

    public boolean isOpen() {
        return inside.getVisibility() == VISIBLE;
    }

    public void open(boolean yes) {
        inside.setVisibility(yes ? VISIBLE : GONE);
        arrow.setRotation(yes ? 180 : 0);
    }

    /** A screen reader says by itself that something is open or closed when it can be closed or opened. */
    private final class Spoken extends View.AccessibilityDelegate {
        @Override public void onInitializeAccessibilityNodeInfo(View header, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(header, info);
            info.addAction(isOpen() ? AccessibilityAction.ACTION_COLLAPSE : AccessibilityAction.ACTION_EXPAND);
        }

        @Override public boolean performAccessibilityAction(View header, int action, Bundle args) {
            boolean expand = action == AccessibilityNodeInfo.ACTION_EXPAND;
            if (!expand && action != AccessibilityNodeInfo.ACTION_COLLAPSE) {
                return super.performAccessibilityAction(header, action, args);
            }
            open(expand);
            return true;
        }
    }
}
