package io.github.eatheun.kit;

import android.content.Context;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Checkable;

import java.util.function.Consumer;

/** What a {@link Switch} and a {@link TickBox} share: they are on or off, and a tap changes that. */
abstract class Toggle extends Part implements Checkable {
    private final Surface surface;
    private boolean on;
    private Consumer<Boolean> listener = now -> { };

    Toggle(Context c, Style style, CharSequence spoken, int corner) {
        super(c, style);
        surface = new Surface(style, skin(false), corner, 0, style.px((Style.TOUCH - Style.LOW) / 2f));
        setBackground(surface);
        setContentDescription(spoken);
        setClickable(true);
        setFocusable(true);
    }

    abstract Skin skin(boolean on);

    /** Told what it is now each time a finger or a screen reader changes it. */
    public void onChange(Consumer<Boolean> l) {
        listener = l;
    }

    @Override public final void setChecked(boolean v) {
        if (v == on) return;
        on = v;
        surface.skin(skin(on));
        invalidate();
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }

    @Override public final boolean isChecked() {
        return on;
    }

    @Override public final void toggle() {
        setChecked(!on);
        listener.accept(on);
    }

    @Override public final boolean performClick() {
        toggle();
        return super.performClick();
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setCheckable(true);
        info.setChecked(on);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(Style.TOUCH);
    }
}
