package io.github.eatheun.broady.units;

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

import java.io.File;
import java.util.Collections;
import java.util.List;

import io.github.eatheun.broady.HomeActivity;
import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.SliderCard;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.broady.core.Prefs;
import io.github.eatheun.kit.Steps;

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
        if (is) {
            whyRes = byProperty ? R.string.report_why_property : R.string.report_why_mcu;
            gpsDetect();
        }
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

            private final VolumeSteps steps = new VolumeSteps();
            private final Runnable step = this::step;

            private int mcu() {
                return Settings.System.getInt(cr, MCU_VOLUME, -1);
            }

            private int mcuMax() {
                return VolumeSteps.mcuMax(Settings.System.getInt(cr, "mcu_max_volume", 0), mcu());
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
                observe();
                if (!steps.waiting()) {
                    h.removeCallbacks(step);
                    h.post(step);
                }
            }

            @Override public float stepSize() {
                return mcu() < 0 ? android.stepSize() : Steps.step(mcuMax());
            }

            /** One step: check the result of the previous step, then send the next step towards the target. */
            private void step() {
                // The answer can come before the check: never leave a second step waiting.
                h.removeCallbacks(step);
                if (VolumeSteps.inCall(Settings.System.getInt(cr, "key_bt_state", 0))) {
                    // The same request would set the call volume: leave that to the knob.
                    steps.reset();
                    unobserveIfIdle();
                    if (onChange != null) onChange.run();
                    return;
                }
                steps.step(mcu(), prefs.getInt("via", VolumeSteps.VIA_UNKNOWN), mcuMax(),
                        SystemClock.uptimeMillis());
                if (steps.rememberVia != VolumeSteps.VIA_UNKNOWN) {
                    prefs.edit().putInt("via", steps.rememberVia).apply();
                }
                if (steps.action == VolumeSteps.Action.GIVE_UP) warn();
                if (steps.action == VolumeSteps.Action.SEND) {
                    c.sendBroadcast(new Intent(REQUEST_VOLUME).putExtra("extra_volume", steps.request));
                } else if (steps.action != VolumeSteps.Action.WAIT) {
                    // No target any more: show the real volume, which may not be the one asked for.
                    if (onChange != null) onChange.run();
                    unobserveIfIdle();
                    return;
                }
                h.postDelayed(step, steps.delay);
            }

            private void warn() {
                if (warned) return;
                warned = true;
                Messages.sayLonger(c, c.getString(R.string.toast_volume_mcu));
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
                observe();
            }

            /** The stored level changed: step on the answer, tell a watcher, and drop the observer once idle. */
            private void observe() {
                if (obs != null) return;
                // The knob and the answer to a request: the stored level changes without an Android volume broadcast.
                obs = new ContentObserver(h) {
                    @Override public void onChange(boolean self) {
                        if (steps.saw(mcu())) step();
                        if (onChange != null) onChange.run();
                        // saw() can end the target, on a turn of the knob, without a step.
                        unobserveIfIdle();
                    }
                };
                cr.registerContentObserver(Settings.System.getUriFor(MCU_VOLUME), false, obs);
            }

            /** Drop the observer once no watcher needs it and no target is running. */
            private void unobserveIfIdle() {
                if (obs != null && onChange == null && !steps.hasTarget()) {
                    cr.unregisterContentObserver(obs);
                    obs = null;
                }
            }

            @Override public void unwatch() {
                if (rx != null) c.unregisterReceiver(rx);
                rx = null;
                onChange = null;
                h.removeCallbacks(step);
                steps.reset();
                unobserveIfIdle();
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
        systemCommand(a, cmd, () -> a.runOnUiThread(() -> Messages.sayLonger(a,
                        a.getString(R.string.homeswitch_usb_prompt))),
                (r, out) -> HomeSwitch.refresh(NWD_PROP, () -> a.runOnUiThread(() -> {
                    done.run();
                    if (isDefaultHome(a)) {
                        Messages.sayLonger(a, a.getString(R.string.homeswitch_is_default));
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
    }

    /** Whether the GPS repair is offered here, found once on a background thread; false until it is in. */
    private volatile Boolean gpsOffered;
    private volatile boolean gpsChecking;

    private synchronized void gpsDetect() {
        if (gpsOffered != null || gpsChecking) return;
        gpsChecking = true;
        new Thread(() -> {
            if (GpsRepair.offered(new GpsShell(), path -> new File(path).isFile())) gpsOffered = true;
            gpsChecking = false;
        }, "gps-offer").start();
    }

    @Override public List<Repair> repairs() {
        gpsDetect();
        if (gpsOffered == null || !gpsOffered) return Collections.emptyList();
        return Collections.singletonList(new Gps());
    }

    /** The GPS chip repair: by hand once, or at start-up when turned on. */
    private static final class Gps implements Repair {
        @Override public String title(Context c) {
            return c.getString(R.string.repair_gps_title);
        }

        @Override public String desc(Context c) {
            return c.getString(R.string.repair_gps_desc);
        }

        @Override public boolean enabled(Context c) {
            return GpsService.enabled(c);
        }

        @Override public void setEnabled(Context c, boolean on) {
            GpsService.setEnabled(c, on);
        }

        @Override public void run(Context c, Runnable done) {
            Context app = c.getApplicationContext();
            if (!GpsService.claim()) {
                new Handler(Looper.getMainLooper()).post(done);
                return;
            }
            new Thread(() -> {
                try {
                    GpsRepair.check(new GpsShell(), GpsShell.SLEEP, s -> GpsService.note(app, s), false);
                } finally {
                    GpsService.release();
                    new Handler(Looper.getMainLooper()).post(done);
                }
            }, "gps-fix-manual").start();
        }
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
