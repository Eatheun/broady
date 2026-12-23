package io.github.eatheun.broady.ui;

import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import io.github.eatheun.broady.core.Env;

/**
 * The F13 lint for Home: walk Home's view tree after it is laid out and fail, in the log, on any clickable
 * view under {@link CarSizes#MIN_TARGET} units in either dimension, or any text under {@link CarSizes#MIN_TEXT}
 * units. CI's screenshot job asserts the pass line on Home, so a regression stops the run.
 *
 * <p>Only what Broady draws is judged. A custom card is a page the owner wrote, not Broady text, so its subtree
 * is skipped, as is anything not visible. The check reads laid-out sizes ({@code getWidth}), so it runs once,
 * after the first layout, on a Home that has been built.
 */
public final class HomeSizeCheck {
    private static final String TAG = "Broady";

    private HomeSizeCheck() { }

    /** Walk {@code home} and log whether it meets the car-size defaults. */
    public static void check(View home) {
        java.util.List<String> bad = new java.util.ArrayList<String>();
        walk(home, bad);
        if (bad.isEmpty()) Log.i(TAG, "Home size check OK");
        else Log.w(TAG, "Home size check failed: " + bad.get(0) + (bad.size() > 1 ? " (and " + (bad.size() - 1)
                + " more)" : ""));
    }

    private static void walk(View v, java.util.List<String> bad) {
        if (v.getVisibility() != View.VISIBLE) return;
        // A custom card's page is the owner's, not Broady's text or targets.
        if (v.getClass().getName().endsWith("CustomCard")) return;
        if (v.isClickable() && !CarSizes.targetOk(v.getWidth(), v.getHeight(), Env.s)) {
            bad.add("clickable " + v.getClass().getSimpleName() + " is " + Math.round(CarSizes.units(v.getWidth(), Env.s))
                    + "x" + Math.round(CarSizes.units(v.getHeight(), Env.s)) + " units, under " + (int) CarSizes.MIN_TARGET);
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            if (!CarSizes.textOk(t.getTextSize(), Env.s)) {
                bad.add("text " + (t.getText() == null || t.getText().length() == 0 ? "" : "\"" + t.getText() + "\" ")
                        + "is " + Math.round(CarSizes.units(t.getTextSize(), Env.s)) + " units, under "
                        + (int) CarSizes.MIN_TEXT);
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), bad);
        }
    }
}
