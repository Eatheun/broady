package io.github.eatheun.kit;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * Everything that opens over a screen: one card on a plain tint, and nothing outside the card. A tap beside the card and
 * the back key cancel it, which for a question is the safe answer, and a screen reader finds that space as a control.
 * {@link #dismiss} closes it without an answer.
 *
 * <p>What is added stands in the card from its top down. A list among it scrolls when all of it is higher than the
 * window. Put a title in only when the card does not explain itself; the name is always said by a screen reader.
 */
public class Popup extends Dialog {
    /**
     * For this long after it opened a tap beside the card does nothing: the second tap of a slow double tap on the button
     * that opened it lands there, and must not close it.
     */
    private static final int SETTLE_MS = 500;
    /** How wide a card of rows is, its foot, and what always stays free at each side of the card, in units. */
    private static final int WIDTH = 620, FOOT = 8, ROOM = 40;

    final Style style;
    final Card card;
    private final Frame frame;
    private int wide = WIDTH, roomX = ROOM, roomY = ROOM;

    /** @param name what a screen reader says when it opens */
    public Popup(Context c, Style style, CharSequence name) {
        this(c, style, name, Style.CARD_CORNER);
    }

    Popup(Context c, Style style, CharSequence name, int corner) {
        super(c, android.R.style.Theme_Translucent_NoTitleBar);
        this.style = style;
        setTitle(name);
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(style.behind));
        w.setWindowAnimations(style.motion ? android.R.style.Animation_Toast : 0);
        if (c instanceof Activity) sameBars(w, ((Activity) c).getWindow());
        card = new Card(c, style, style.popup, corner);
        card.setPadding(0, 0, 0, style.px(FOOT));
        // A touch on the card that nothing in it takes ends there.
        card.setOnTouchListener((v, e) -> e.getActionMasked() == MotionEvent.ACTION_DOWN);
        frame = new Frame(c);
        setContentView(frame);
    }

    /** The bars of the system stay as the screen under it has them. */
    private static void sameBars(Window own, Window under) {
        int bars = WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS;
        own.setFlags(under.getAttributes().flags, bars);
        own.setStatusBarColor(under.getStatusBarColor());
        own.setNavigationBarColor(under.getNavigationBarColor());
        own.getDecorView().setSystemUiVisibility(under.getDecorView().getSystemUiVisibility());
    }

    /** How wide the card is, in units, where the window has room for that. A list has its width already. */
    public Popup wide(int units) {
        wide = units;
        return this;
    }

    /** What stays free at the sides of the card, and at its top and foot, in units. */
    final void room(int x, int y) {
        roomX = x;
        roomY = y;
    }

    /** How wide the card is in a window that has this much room for it, in pixels. */
    int widthIn(int room, int high) {
        return Math.min(style.px(wide), room);
    }

    /** Stand at the end of the window and over its whole height, as a sheet, in place of the middle. */
    public Popup atSide() {
        frame.place(Gravity.END, LinearLayout.LayoutParams.MATCH_PARENT);
        return this;
    }

    /** Add something that is always in sight, such as a title or a {@link Choice}, with this much air, in units. */
    public Popup add(View v, int side, int top, int foot) {
        LinearLayout.LayoutParams p = asWideAsTheCard();
        p.setMargins(style.px(side), style.px(top), style.px(side), style.px(foot));
        card.addView(v, p);
        return this;
    }

    public Popup add(View v) {
        return add(v, 0, 0, 0);
    }

    /** Add rows with a faint line between them. */
    public Popup rows(Iterable<Row> rows) {
        LinearLayout list = new LinearLayout(getContext());
        Card.list(list, style);
        View chosen = null;
        for (Row r : rows) {
            list.addView(r, asWideAsTheCard());
            if (r.isChosen()) chosen = r;
        }
        if (card.getChildCount() == 0) list.setPadding(0, style.px(FOOT), 0, 0);
        return scrolls(list, chosen);
    }

    /** A row for {@link #rows} that closes the popup and then does this. */
    public Row row(CharSequence name, Runnable does) {
        return new Row(getContext(), style, name, null).onTap(() -> closeAnd(does));
    }

    /** Add something that scrolls when it is too high, and starts with {@code first} in sight if that is not null. */
    final Popup scrolls(View v, View first) {
        fills(new Scroll(getContext(), v, first));
        return this;
    }

    /** Add what gives way when the window is too low for all of it. */
    final void fills(View v) {
        LinearLayout.LayoutParams p = asWideAsTheCard();
        p.weight = 1;
        card.addView(v, p);
    }

    private static LinearLayout.LayoutParams asWideAsTheCard() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    /**
     * Add the two answers at the foot. The safe one, on the left, cancels, as a tap beside the card does; the strong one
     * closes the popup and does {@code agreed}.
     */
    public Popup answers(CharSequence safe, CharSequence strong, Runnable agreed) {
        Button no = Button.words(getContext(), style, Button.Kind.PLAIN, safe);
        Button yes = Button.words(getContext(), style, Button.Kind.MAIN, strong);
        no.setOnClickListener(v -> cancel());
        yes.setOnClickListener(v -> closeAnd(agreed));
        LinearLayout both = new LinearLayout(getContext());
        both.setClipChildren(false);
        both.addView(no, answer(no, 0));
        both.addView(yes, answer(yes, 16));
        add(both, 24, 16, 24 - FOOT);
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) both.getLayoutParams();
        p.width = LinearLayout.LayoutParams.WRAP_CONTENT;
        p.gravity = Gravity.END;
        return this;
    }

    /** As wide as its words ask for. Where there is no room for both, the longer one gives way more. */
    private LinearLayout.LayoutParams answer(Button b, int before) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, b.getSuggestedMinimumWidth());
        p.setMarginStart(style.px(before));
        return p;
    }

    /** Close the popup, then do this. */
    public final void closeAnd(Runnable does) {
        dismiss();
        does.run();
    }

    /** Lay this over the tint, beside the card. */
    final void beside(View v, FrameLayout.LayoutParams where) {
        frame.addView(v, where);
    }

    @Override protected void onStart() {
        super.onStart();
        frame.postDelayed(() -> frame.space.setOnClickListener(v -> cancel()), SETTLE_MS);
    }

    /** The whole window: the space beside the card, and the card. */
    private final class Frame extends FrameLayout {
        final View space;

        Frame(Context c) {
            super(c);
            setClipChildren(false);
            card.setId(View.generateViewId());
            space = new View(c);
            space.setContentDescription(c.getText(android.R.string.cancel));
            space.setAccessibilityTraversalAfter(card.getId());
            addView(space);
            addView(card);
            place(Gravity.CENTER, LayoutParams.WRAP_CONTENT);
        }

        void place(int gravity, int height) {
            card.setLayoutParams(new LayoutParams(LayoutParams.WRAP_CONTENT, height, gravity));
        }

        @Override protected void onMeasure(int w, int h) {
            LayoutParams p = (LayoutParams) card.getLayoutParams();
            p.width = widthIn(MeasureSpec.getSize(w) - 2 * style.px(roomX), MeasureSpec.getSize(h) - 2 * style.px(roomY));
            p.topMargin = p.bottomMargin = style.px(roomY);
            super.onMeasure(w, h);
        }
    }

    /** A list that scrolls, with a mark when there is more of it. */
    private final class Scroll extends ScrollView {
        private final ScrollMark mark = new ScrollMark(style);
        private View first;

        Scroll(Context c, View all, View first) {
            super(c);
            this.first = first;
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
            addView(all);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (first == null) return;
            scrollTo(0, first.getTop() - (getHeight() - first.getHeight()) / 2);
            first = null;
        }

        /** The card does not clip what is in it, as the shadow of a button may go past it, so the list ends here. */
        @Override protected void dispatchDraw(Canvas c) {
            c.clipRect(0, getScrollY(), getWidth(), getScrollY() + getHeight());
            super.dispatchDraw(c);
            mark.draw(c, this, computeVerticalScrollRange(), getHeight(), getScrollY(), getScrollY());
            boolean last = card.indexOfChild(this) == card.getChildCount() - 1;
            if (!last && canScrollVertically(1)) mark.goesOn(c, this, getScrollY() + getHeight());
        }
    }
}
