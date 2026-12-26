package net.osmand;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;

import java.lang.reflect.Method;

/**
 * Touches with exact timing, faster than adb's own: run with app_process as root.
 * tap x y times gapMs holdMs, or drag x1 y1 x2 y2 ms holdMs.
 */
public final class Touch {
    private static Object im;
    private static Method inject;

    private static void send(int action, long down, float x, float y) throws Exception {
        MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        inject.invoke(im, e, 0);
        e.recycle();
    }

    public static void main(String[] a) throws Exception {
        Class<?> c = Class.forName("android.hardware.input.InputManager");
        im = c.getMethod("getInstance").invoke(null);
        inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        float x = Float.parseFloat(a[1]), y = Float.parseFloat(a[2]);
        if ("tap".equals(a[0])) {
            int times = Integer.parseInt(a[3]);
            for (int k = 0; k < times; k++) {
                long d = SystemClock.uptimeMillis();
                send(MotionEvent.ACTION_DOWN, d, x, y);
                SystemClock.sleep(Integer.parseInt(a[5]));
                send(MotionEvent.ACTION_UP, d, x, y);
                SystemClock.sleep(Integer.parseInt(a[4]));
            }
        } else {
            float x2 = Float.parseFloat(a[3]), y2 = Float.parseFloat(a[4]);
            int ms = Integer.parseInt(a[5]), steps = Math.max(1, ms / 16);
            long d = SystemClock.uptimeMillis();
            send(MotionEvent.ACTION_DOWN, d, x, y);
            for (int k = 1; k <= steps; k++) {
                SystemClock.sleep(16);
                send(MotionEvent.ACTION_MOVE, d, x + (x2 - x) * k / steps, y + (y2 - y) * k / steps);
            }
            SystemClock.sleep(Integer.parseInt(a[6]));
            send(MotionEvent.ACTION_UP, d, x2, y2);
        }
    }
}
