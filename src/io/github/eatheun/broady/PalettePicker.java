package io.github.eatheun.broady;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Set;

import io.github.eatheun.broady.ui.Look;
import io.github.eatheun.broady.ui.Sample;
import io.github.eatheun.broady.ui.Stage;

/**
 * The pick of a palette, on the page Colours of Settings: a tile for each, with a picture of Home in its colours, in
 * the layout Home uses. The one in use is marked, and a tap on another puts its colours on every screen at once.
 */
final class PalettePicker extends FrameLayout {
    private static final int IN_A_ROW = 4;
    private static final float GAP = 16;
    /** What the palettes are called, in the order of res/raw/palettes.css; ci/screenshots/screens.sh taps each. */
    private static final int[] TITLES = {R.string.palette_stone, R.string.palette_clay, R.string.palette_honey,
        R.string.palette_fern, R.string.palette_lake, R.string.palette_dusk, R.string.palette_wattle};

    /** What the palette of this name is called in the language of the app. */
    static String title(Context c, String palette) {
        return c.getString(TITLES[new ArrayList<>(Look.palettes(c)).indexOf(palette)]);
    }

    /** All the palettes in a room {@code w} units wide and {@code most} high, which the tiles do not have to fill. */
    PalettePicker(HomeActivity act, float w, float most) {
        super(act);
        // The tiles have shadows around them.
        setClipChildren(false);
        Set<String> all = Look.palettes(act);
        String picked = Look.palettePicked(act);
        int rows = (all.size() + IN_A_ROW - 1) / IN_A_ROW, i = 0;
        float tileW = (w + GAP) / IN_A_ROW - GAP, tileH = Math.min(Sample.tileHeight(tileW), (most + GAP) / rows - GAP);
        for (String palette : all) {
            View tile = Sample.tile(act, act.layoutUsed(), act.mirrors(act.layoutUsed()), Look.palette(act, palette),
                    R.string.settings_colours_title, title(act, palette), palette.equals(picked));
            tile.setOnClickListener(v -> act.changePalette(palette));
            Stage.add(this, tile, i % IN_A_ROW * (tileW + GAP), i / IN_A_ROW * (tileH + GAP), tileW, tileH);
            i++;
        }
    }
}
