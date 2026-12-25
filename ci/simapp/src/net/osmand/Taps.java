package net.osmand;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;

import java.lang.reflect.Method;

/**
 * A double tap on the emulator: {@code Taps <x> <y> <ms between the taps>}. Each {@code adb shell input tap} takes some
 * hundred milliseconds to start, too long for one, so ci/screenshots/touch.sh runs this with app_process.
 */
public final class Taps {
    private Taps() { }

    public static void main(String[] a) throws Exception {
        float x = Float.parseFloat(a[0]), y = Float.parseFloat(a[1]);
        Class<?> c = Class.forName("android.hardware.input.InputManager");
        Object input = c.getMethod("getInstance").invoke(null);
        Method inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        for (int tap = 0; tap < 2; tap++) {
            if (tap > 0) SystemClock.sleep(Long.parseLong(a[2]));
            long down = SystemClock.uptimeMillis();
            for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
                if (action == MotionEvent.ACTION_UP) SystemClock.sleep(30);
                MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0);
                e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                // 0: without waiting for the app, so the second tap comes on time whatever the first one does.
                if (!(Boolean) inject.invoke(input, e, 0)) throw new IllegalStateException("a tap was not taken");
            }
        }
    }
}
