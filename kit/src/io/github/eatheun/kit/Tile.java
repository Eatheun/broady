package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.RadioButton;

/** A picture with a name, to choose one of several by its looks. The chosen one is tinted and has a tick. */
public final class Tile extends Part {
    private static final int INSIDE = 8, NAME_ROW = 68;
    /** How far in the name and the tick stand, less in a tile that is less wide than {@code NARROW}, and what parts them. */
    private static final int SIDE = 24, LEAST_SIDE = 16, NARROW = 250, GAP = 8;
    /** How far the corners reach past the picture, whose soft edge would be seen there, in units. */
    private static final int PAST = 2;
    private final Surface surface;
    private final Drawable picture, tick;
    private final CharSequence name;
    /**
     * The corners of the picture, those at its top and those at its foot, where the tile itself is shown again. A round
     * clip around the picture looks the same, but then every kind of shape in it needs a program of its own on the
     * graphics chip, and the first frame with tiles takes much longer.
     */
    private final Path[] corners = {new Path(), new Path()};

    /** @param picture fills the tile above the name, and gets round corners there */
    public Tile(Context c, Style style, Drawable picture, CharSequence name) {
        super(c, style);
        this.picture = picture;
        this.name = name;
        tick = new TickMark(style);
        surface = new Surface(style, style.card, Style.CARD_CORNER);
        surface.linesLast = true;
        setBackground(surface);
        setClickable(true);
        setFocusable(true);
        shrinkWhenPressed();
    }

    /** How high a tile {@code width} units wide is when its picture is {@code shape} times as high as it is wide. */
    public static float height(float width, float shape) {
        return INSIDE + (width - 2 * INSIDE) * shape + NAME_ROW;
    }

    @Override public void setSelected(boolean on) {
        super.setSelected(on);
        surface.skin(on ? style.chosen : style.card);
    }

    @Override Class<? extends View> role() {
        return RadioButton.class;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setText(name);
        info.setCheckable(true);
        info.setChecked(isSelected());
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(200);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(168);
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        int inside = style.px(INSIDE), foot = h - style.px(NAME_ROW), corner = style.px(Style.BUTTON_CORNER);
        picture.setBounds(inside, inside, w - inside, foot);
        Path bare = new Path(), seen = new Path();
        bare.addRoundRect(0, 0, w, h, style.px(Style.CARD_CORNER), style.px(Style.CARD_CORNER), Path.Direction.CW);
        seen.addRoundRect(inside, inside, w - inside, foot, corner, corner, Path.Direction.CW);
        bare.op(seen, Path.Op.DIFFERENCE);
        int from = inside - style.px(PAST), size = inside + corner - from;
        for (int i = 0; i < corners.length; i++) {
            int y = i == 0 ? from : foot + inside - from - size;
            corners[i].rewind();
            corners[i].addRect(from, y, from + size, y + size, Path.Direction.CW);
            corners[i].addRect(w - from - size, y, w - from, y + size, Path.Direction.CW);
            corners[i].op(bare, Path.Op.INTERSECT);
        }
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), side = style.px(w < style.px(NARROW) ? LEAST_SIDE : SIDE), foot = getHeight() - style.px(NAME_ROW);
        picture.draw(c);
        for (Path part : corners) surface.restore(c, part);
        surface.lines(c);
        int middle = (foot + getHeight()) / 2, mark = style.px(TickMark.SIZE);
        int besideTick = isSelected() ? mark + style.px(GAP) : 0, end = side;
        // A long name gets some of the room behind the tick, which then stands under the edge of the picture.
        if (isSelected() && wide(name, Style.TEXT) > w - 2 * side - besideTick) end = style.px(INSIDE);
        CharSequence shown = fit(name, Style.TEXT, w - side - end - besideTick);
        write(c, shown, reversed() ? w - side - wideNow(shown) : side, middle, style.ink);
        if (!isSelected()) return;
        int left = reversed() ? end : w - end - mark;
        tick.setBounds(left, middle - mark / 2, left + mark, middle - mark / 2 + mark);
        tick.draw(c);
    }
}
