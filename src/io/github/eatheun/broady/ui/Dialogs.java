package io.github.eatheun.broady.ui;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.BaseAdapter;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import io.github.eatheun.broady.core.Env;

/**
 * The dialogs open over the activity's window. Every dialog goes up through {@link #show}, so the Home key and a screen
 * that is built again, in another theme or language, can close them ({@link #close}).
 *
 * <p>It also keeps the second tap of a double tap from landing on what the first one brought up: a dialog, a screen laid
 * out again, a page of Settings, a game, or what was under a dialog or the first-run card that closed. For that moment
 * the activity's window and every open dialog ignore the touches that start ({@link TouchPause}).
 */
public final class Dialogs {
    /** The activity, which is the context of every view that opens a dialog. */
    public interface Owner {
        public Dialogs dialogs();
    }

    /** The last one is on top. */
    private final List<Dialog> open = new ArrayList<>();
    private final TouchPause pause = new TouchPause();
    private final TouchPause.Touches activity = pause.new Touches();

    /** Show {@code d} over the activity {@code c}, and return it. */
    public static <T extends Dialog> T show(Context c, T d) {
        ((Owner) c).dialogs().show(d);
        return d;
    }

    /** The dialog's window tells of its touches and of its end, so the dialog keeps a dismiss listener of its own. */
    private void show(Dialog d) {
        prune();
        Window w = d.getWindow();
        Window.Callback own = w.getCallback();
        TouchPause.Touches touches = pause.new Touches();
        w.setCallback((Window.Callback) Proxy.newProxyInstance(Dialogs.class.getClassLoader(),
                new Class<?>[] {Window.Callback.class}, (proxy, method, args) -> {
                    String name = method.getName();
                    if (name.equals("dispatchTouchEvent") && ignores((MotionEvent) args[0], touches, d)) return true;
                    if (name.equals("onDetachedFromWindow")) pause();
                    return method.invoke(own, args);
                }));
        d.show();
        ListView list = d instanceof AlertDialog ? ((AlertDialog) d).getListView() : null;
        if (list != null) enlarge(list);
        open.add(d);
        pause();
    }

    /**
     * Give the rows of an Android list the size of Broady's own: 24-unit text and 76 units of height. Their own adapter
     * still makes them, so their look stays the theme's. It must be done before the list is laid out, or the dialog is as
     * high as the small rows.
     */
    private static void enlarge(ListView list) {
        ListAdapter rows = list.getAdapter();
        int picked = list.getCheckedItemPosition();
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() {
                return rows.getCount();
            }

            @Override public Object getItem(int i) {
                return rows.getItem(i);
            }

            @Override public long getItemId(int i) {
                return rows.getItemId(i);
            }

            @Override public View getView(int i, View old, ViewGroup parent) {
                View v = rows.getView(i, old, parent);
                if (v instanceof TextView) {
                    ((TextView) v).setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pxf(24) * Ui.fontScale);
                    ((TextView) v).setMinHeight(Env.px(76));
                }
                return v;
            }
        });
        // A new adapter forgets the pick of a single choice list. A list of ticks sets its own as its rows are made.
        if (picked < 0) return;
        list.setItemChecked(picked, true);
        list.setSelection(picked);
    }

    /** Close every dialog, without taking that as an answer. */
    public void close() {
        List<Dialog> all = new ArrayList<>(open);
        open.clear();
        for (Dialog d : all) d.dismiss();
    }

    /** Something else came under the finger. */
    public void pause() {
        pause.start(SystemClock.uptimeMillis());
    }

    /** Whether the activity's window must ignore this touch. */
    public boolean ignores(MotionEvent e) {
        return ignores(e, activity, null);
    }

    /** Whether the window of {@code d}, or the activity's for null, must ignore this touch. */
    private boolean ignores(MotionEvent e, TouchPause.Touches touches, Dialog d) {
        prune();
        Dialog top = open.isEmpty() ? null : open.get(open.size() - 1);
        return touches.ignores(e.getActionMasked() == MotionEvent.ACTION_DOWN, e.getEventTime(), d != top);
    }

    private void prune() {
        open.removeIf(d -> !d.isShowing());
    }
}
