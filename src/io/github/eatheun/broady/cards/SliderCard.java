package io.github.eatheun.broady.cards;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.Ui;
import io.github.eatheun.broady.units.VolumeSteps;

/** The Volume and Brightness slider card. Its value follows changes made elsewhere (physical buttons, the system). */
public final class SliderCard extends FrameLayout {
    /** The 0..1 value source the slider controls. */
    public interface Source {
        public float get();

        public void set(float v);

        public void release();

        public void watch(Runnable changed);

        public void unwatch();
    }

    private final Source src;
    private final Slider slider;
    private final TextView pct;
    private final Runnable changed = this::pull;

    public SliderCard(Context c, int icon, String label, Source source) {
        super(c);
        src = source;
        setBackground(Ui.card());
        Ui.add(this, Ui.icon(c, icon, Ui.TEXT), 20, 25, 36, 36);
        TextView l = Ui.add(this, Ui.text(c, 16, Ui.medium, Ui.TEXT), 72, 14, 200, 22);
        l.setText(label);
        // A 48 dp tall touch target; the track is drawn at the same place as a 36 dp slider would be.
        slider = Ui.add(this, new Slider(c), 64, 32, 205, 48);
        // Spoken name and a proper adjustable role, so a screen reader can hear and move it.
        slider.setContentDescription(label);
        slider.setFocusable(true);
        pct = Ui.add(this, Ui.text(c, 17, Ui.medium, Ui.TEXT), 273, 40, 56, 32);
        pct.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        slider.listener = new Slider.Listener() {
            @Override public void onChange(float v) {
                src.set(v);
                pct.setText(Math.round(v * 100) + "%");
            }

            @Override public void onRelease() {
                src.release();
            }
        };
        pull();
    }

    private void pull() {
        if (slider.dragging) return;
        float v = Math.max(0f, Math.min(1f, src.get()));
        slider.set(v);
        pct.setText(Math.round(v * 100) + "%");
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        src.watch(changed);
        pull();
    }

    @Override protected void onDetachedFromWindow() {
        src.unwatch();
        super.onDetachedFromWindow();
    }

    /** The real volume on an NWD head unit: the knob value the MCU stores (an ordinary app can only read it). */
    public static final String MCU_VOLUME = "mcu_system_volume";

    /**
     * Volume. On ordinary Android: the media volume (STREAM_MUSIC) is set directly. On an NWD head unit the Android
     * volume is locked at maximum and the real volume is in the MCU ({@link #MCU_VOLUME}), so the slider imitates the
     * knob; its stepping rules are in {@link VolumeSteps}.
     */
    public static SliderCard volume(final Context c) {
        final AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        final ContentResolver cr = c.getContentResolver();
        final SharedPreferences prefs = c.getSharedPreferences("volume", Context.MODE_PRIVATE);
        final Handler h = new Handler(Looper.getMainLooper());
        final int st = AudioManager.STREAM_MUSIC;
        return new SliderCard(c, R.drawable.ic_volume, c.getString(R.string.volume), new Source() {
            private BroadcastReceiver rx;
            private ContentObserver obs;
            private Runnable onChange;
            private boolean warned;

            private final VolumeSteps steps = new VolumeSteps();
            private final Runnable step = this::step;

            private int mcu() {
                return Settings.System.getInt(cr, MCU_VOLUME, -1);
            }

            private int mcuMax() {
                return VolumeSteps.mcuMax(prefs.getInt("max", VolumeSteps.DEFAULT_MAX), mcu());
            }

            @Override public float get() {
                int v = mcu();
                if (v >= 0) return v / (float) mcuMax();
                int max = am.getStreamMaxVolume(st);
                return max <= 0 ? 0 : am.getStreamVolume(st) / (float) max;
            }

            @Override public void set(float v) {
                if (mcu() < 0) {
                    int idx = Math.round(v * am.getStreamMaxVolume(st));
                    if (idx != am.getStreamVolume(st)) am.setStreamVolume(st, idx, 0);
                    return;
                }
                steps.setTarget(Math.round(v * mcuMax()));
                if (!steps.waiting()) {
                    h.removeCallbacks(step);
                    h.post(step);
                }
            }

            /** One step: check the result of the previous step, then send the next step towards the target. */
            private void step() {
                int cur = mcu();
                steps.step(cur, prefs.getInt("via", VolumeSteps.VIA_UNKNOWN));
                if (steps.rememberVia != VolumeSteps.VIA_UNKNOWN) {
                    prefs.edit().putInt("via", steps.rememberVia).apply();
                }
                if (steps.learnMax >= 0) prefs.edit().putInt("max", steps.learnMax).apply();
                if (steps.action == VolumeSteps.Action.GIVE_UP) {
                    warn();
                    // Put the slider back to the real volume.
                    if (onChange != null) onChange.run();
                } else if (steps.action == VolumeSteps.Action.SEND) {
                    if (steps.via == VolumeSteps.VIA_KEY) {
                        int code = steps.up ? KeyEvent.KEYCODE_VOLUME_UP : KeyEvent.KEYCODE_VOLUME_DOWN;
                        long now = SystemClock.uptimeMillis();
                        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0));
                        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0));
                    } else {
                        am.adjustStreamVolume(st, steps.up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
                    }
                    // The MCU needs a moment to update its value; wait before checking the result.
                    h.postDelayed(step, 250);
                }
            }

