package io.github.eatheun.broady.arcade.tubes;

import android.content.Context;
import android.graphics.Canvas;

import java.util.Random;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.arcade.Table;
import io.github.eatheun.broady.arcade.common.GameView;
import io.github.eatheun.broady.arcade.common.Pen;
import io.github.eatheun.broady.ui.Ui;

/**
 * The six tubes. A tap picks a tube up, arrows show where it can pour, and a tap there pours; a tap anywhere else puts
 * it down or picks another. It draws again only on a tap.
 */
final class TubeView extends GameView {
    private final Table table;
    private final Random rnd = new Random();
    private final float step, tubeW, unit, top;
    private TubeRules rules;
    private int picked;

    TubeView(Context c, float w, float h, String kept, Table table) {
        super(c, w, h);
        this.table = table;
        step = (w - 24) / TubeRules.TUBES;
        tubeW = Math.min(96, step - 28);
        unit = Math.min(92, (h - 150) / TubeRules.LAYERS);
        top = (h - unit * TubeRules.LAYERS - 18) / 2 + 20;
        start(kept);
    }

    /** Begin with the game that was kept, or a new one. */
    void start(String kept) {
        rules = TubeRules.read(kept);
        if (rules == null) rules = TubeRules.random(rnd);
        show();
    }

    String save() {
        return rules.pours == 0 || rules.solved() ? null : rules.text();
    }

    void undo() {
        rules.undo();
        show();
        table.keep();
    }

    private void show() {
        picked = -1;
        table.value(rules.pours);
        table.action(rules.canUndo() && !rules.solved());
        invalidate();
    }

    @Override protected void touch(float x, float y, boolean down) {
        if (!down) return;
        if (rules.solved()) {
            table.newGame();
            return;
        }
        int tube = Math.max(0, Math.min(TubeRules.TUBES - 1, (int) ((x - 12) / step)));
        if (picked >= 0 && rules.pour(picked, tube)) {
            if (rules.solved()) table.record(table.record() + 1);
            show();
            table.keep();
            return;
        }
        picked = tube == picked || rules.count(tube) == 0 ? -1 : tube;
        invalidate();
    }

    @Override protected void draw(Canvas c, Pen pen) {
        float tall = unit * TubeRules.LAYERS + 18;
        for (int i = 0; i < TubeRules.TUBES; i++) {
            float x = 12 + step * i + (step - tubeW) / 2;
            boolean up = i == picked;
            if (up) pen.framed(c, x - 18, top - 44, tubeW + 36, tall + 62, 24, Ui.SELECT_T, Ui.TEXT, 4);
            if (picked >= 0 && rules.canPour(picked, i)) pen.arrow(c, x + tubeW / 2, top - 40, 34, 0, Ui.ACCENT);
            TubeGame.tube(c, pen, rules, i, x, up ? top - 24 : top, tubeW, unit);
        }
        if (rules.solved()) ended(c, R.string.tubes_done, R.string.arcade_again);
    }
}
