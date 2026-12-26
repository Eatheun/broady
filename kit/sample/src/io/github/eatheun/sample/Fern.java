package io.github.eatheun.sample;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

/** The colours of the sample. The kit asks for each by its name, so an app can keep them wherever it likes. */
final class Fern {
    private static final String[] DAY = {
        "ground", "#DCE5DA", "card", "#F6FAF5", "card-2", "#EFF5ED", "raised", "#FDFFFC", "raised-2", "#E8F0E6",
        "press", "#D8E3D5", "well", "#D3DFD0", "well-2", "#DDE7DA", "ink", "#17251A", "ink-2", "#465A49",
        "off", "#80907F", "accent", "#1F6B3A", "accent-1", "#2A7F48", "accent-2", "#175A2F", "on-accent", "#FBFFFB",
        "soft", "#CFE5D2", "shadow", "#1B3A22"};
    private static final String[] NIGHT = {
        "ground", "#0B120D", "card", "#233027", "card-2", "#1D2920", "raised", "#3D4F42", "raised-2", "#314137",
        "press", "#18221B", "well", "#101812", "well-2", "#162019", "ink", "#EAF3EB", "ink-2", "#B2C4B4",
        "off", "#7D907F", "accent", "#8FD8A2", "accent-1", "#A2E6B4", "accent-2", "#7CCB91", "on-accent", "#08200F",
        "soft", "#2F4B37", "shadow", "#000000"};

    private Fern() { }

    static ToIntFunction<String> colours(boolean night) {
        Map<String, Integer> all = new HashMap<>();
        String[] list = night ? NIGHT : DAY;
        for (int i = 0; i < list.length; i += 2) all.put(list[i], android.graphics.Color.parseColor(list[i + 1]));
        return all::get;
    }
}
