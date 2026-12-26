package net.osmand;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Exact touches of one or more fingers, which `adb shell input` cannot make. It is no part of the simulator: the shell
 * runs it from the APK, which need not be installed:
 *
 *   CLASSPATH=/data/local/tmp/sim.apk app_process /system/bin net.osmand.Touch d 0 900 400 m 0 500 400 100 u 0
 *
 * d id x y puts a finger down, m id x y ms moves it there in that time, u id lifts it, w ms waits, and c cancels the
 * touch, as Android does when it takes one over.
 */
public final class Touch {
    private static final List<float[]> FINGERS = new ArrayList<>();
    private static Object input;
    private static Method inject;
    private static long down;

    public static void main(String[] a) throws Exception {
        Class<?> c = Class.forName("android.hardware.input.InputManager");
        input = c.getMethod("getInstance").invoke(null);
        inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        for (int k = 0; k < a.length;) {
            char word = a[k++].charAt(0);
            if (word == 'w') {
                SystemClock.sleep(Long.parseLong(a[k++]));
            } else if (word == 'c') {
                send(MotionEvent.ACTION_CANCEL);
                FINGERS.clear();
            } else if (word == 'd') {
                FINGERS.add(new float[] {Float.parseFloat(a[k++]), Float.parseFloat(a[k++]), Float.parseFloat(a[k++])});
                int at = FINGERS.size() - 1;
                if (at == 0) down = SystemClock.uptimeMillis();
                send(at == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN | at << 8);
            } else if (word == 'u') {
                int at = at(a[k++]);
                send(FINGERS.size() == 1 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP | at << 8);
                FINGERS.remove(at);
            } else if (word == 'm') {
                float[] f = FINGERS.get(at(a[k++]));
                float x = Float.parseFloat(a[k++]), y = Float.parseFloat(a[k++]), x0 = f[1], y0 = f[2];
                long ms = Long.parseLong(a[k++]), start = SystemClock.uptimeMillis(), t;
                do {
                    SystemClock.sleep(8);
                    t = Math.min(ms, SystemClock.uptimeMillis() - start);
                    float part = ms == 0 ? 1 : t / (float) ms;
                    f[1] = x0 + (x - x0) * part;
                    f[2] = y0 + (y - y0) * part;
                    send(MotionEvent.ACTION_MOVE);
                } while (t < ms);
            } else {
                throw new IllegalArgumentException(a[k - 1]);
            }
        }
    }

    private static int at(String id) {
        for (int i = 0; i < FINGERS.size(); i++) if (FINGERS.get(i)[0] == Float.parseFloat(id)) return i;
        throw new IllegalArgumentException("no finger " + id);
    }

    private static void send(int action) throws Exception {
        int n = FINGERS.size();
        MotionEvent.PointerProperties[] ids = new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] places = new MotionEvent.PointerCoords[n];
        for (int i = 0; i < n; i++) {
            ids[i] = new MotionEvent.PointerProperties();
            ids[i].id = (int) FINGERS.get(i)[0];
            ids[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            places[i] = new MotionEvent.PointerCoords();
            places[i].x = FINGERS.get(i)[1];
            places[i].y = FINGERS.get(i)[2];
            places[i].pressure = 1;
            places[i].size = 1;
        }
        MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, n, ids, places, 0, 0, 1, 1, 0, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0);
        if (!(Boolean) inject.invoke(input, e, 0)) throw new IllegalStateException("the touch was not taken");
        if (action < 2) android.util.Log.i("Touch", "finger " + action);
        e.recycle();
    }
}
