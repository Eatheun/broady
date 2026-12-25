package io.github.eatheun.broady.ui;

import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import io.github.eatheun.broady.core.Env;

/**
 * The F13 lint for Home, in a debug build only: walk Home's view tree each time it is laid out and fail, in the log,
 * on any clickable view under {@link CarSizes#MIN_TARGET} units in either dimension, or any text under
 * {@link CarSizes#MIN_TEXT} units, each judged at the pixels Broady draws that many units with ({@link CarSizes}).
 * {@code ci/screenshots.sh} asserts the pass line on Home, so a regression stops the run. A release build has a class
 * of this name that does nothing, made by build.sh.
 *
 * <p>Anything not visible is skipped, so the pass line names what was judged: the spoken description of each clickable
 * view and each text. A card that comes up later, as the turn card does when navigation starts, lays Home out again
 * and is judged then.
 */
public final class HomeSizeCheck {
    private static final String TAG = "Broady";

    private HomeSizeCheck() { }

    /** Judge {@code home} each time it is laid out, and log whether it meets the car-size defaults. */
    public static void watch(View home) {
        home.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> check(v));
    }

    private static void check(View home) {
        List<String> judged = new ArrayList<String>(), bad = new ArrayList<String>();
        walk(home, judged, bad);
        if (bad.isEmpty()) Log.i(TAG, "Home size check OK: " + TextUtils.join(" | ", judged).replace('\n', ' '));
        else Log.w(TAG, "Home size check failed: " + bad.get(0) + (bad.size() > 1 ? " (and " + (bad.size() - 1)
                + " more)" : ""));
    }

    private static void walk(View v, List<String> judged, List<String> bad) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v.isClickable()) {
            CharSequence spoken = v.getContentDescription();
            judged.add(spoken != null ? spoken.toString() : v.getClass().getSimpleName());
            if (!CarSizes.targetOk(v.getWidth(), v.getHeight(), Env.s)) {
                bad.add("clickable " + v.getClass().getSimpleName() + " is " + v.getWidth() + "x" + v.getHeight()
                        + " px, under " + CarSizes.minTargetPx(Env.s) + " px (" + (int) CarSizes.MIN_TARGET + " units)");
            }
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            judged.add(t.getText().toString());
            if (!CarSizes.textOk(t.getTextSize(), Env.s)) {
                bad.add("text \"" + t.getText() + "\" is " + t.getTextSize() + " px, under " + CarSizes.minTextPx(Env.s)
                        + " px (" + (int) CarSizes.MIN_TEXT + " units)");
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), judged, bad);
        }
    }
}