            private void warn() {
                if (warned) return;
                warned = true;
                Toast.makeText(c, c.getString(R.string.toast_volume_mcu),
                        Toast.LENGTH_LONG).show();
            }

            @Override public void release() { }

            @Override public void watch(final Runnable changed) {
                onChange = changed;
                rx = new BroadcastReceiver() {
                    @Override public void onReceive(Context ctx, Intent i) {
                        changed.run();
                    }
                };
                // A hidden but widely used broadcast; sent every time the volume changes, including from the steering wheel buttons.
                IntentFilter f = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
                f.addAction("com.nwd.action.VOLUME_CHANGED");
                c.registerReceiver(rx, f);
                // The NWD knob: the MCU value changes without an Android volume broadcast.
                obs = new ContentObserver(h) {
                    @Override public void onChange(boolean self) {
                        changed.run();
                    }
                };
                cr.registerContentObserver(Settings.System.getUriFor(MCU_VOLUME), false, obs);
            }

            @Override public void unwatch() {
                if (rx != null) c.unregisterReceiver(rx);
                if (obs != null) cr.unregisterContentObserver(obs);
                rx = null;
                obs = null;
                h.removeCallbacks(step);
                steps.reset();
            }
        });
    }

    /**
     * System brightness needs the "Modify system settings" permission (./build.sh install grants it over ADB). Without
     * it the slider still works, but only for the home window, and the user is pointed to its permission screen once.
     */
    public static SliderCard brightness(final Activity a) {
        final ContentResolver cr = a.getContentResolver();
        return new SliderCard(a, R.drawable.ic_brightness, a.getString(R.string.brightness), new Source() {
            private ContentObserver obs;
            private boolean asked;

            @Override public float get() {
                return Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f;
            }

            @Override public void set(float v) {
                int val = Math.max(5, Math.round(v * 255));
                if (Settings.System.canWrite(a)) {
                    try {
                        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE,
                                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, val);
                    } catch (RuntimeException ignored) { }
                    window(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE);
                } else {
                    window(val / 255f);
                }
            }

            private void window(float b) {
                WindowManager.LayoutParams lp = a.getWindow().getAttributes();
                if (lp.screenBrightness == b) return;
                lp.screenBrightness = b;
                a.getWindow().setAttributes(lp);
            }

            @Override public void release() {
                if (Settings.System.canWrite(a) || asked) return;
                asked = true;
                Toast.makeText(a, a.getString(R.string.toast_brightness_perm),
                        Toast.LENGTH_LONG).show();
                Ui.start(a, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + a.getPackageName())));
            }

            @Override public void watch(final Runnable changed) {
                obs = new ContentObserver(new Handler(Looper.getMainLooper())) {
                    @Override public void onChange(boolean self) {
                        changed.run();
                    }
                };
                cr.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, obs);
            }

            @Override public void unwatch() {
                if (obs != null) cr.unregisterContentObserver(obs);
                obs = null;
            }
        });
    }

    /** The slider: a grey track, a gradient blue fill, a white knob. */
    public static final class Slider extends View {
        public interface Listener {
            public void onChange(float v);

            public void onRelease();
        }

        /** One screen reader step: a twentieth of the track, like the Android slider. */
        private static final float STEP = 0.05f;

        public Listener listener;
        public boolean dragging;
        private float value;
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Slider(Context c) {
            super(c);
            track.setColor(Ui.TRACK);
            knob.setColor(Ui.WHITE);
            ring.setColor(Ui.contrast ? 0xFF000000 : 0x24000000);
        }

        public void set(float v) {
            if (dragging || v == value) return;
            show(v);
        }

        private int percent() {
            return Math.round(value * 100);
        }

        /** Draw a new value, and tell a screen reader when the percent it speaks has changed. */
        private void show(float v) {
            int before = percent();
            value = v;
            invalidate();
            if (percent() != before) sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
        }

        /** A value chosen on the slider itself, by touch or through a screen reader. */
        private boolean choose(float v) {
            v = Math.max(0f, Math.min(1f, v));
            if (v == value) return false;
            show(v);
            if (listener != null) listener.onChange(v);
            return true;
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            fill.setShader(new LinearGradient(0, 0, w, 0, Ui.ACCENT_LIGHT, Ui.ACCENT, Shader.TileMode.CLAMP));
        }

        private float radius() {
            return Ui.pxf(13);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), cy = getHeight() / 2f, r = radius(), th = Ui.pxf(8);
            float x0 = r, x1 = w - r, x = x0 + (x1 - x0) * value;
            if (Ui.layoutRtl) c.scale(-1, 1, w / 2f, 0);
            c.drawRoundRect(x0, cy - th / 2, x1, cy + th / 2, th / 2, th / 2, track);
            c.drawRoundRect(x0, cy - th / 2, Math.max(x0 + th, x), cy + th / 2, th / 2, th / 2, fill);
            c.drawCircle(x, cy + Ui.pxf(1), r + Ui.pxf(1.5f), ring);
            c.drawCircle(x, cy, r, knob);
        }

        /** A screen reader announces this class as a slider. */
        @Override public CharSequence getAccessibilityClassName() {
            return SeekBar.class.getName();
        }

        /** The value is 0..100, like the visible percent. */
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(
                    AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, 0f, 100f, percent()));
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
            if (value < 1f) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            if (value > 0f) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }

        @Override public void onInitializeAccessibilityEvent(AccessibilityEvent e) {
            super.onInitializeAccessibilityEvent(e);
            e.setItemCount(100);
            e.setCurrentItemIndex(percent());
        }

        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            float v;
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) {
                v = value + STEP;
            } else if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
                v = value - STEP;
            } else if (action == android.R.id.accessibilityActionSetProgress && args != null) {
                v = args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value * 100) / 100f;
            } else {
                return super.performAccessibilityAction(action, args);
            }
            if (!choose(v)) return false;
            if (listener != null) listener.onRelease();
            return true;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    dragging = true;
                    update(e.getX());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    update(e.getX());
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    if (listener != null) listener.onRelease();
                    return true;
                default:
                    return super.onTouchEvent(e);
            }
        }

        private void update(float x) {
            if (Ui.layoutRtl) x = getWidth() - x;
            float r = radius();
            choose((x - r) / Math.max(1f, getWidth() - 2 * r));
        }
    }
}
