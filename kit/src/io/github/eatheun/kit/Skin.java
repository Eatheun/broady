package io.github.eatheun.kit;

import android.util.SparseArray;

/**
 * How one kind of {@link Surface} looks in a {@link Style}: its colours, the light on its top edge or the shade under it,
 * its line and its shadow. A colour of 0 is none.
 */
final class Skin {
    /** The colours of its top and its foot. */
    final int head, foot;
    /** The one colour of all of it while it is pressed, 0 when it does not show that, and when it is not available. */
    int pressed, unavailable;
    /** It looks the same when it is not available: what is on it says so. */
    boolean steady;
    /** What lies along the inside of its top edge: light on what is raised, shade in a groove and on what is pressed. */
    int light, shade, pressedShade;
    /** The line around it, always, when it is not available, and while the keys are on it. */
    int line, unavailableLine, focusLine;
    private float[] shadow = {};
    private int shadowColour;
    private final SparseArray<Shadow> shadows = new SparseArray<>();

    Skin(int head, int foot) {
        this.head = head;
        this.foot = foot;
    }

    /** Give it a shadow of these {@link Shadow} layers. */
    void raise(int lightOnTop, int colour, float... layers) {
        light = lightOnTop;
        shadowColour = colour;
        shadow = layers;
    }

    /** Its shadow around corners of this many pixels, drawn the first time it is asked for, or null for none. */
    Shadow shadow(Style style, int radius) {
        if (shadow.length == 0) return null;
        Shadow s = shadows.get(radius);
        if (s == null) shadows.put(radius, s = new Shadow(style, radius, shadowColour, shadow));
        return s;
    }
}
