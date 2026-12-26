import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Exact multi-finger gestures, run by app_process. Words: d id x y | m id x y ms | u id | w ms | c (cancel all).
 * m moves the finger there in steps of about 8 ms. Every event is injected without waiting for the app.
 */
public final class Touch {
    static final class F { int id; float x, y; F(int i, float a, float b) { id = i; x = a; y = b; } }
    static final List<F> fs = new ArrayList<>();
    static Object im; static Method inject; static long down;

    static void send(int action) throws Exception {
        MotionEvent.PointerProperties[] pp = new MotionEvent.PointerProperties[fs.size()];
        MotionEvent.PointerCoords[] pc = new MotionEvent.PointerCoords[fs.size()];
        for (int i = 0; i < pp.length; i++) {
            pp[i] = new MotionEvent.PointerProperties(); pp[i].id = fs.get(i).id; pp[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            pc[i] = new MotionEvent.PointerCoords(); pc[i].x = fs.get(i).x; pc[i].y = fs.get(i).y; pc[i].pressure = 1; pc[i].size = 1;
        }
        MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, pp.length, pp, pc, 0, 0, 1, 1, 0, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0);
        inject.invoke(im, e, 0);
        if (action != MotionEvent.ACTION_MOVE) android.util.Log.i("SWEEP", "finger " + action + " at " + fs.get(0).x + "," + fs.get(0).y);
        e.recycle();
    }
    static int at(int id) { for (int i = 0; i < fs.size(); i++) if (fs.get(i).id == id) return i; return -1; }

    public static void main(String[] a) throws Exception {
        Class<?> c = Class.forName("android.hardware.input.InputManager");
        im = c.getMethod("getInstance").invoke(null);
        inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        System.out.println("start " + SystemClock.uptimeMillis());
        for (int k = 0; k < a.length;) {
            String w = a[k++];
            if (w.equals("d")) {
                fs.add(new F(Integer.parseInt(a[k++]), Float.parseFloat(a[k++]), Float.parseFloat(a[k++])));
                int i = fs.size() - 1;
                if (i == 0) down = SystemClock.uptimeMillis();
                send(i == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN | i << 8);
            } else if (w.equals("m")) {
                F f = fs.get(at(Integer.parseInt(a[k++])));
                float x = Float.parseFloat(a[k++]), y = Float.parseFloat(a[k++]), x0 = f.x, y0 = f.y;
                long ms = Long.parseLong(a[k++]), t0 = SystemClock.uptimeMillis(), t;
                do {
                    SystemClock.sleep(8);
                    t = Math.min(ms, SystemClock.uptimeMillis() - t0);
                    float p = ms == 0 ? 1 : t / (float) ms;
                    f.x = x0 + (x - x0) * p; f.y = y0 + (y - y0) * p;
                    send(MotionEvent.ACTION_MOVE);
                } while (t < ms);
            } else if (w.equals("u")) {
                int i = at(Integer.parseInt(a[k++]));
                send(fs.size() == 1 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP | i << 8);
                fs.remove(i);
            } else if (w.equals("w")) {
                SystemClock.sleep(Long.parseLong(a[k++]));
            } else if (w.equals("c")) {
                send(MotionEvent.ACTION_CANCEL); fs.clear();
            } else throw new IllegalArgumentException(w);
        }
        System.out.println("end " + SystemClock.uptimeMillis());
    }
}
