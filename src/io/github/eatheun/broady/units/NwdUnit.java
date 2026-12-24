package io.github.eatheun.broady.units;

import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.Toast;

import io.github.eatheun.broady.HomeActivity;
import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.LevelSteps;
import io.github.eatheun.broady.cards.SliderCard;
import io.github.eatheun.broady.core.Prefs;
import io.github.eatheun.broady.ui.Ui;

/**
 * Everything specific to the NWD K2401 firmware. It picks the home screen from the {@link #NWD_PROP} property, which
 * only a shell can change, and it locks the Android volume at maximum while its setting service keeps the real one, so
 * the slider asks that service for a level. Everything else is what {@link GenericUnit} does.
 */
public final class NwdUnit extends GenericUnit {
    /** The property the firmware reads to pick the launcher at boot; changing it needs the unit's own ADB. */
    public static final String NWD_PROP = "persist.nwd.launcher.default";
    /** The firmware's own property, "true" when it starts the launcher {@link #NWD_PROP} names. */
    public static final String START_BY_FW_PROP = "ro.nwd.start.launcher.by.fw";
    /** The real volume on this unit, as the firmware stores it: an ordinary app reads it here, and asks for another
     *  with {@link #REQUEST_VOLUME}. */
    public static final String MCU_VOLUME = "mcu_system_volume";
    /** Asks the firmware's setting service for a volume level, as the stock system bar slider does. */
    private static final String REQUEST_VOLUME = "com.nwd.action.ACTION_REQUEST_SET_SYSTEM_VOLUME";
    /** How long the message about a call stays up, about a long Toast. */
    private static final long CALL_WARN_MS = 4000;
    private static final String GOLDENDASH = "com.goldendash.launcher";
    static final String STOCK_HOME = "com.android.launcher";

    /** Whether the firmware property marked this unit; the home methods use the property only when it did. */
    private boolean byProperty;
    /** Which of the two things detection found, as a string resource, for the unit report. */
    private int whyRes = R.string.report_why_generic;

    @Override public String name() {
        return "NWD K2401";
    }

    /**
     * The firmware property says so, or the firmware stores the MCU volume: a unit can have the MCU value without the
     * property, and it works the same way. The properties are read once on a background thread and cached
     * ({@link HomeSwitch#preload}), so this forks nothing; {@link Units} keeps the unit it picks once they are in.
     */
    @Override public boolean detect(Context c) {
        byProperty = UnitChoice.byProperty(HomeSwitch.prop(START_BY_FW_PROP),
                () -> HomeSwitch.prop(NWD_PROP));
        int mcu = Settings.System.getInt(c.getContentResolver(), MCU_VOLUME, -1);
        boolean is = UnitChoice.isNwd(byProperty, mcu);
        if (is) whyRes = byProperty ? R.string.report_why_property : R.string.report_why_mcu;
        return is;
    }

    /** Which of the two things detection found, for the unit report. */
    int whyRes() {
        return whyRes;
    }

