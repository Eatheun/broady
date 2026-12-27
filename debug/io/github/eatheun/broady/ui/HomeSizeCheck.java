package io.github.eatheun.broady.ui;

import android.text.Layout;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.kit.Level;

/**
 * The F13 lint for Home, in a debug build only: walk Home's view tree each time it is laid out and fail, in the log,
 * on any clickable view under {@link CarSizes#MIN_TARGET} units in either dimension, or any text under
 * {@link CarSizes#MIN_TEXT} units, each judged at the pixels Broady draws that many units with ({@link CarSizes}),
 * or on a level that would draw all of the screen again each time it changes, as its parent does not clip it.
 * {@code ci/screenshots.sh} asserts the pass line on Home, so a regression stops the run. A release build has a class
 * of this name that does nothing, made by build.sh.
 *
 * <p>Anything not visible is skipped, so the pass line names what was judged: the spoken description of each clickable
 * view and each text. A card that comes up later, as the turn card does when navigation starts, lays Home out again
 * and is judged then.
 *
 * <p>Each time it also names the texts under {@link CarSizes#MIN_DRIVING} units, the texts of which part is left
 * out and the ones drawn past their box, so {@code ci/screenshots.sh} can check that none of what is read while driving
 * is among them. And once a second it looks whether a text on Home changed while nobody could see it, and logs it if so.
 */
public final class HomeSizeCheck {
    private static final String TAG = "Broady";

    private HomeSizeCheck() { }

    /** Judge {@code home} each time it is laid out, and log whether it meets the car-size defaults. */
    public static void watch(View home) {
        home.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> check(v));
        home.postDelayed(new Runnable() {
            private String unseen;

            @Override public void run() {
                if (!home.isAttachedToWindow()) return;
                String now = home.isShown() && home.getWindowVisibility() == View.VISIBLE ? null : texts(home);
                if (now != null && unseen != null && !now.equals(unseen)) {
                    Log.w(TAG, "Home changed a text that nobody can see: " + now);
                }
                unseen = now;
                home.postDelayed(this, 1000);
            }
        }, 1000);
    }

    /** Every text on Home, shown or not. */
    private static String texts(View v) {
        if (v instanceof TextView) return ((TextView) v).getText() + " | ";
        StringBuilder all = new StringBuilder();
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) all.append(texts(g.getChildAt(i)));
        }
        return all.toString().replace('\n', ' ');
    }

    /** How {@code t} shows its text: {part of it is left out, a line or its view reaches past its box}. */
    private static boolean[] cut(TextView t) {
        Layout l = t.getLayout();
        if (l == null || t.length() == 0) return new boolean[2];
        int last = Math.min(l.getLineCount(), t.getMaxLines()) - 1;
        View in = (View) t.getParent();
        return new boolean[] {l.getEllipsisCount(last) > 0, l.getLineBottom(last) > t.getHeight() || t.getLeft() < 0
                || t.getTop() < 0 || t.getRight() > in.getWidth() || t.getBottom() > in.getHeight()};
    }

    private static void name(String what, List<String> texts) {
        Log.i(TAG, "Home texts " + what + ": | " + TextUtils.join(" | ", texts).replace('\n', ' ') + " |");
    }

    private static void check(View home) {
        List<String> judged = new ArrayList<String>(), bad = new ArrayList<String>();
        List<String> small = new ArrayList<String>(), cut = new ArrayList<String>(),
                past = new ArrayList<String>();
        walk(home, judged, bad, small, cut, past);
        name("under " + (int) CarSizes.MIN_DRIVING + " units", small);
        name("cut", cut);
        name("past their box", past);
        if (bad.isEmpty()) Log.i(TAG, "Home size check OK: " + TextUtils.join(" | ", judged).replace('\n', ' '));
        else Log.w(TAG, "Home size check failed: " + bad.get(0) + (bad.size() > 1 ? " (and " + (bad.size() - 1)
                + " more)" : ""));
    }

    private static void walk(View v, List<String> judged, List<String> bad, List<String> small, List<String> cut,
            List<String> past) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v.isClickable()) {
            CharSequence spoken = v.getContentDescription();
            judged.add(spoken != null ? spoken.toString() : v.getClass().getSimpleName());
            if (!CarSizes.targetOk(v.getWidth(), v.getHeight(), Env.s)) {
                bad.add("clickable " + v.getClass().getSimpleName() + " is " + v.getWidth() + "x" + v.getHeight()
                        + " px, under " + CarSizes.minTargetPx(Env.s) + " px (" + (int) CarSizes.MIN_TARGET + " units)");
            }
        }
        if (v instanceof Level && !((ViewGroup) v.getParent()).getClipChildren()) {
            bad.add("a level is in a parent that does not clip it, so each change draws all of the screen again");
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            judged.add(t.getText().toString());
            if (t.getTextSize() < CarSizes.MIN_DRIVING * Env.s) small.add(t.getText().toString());
            boolean[] is = cut(t);
            if (is[0]) cut.add(t.getText().toString());
            if (is[1]) past.add(t.getText().toString());
            if (!CarSizes.textOk(t.getTextSize(), Env.s)) {
                bad.add("text \"" + t.getText() + "\" is " + t.getTextSize() + " px, under " + CarSizes.minTextPx(Env.s)
                        + " px (" + (int) CarSizes.MIN_TEXT + " units)");
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), judged, bad, small, cut, past);
        }
    }
}
