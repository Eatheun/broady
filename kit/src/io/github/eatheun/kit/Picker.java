package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Many things to pick one of: pictures with names, in a grid that scrolls. The picked one closes it. */
public final class Picker<T> extends Popup {
    private static final int WIDTH = 960, SIDE_ROOM = 80, ROOM = 59, SIDE = 12;
    private final CharSequence spoken;
    private final List<T> items;
    private final Function<T, CharSequence> names;
    private final Function<T, Drawable> pictures;
    private final Consumer<T> picked;

    /**
     * Add what goes above the grid, if anything, before {@link #show}.
     *
     * @param pictures asked for the picture of a thing, for one view, each time it comes in sight
     */
    public Picker(Context c, Style style, CharSequence name, List<T> items, Function<T, CharSequence> names,
            Function<T, Drawable> pictures, Consumer<T> picked) {
        super(c, style, name);
        spoken = name;
        this.items = items;
        this.names = names;
        this.pictures = pictures;
        this.picked = picked;
        wide(WIDTH);
        room(SIDE_ROOM, ROOM);
        card.setPadding(0, 0, 0, 0);
    }

    @Override protected void onStart() {
        fills(new Grid(getContext()));
        super.onStart();
    }

    private final class Grid extends GridView {
        private final ScrollMark mark = new ScrollMark(style);
        private int row;

        Grid(Context c) {
            super(c);
            setContentDescription(spoken);
            int side = style.px(SIDE), top = card.getChildCount() == 0 ? style.px(8) : 0;
            setPadding(side, top, side, 0);
            setStretchMode(STRETCH_COLUMN_WIDTH);
            setVerticalScrollBarEnabled(false);
            setSelector(new Surface(style, style.bare, Style.BUTTON_CORNER, style.px(4), style.px(4)));
            setAdapter(new Cells());
            setOnItemClickListener((grid, cell, i, id) -> closeAnd(() -> picked.accept(items.get(i))));
        }

        @Override protected void onMeasure(int w, int h) {
            int room = MeasureSpec.getSize(h) - getPaddingTop();
            row = style.px(GridFit.row(room / style.exact(1)));
            setNumColumns(GridFit.columns(MeasureSpec.getSize(w) / style.exact(1)));
            int most = Math.min(room, Math.round(row * GridFit.ROWS)) + getPaddingTop();
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(most, MeasureSpec.AT_MOST));
        }

        @Override protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            mark.draw(c, this, computeVerticalScrollRange(), computeVerticalScrollExtent(), computeVerticalScrollOffset(), 0);
        }

        private final class Cells extends BaseAdapter {
            @Override public int getCount() {
                return items.size();
            }

            @Override public T getItem(int i) {
                return items.get(i);
            }

            @Override public long getItemId(int i) {
                return i;
            }

            @Override public View getView(int i, View old, ViewGroup parent) {
                Cell cell = old == null ? new Cell(getContext(), style) : (Cell) old;
                // Not by new layout params: the grid keeps in them that it has yet to attach the cell it measured first.
                cell.setMinimumHeight(row);
                cell.show(names.apply(items.get(i)), pictures.apply(items.get(i)));
                return cell;
            }
        }
    }

    private static final class Cell extends LinearLayout {
        private static final int PICTURE = 72;
        private final ImageView picture;
        private final Label name;

        Cell(Context c, Style style) {
            super(c);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            int side = style.px(6);
            setPadding(side, 0, side, 0);
            picture = new ImageView(c);
            addView(picture, new LayoutParams(style.px(PICTURE), style.px(PICTURE)));
            name = new Label(c, style, Label.Kind.STRONG, Style.TEXT, "");
            name.setTextAlignment(TEXT_ALIGNMENT_CENTER);
            LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            p.topMargin = style.px(8);
            addView(name, p);
        }

        void show(CharSequence called, Drawable looks) {
            name.setText(called);
            picture.setImageDrawable(looks);
        }
    }
}
