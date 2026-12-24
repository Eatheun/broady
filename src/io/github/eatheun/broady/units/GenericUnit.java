package io.github.eatheun.broady.units;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.Collections;
import java.util.List;

import io.github.eatheun.broady.HomeActivity;
import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.LevelSteps;
import io.github.eatheun.broady.cards.SliderCard;
import io.github.eatheun.broady.core.Env;

/**
 * What any Android head unit does: the media volume, the system brightness and Android's own "Home app" choice.
 * {@link NwdUnit} extends it and replaces only what one firmware does differently.
 */
public class GenericUnit implements Unit {
    /** Broady's HOME activity, named by the manifest; the firmware's default launcher setting depends on it. */
    private static final String HOME_ACTIVITY = ".HomeActivity";

    @Override public String name() {
        return "Generic Android unit";
    }

    /** The unit every Android head unit is: the one used when no unit-specific detection matches. */
    @Override public boolean detect(Context c) {
        return true;
    }

    /** The media volume (STREAM_MUSIC), set directly. */
    @Override public SliderCard.Source volume(final Context c) {
        final AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        final int st = AudioManager.STREAM_MUSIC;
        return new SliderCard.Source() {
            private BroadcastReceiver rx;

            @Override public float get() {
                int max = am.getStreamMaxVolume(st);
                return max <= 0 ? 0 : am.getStreamVolume(st) / (float) max;
            }

            @Override public void set(float v) {
                int idx = Math.round(v * am.getStreamMaxVolume(st));
                if (idx != am.getStreamVolume(st)) am.setStreamVolume(st, idx, 0);
            }

            @Override public float stepSize() {
                return LevelSteps.step(am.getStreamMaxVolume(st));
            }

            @Override public void release() { }

            @Override public void watch(final Runnable changed) {
                rx = new BroadcastReceiver() {
                    @Override public void onReceive(Context ctx, Intent i) {
                        changed.run();
                    }
                };
                // A hidden but widely used broadcast; sent every time the volume changes, including from the
                // steering wheel buttons.
                c.registerReceiver(rx, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
            }

            @Override public void unwatch() {
                if (rx != null) c.unregisterReceiver(rx);
                rx = null;
            }
        };
    }

    /**
     * System brightness needs the "Modify system settings" permission (./build.sh install grants it over ADB). Without
     * it the brightness control still works, but only for the home window, and the user is pointed to its permission
     * screen once. The level read back is the one on screen: the home window's own level while it has one.
     */
    @Override public SliderCard.Source brightness(final Activity a) {
        final ContentResolver cr = a.getContentResolver();
        return new SliderCard.Source() {
            private ContentObserver obs;
            private boolean asked;

            @Override public float get() {
                float own = a.getWindow().getAttributes().screenBrightness;
                if (own >= 0) return own;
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

            @Override public float stepSize() {
                return LevelSteps.step(255);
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
                Env.start(a, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + a.getPackageName())));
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
        };
    }

    @Override public boolean isDefaultHome(Context c) {
        ResolveInfo r = c.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && c.getPackageName().equals(r.activityInfo.packageName);
    }

    /**
     * The Android "Home app" choice. From Android 10 it is Android's own dialog, which asks for one tap; Broady reads
     * the answer when it is resumed, so {@code done} is not called then. Without that dialog, or once it has come back
     * without Broady as the home screen ({@link HomeSwitch#roleRefused}): some units only honour the choice after
     * {@code set-home-activity}, which needs the unit's own ADB ({@link LocalAdb}); when that is not available the
     * Android home settings open instead.
     */
    @Override public void makeDefaultHome(final HomeActivity a, Runnable done) {
        if (HomeSwitch.askRole(a)) return;
        systemCommand(a, "cmd package set-home-activity " + a.getPackageName() + "/" + HOME_ACTIVITY,
                () -> a.runOnUiThread(() -> HomeSwitch.toast(a, a.getString(R.string.homeswitch_usb_prompt))),
                (r, out) -> a.runOnUiThread(() -> {
                    done.run();
                    if (isDefaultHome(a)) {
                        HomeSwitch.toast(a, a.getString(R.string.homeswitch_is_default));
                    } else if (r != LocalAdb.DONE) {
                        // An ordinary head unit without ADB: the Android home choice is enough.
                        HomeSwitch.openHomeSettings(a);
                    } else {
                        HomeSwitch.fail(a, HomeSwitch.failure(a, r));
                    }
                }));
    }

    /**
     * Go back to the built-in launcher through the Android "Home app" settings. The user picks it there, so there is
     * nothing to wait for and {@code done} is not called.
     */
    @Override public void restoreHome(HomeActivity a, Runnable done) {
        HomeSwitch.openHomeSettings(a);
    }

    @Override public void systemCommand(Context c, String cmd, Runnable onAsk, LocalAdb.Result done) {
        LocalAdb.run(c, cmd, onAsk, done);
    }

    /** No repair is offered yet. */
    @Override public List<Repair> repairs() {
        return Collections.emptyList();
    }
}