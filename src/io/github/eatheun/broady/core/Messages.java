package io.github.eatheun.broady.core;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

import io.github.eatheun.kit.Message;
import io.github.eatheun.kit.Style;

/** The short messages over whatever screen is up, in the look the screens have. On the main thread only. */
public final class Messages {
    private static Style style;
    /** Said before there was a look: a custom card that does not read is found while Broady still starts. */
    private static final List<Runnable> early = new ArrayList<>();

    private Messages() { }

    /** The look from now on; {@code Theme} sets it before it builds a screen. */
    public static void style(Style s) {
        style = s;
        for (Runnable r : early) r.run();
        early.clear();
    }

    public static void say(Context c, String text) {
        whenReady(() -> new Message(c, style, text).show());
    }

    /** The same, this many pixels above the foot of the window. */
    public static void sayAbove(Context c, String text, int pixels) {
        whenReady(() -> new Message(c, style, text).above(pixels).show());
    }

    /** For a text that takes longer to read. */
    public static void sayLonger(Context c, String text) {
        whenReady(() -> new Message(c, style, text).longer().show());
    }

    private static void whenReady(Runnable r) {
        if (style == null) early.add(r);
        else r.run();
    }
}
