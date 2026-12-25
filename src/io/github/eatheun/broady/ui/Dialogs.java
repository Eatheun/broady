package io.github.eatheun.broady.ui;

import android.app.Dialog;
import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.Window;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.List;

/**
 * The dialogs open over the activity's window. Every dialog goes up through {@link #show}, so the Home key and a screen
 * that is built again, in another theme or language, can close them ({@link #close}).
 *
 * <p>It also keeps the second tap of a double tap from landing on what the first one opened, a dialog or a page of
 * Settings ({@link TouchPause}): for that moment a new dialog lets touches through to the window, which ignores them.
 */
public final class Dialogs {
    /** The activity, which is the context of every view that opens a dialog. */
    public interface Owner {
        public Dialogs dialogs();
    }

    private final List<Dialog> open = new ArrayList<>();
    private final TouchPause pause = new TouchPause();

    /** Show {@code d} over the activity {@code c}, and return it. */
    public static <T extends Dialog> T show(Context c, T d) {
        ((Owner) c).dialogs().show(d);
        return d;
    }

    private void show(Dialog d) {
        prune();
        Window w = d.getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        d.show();
        open.add(d);
        pause();
        w.getDecorView().postDelayed(() -> w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE), TouchPause.MS);
    }

    /** Close every dialog, without taking that as an answer. */
    public void close() {
        List<Dialog> all = new ArrayList<>(open);
        open.clear();
        for (Dialog d : all) d.dismiss();
    }

    /** Something new came up under the finger. */
    public void pause() {
        pause.start(SystemClock.uptimeMillis());
    }

    /** Whether the activity's window must ignore this touch. */
    public boolean ignores(MotionEvent e) {
        prune();
        return pause.ignores(e.getActionMasked() == MotionEvent.ACTION_DOWN, e.getEventTime(), !open.isEmpty());
    }

    private void prune() {
        open.removeIf(d -> !d.isShowing());
    }
}