    /**
     * Volume. The Android volume is locked at maximum on this firmware and the real one is {@link #MCU_VOLUME}, so the
     * slider asks the firmware for it one level at a time; the stepping rules are in {@link VolumeSteps}. While the
     * stored value is missing the slider uses the Android media volume.
     */
    @Override public SliderCard.Source volume(final Context c) {
        final SliderCard.Source android = super.volume(c);
        final ContentResolver cr = c.getContentResolver();
        final SharedPreferences prefs = Prefs.get(c, "volume");
        final Handler h = new Handler(Looper.getMainLooper());
        return new SliderCard.Source() {
            private BroadcastReceiver rx;
            private ContentObserver obs;
            private Runnable onChange;
            private boolean warned;
            private long callWarned = -CALL_WARN_MS;

            private final VolumeSteps steps = new VolumeSteps();
            private final Runnable step = this::step;

            private int mcu() {
                return Settings.System.getInt(cr, MCU_VOLUME, -1);
            }

            /** The maximum the firmware names, or 0 when it names none. */
            private int namedMax() {
                return Settings.System.getInt(cr, "mcu_max_volume", 0);
            }

            private int mcuMax() {
                int max = namedMax();
                return VolumeSteps.mcuMax(max > 0 ? max : prefs.getInt("max", VolumeSteps.DEFAULT_MAX), mcu());
            }

            @Override public float get() {
                int v = mcu();
                if (v >= 0) return steps.level(v) / (float) mcuMax();
                return android.get();
            }

            @Override public void set(float v) {
                if (mcu() < 0) {
                    android.set(v);
                    return;
                }
                steps.setTarget(Math.round(v * mcuMax()));
                if (!steps.waiting()) {
                    h.removeCallbacks(step);
                    h.post(step);
                }
            }

            @Override public float stepSize() {
                return mcu() < 0 ? android.stepSize() : LevelSteps.step(mcuMax());
            }

            /** One step: check the result of the previous step, then send the next step towards the target. */
            private void step() {
                int cur = mcu();
                if (VolumeSteps.inCall(Settings.System.getInt(cr, "key_bt_state", 0))) {
                    // The same request would set the call volume: leave that to the knob.
                    if (steps.pending(cur)) warnCall();
                    steps.reset();
                    if (onChange != null) onChange.run();
                    return;
                }
                boolean learn = namedMax() <= 0
                        && !VolumeSteps.ignitionOff(Settings.System.getInt(cr, "mcu_state", -1));
                steps.step(cur, prefs.getInt("via", VolumeSteps.VIA_UNKNOWN), mcuMax(), learn);
                if (steps.rememberVia != VolumeSteps.VIA_UNKNOWN) {
                    prefs.edit().putInt("via", steps.rememberVia).apply();
                }
                if (steps.learnMax >= 0) prefs.edit().putInt("max", steps.learnMax).apply();
                if (steps.action == VolumeSteps.Action.GIVE_UP) warn();
                if (steps.action != VolumeSteps.Action.SEND) {
                    // No target any more: show the real volume, which may not be the one asked for.
                    if (onChange != null) onChange.run();
                } else {
                    c.sendBroadcast(new Intent(REQUEST_VOLUME).putExtra("extra_volume", steps.request));
                    // The firmware needs a moment to store the new level; wait before checking the result.
                    h.postDelayed(step, 250);
                }
            }

            private void warn() {
                if (warned) return;
                warned = true;
                Toast.makeText(c, c.getString(R.string.toast_volume_mcu),
                        Toast.LENGTH_LONG).show();
            }

            /** At most one message at a time, however many levels a drag asks for. */
            private void warnCall() {
                long now = SystemClock.uptimeMillis();
                if (now - callWarned < CALL_WARN_MS) return;
                callWarned = now;
                Toast.makeText(c, c.getString(R.string.toast_volume_call), Toast.LENGTH_LONG).show();
            }

            /** A bar follows no outside change while it is dragged: show it the real level if the target ended then. */
            @Override public void release() {
                if (onChange != null) onChange.run();
            }

            @Override public void watch(final Runnable changed) {
                onChange = changed;
                rx = new BroadcastReceiver() {
                    @Override public void onReceive(Context ctx, Intent i) {
                        changed.run();
                    }
                };
                // A hidden but widely used broadcast; sent every time the volume changes, including from the
                // steering wheel buttons.
                IntentFilter f = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
                f.addAction("com.nwd.action.VOLUME_CHANGED");
                c.registerReceiver(rx, f);
                // The knob: the stored level changes without an Android volume broadcast.
                obs = new ContentObserver(h) {
                    @Override public void onChange(boolean self) {
                        steps.saw(mcu());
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
        };
    }

    /** The property decides when it marked this unit; when only the MCU value did, Android's own choice does. */
    @Override public boolean isDefaultHome(Context c) {
        if (!byProperty) return super.isDefaultHome(c);
        return c.getPackageName().equals(HomeSwitch.prop(NWD_PROP));
    }

    @Override public void makeDefaultHome(final HomeActivity a, Runnable done) {
        if (!byProperty) {
            super.makeDefaultHome(a, done);
            return;
        }
        String me = a.getPackageName();
        String cur = HomeSwitch.prop(NWD_PROP);
        if (!cur.isEmpty() && !cur.equals(me) && !cur.equals(GOLDENDASH)) {
            prefs(a).edit().putString("nwdPrev", cur).apply();
        }
        String cmd = "setprop " + NWD_PROP + " " + me
                + "; cmd package set-home-activity " + me + "/.HomeActivity";
        systemCommand(a, cmd, () -> a.runOnUiThread(() -> HomeSwitch.toast(a,
                        a.getString(R.string.homeswitch_usb_prompt))),
                (r, out) -> HomeSwitch.refresh(NWD_PROP, () -> a.runOnUiThread(() -> {
                    done.run();
                    if (isDefaultHome(a)) {
                        HomeSwitch.toast(a, a.getString(R.string.homeswitch_is_default));
                    } else {
                        HomeSwitch.fail(a, HomeSwitch.failure(a, r));
                    }
                })));
    }

    /** Go back to the built-in launcher through the property; Broady stays installed. */
    @Override public void restoreHome(final HomeActivity a, Runnable done) {
        if (!byProperty) {
            super.restoreHome(a, done);
            return;
        }
        new AlertDialog.Builder(a, Ui.DIALOG)
                .setMessage(a.getString(R.string.homeswitch_restore_message))
                .setNegativeButton(a.getString(R.string.action_cancel), null)
                .setPositiveButton(a.getString(R.string.action_go_back), (d, w) -> {
                    String prev = prefs(a).getString("nwdPrev", STOCK_HOME);
                    if (prev.equals(GOLDENDASH)) prev = STOCK_HOME;
                    ComponentName stock = stockHome(a, prev);
                    String cmd = "setprop " + NWD_PROP + " " + prev
                            + (stock != null ? "; cmd package set-home-activity " + stock.flattenToShortString() : "")
                            + "; input keyevent KEYCODE_HOME";
                    systemCommand(a, cmd, null, (r, out) -> HomeSwitch.refresh(NWD_PROP, () -> a.runOnUiThread(() -> {
                        done.run();
                        if (r != LocalAdb.DONE) HomeSwitch.fail(a, HomeSwitch.failure(a, r));
                    })));
                })
                .show();
    }

    private static SharedPreferences prefs(Context c) {
        return Prefs.get(c, "ui");
    }

    /** The built-in HOME activity: the one belonging to package {@code pkg}, or any launcher other than Broady and GoldenDash. */
    private static ComponentName stockHome(Context c, String pkg) {
        ComponentName other = null;
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
            ComponentName cn = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            if (cn.getPackageName().equals(pkg)) return cn;
            if (other == null && !cn.getPackageName().equals(c.getPackageName())
                    && !cn.getPackageName().equals(GOLDENDASH)) other = cn;
        }
        return other;
    }
}
