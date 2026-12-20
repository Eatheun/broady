package io.github.eatheun.broady.units;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.List;

import io.github.eatheun.broady.R;

/**
 * The unit report: what Broady sees on this head unit, as plain text for the clipboard. It is a fixed list of fields
 * and nothing else, so no serial number, Android ID, account, location, network name or address, installed app,
 * build host or build user can reach it; {@link UnitReport} lays the fields out and masks any address inside a value.
 */
public final class UnitInfo {
    private UnitInfo() { }

    /** The report text for this head unit. */
    public static String text(Context c) {
        Unit u = Units.get(c);
        List<UnitReport.Field> fields = new ArrayList<>();
        fields.add(new UnitReport.Field(c.getString(R.string.report_version), version(c)));
        fields.add(new UnitReport.Field(c.getString(R.string.report_unit), u.name()));
        fields.add(new UnitReport.Field(c.getString(R.string.report_why), Units.why(c)));
        fields.add(new UnitReport.Field(c.getString(R.string.report_maker), Build.MANUFACTURER));
        fields.add(new UnitReport.Field(c.getString(R.string.report_model), Build.MODEL));
        fields.add(new UnitReport.Field(c.getString(R.string.report_device), Build.DEVICE));
        fields.add(new UnitReport.Field(c.getString(R.string.report_board), Build.BOARD));
        fields.add(new UnitReport.Field(c.getString(R.string.report_android), Build.VERSION.RELEASE));
        fields.add(new UnitReport.Field(c.getString(R.string.report_api), String.valueOf(Build.VERSION.SDK_INT)));
        fields.add(new UnitReport.Field(c.getString(R.string.report_display),
                UnitReport.display(Build.DISPLAY)));
        fields.add(new UnitReport.Field(c.getString(R.string.report_processors),
                TextUtils.join(", ", Build.SUPPORTED_ABIS)));
        DisplayMetrics dm = screen(c);
        fields.add(new UnitReport.Field(c.getString(R.string.report_screen),
                dm.widthPixels + "x" + dm.heightPixels));
        fields.add(new UnitReport.Field(c.getString(R.string.report_density), dm.densityDpi + " dpi"));
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mem);
        fields.add(new UnitReport.Field(c.getString(R.string.report_memory),
                Math.round(mem.totalMem / (1024f * 1024f)) + " MB"));
        fields.add(new UnitReport.Field(c.getString(R.string.report_low_memory), yesNo(c, mem.lowMemory)));
        AudioManager audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        int st = AudioManager.STREAM_MUSIC;
        fields.add(new UnitReport.Field(c.getString(R.string.report_volume),
                audio.getStreamVolume(st) + "/" + audio.getStreamMaxVolume(st)));
        // The two values this firmware keeps outside Android; a unit without them leaves the fields out.
        int mcu = Settings.System.getInt(c.getContentResolver(), NwdUnit.MCU_VOLUME, -1);
        if (mcu >= 0) fields.add(new UnitReport.Field(c.getString(R.string.report_mcu_volume), String.valueOf(mcu)));
        fields.add(new UnitReport.Field(c.getString(R.string.report_launcher), launcher(c)));
        fields.add(new UnitReport.Field(c.getString(R.string.report_settings), yesNo(c, Settings.System.canWrite(c))));
        fields.add(new UnitReport.Field(c.getString(R.string.report_usb), yesNo(c, LocalAdb.debuggingOn(c))));
        return UnitReport.text(fields);
    }

    /** The whole display, including a visible navigation bar. */
    @SuppressWarnings("deprecation")
    private static DisplayMetrics screen(Context c) {
        DisplayMetrics dm = new DisplayMetrics();
        ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
        return dm;
    }

    /** The kind of launcher the firmware property names, never its package; "" when the property is empty. */
    private static String launcher(Context c) {
        String pkg = HomeSwitch.getprop(NwdUnit.NWD_PROP);
        if (pkg.isEmpty()) return "";
        if (pkg.equals(c.getPackageName())) return c.getString(R.string.app_name);
        return c.getString(pkg.equals(NwdUnit.STOCK_HOME) ? R.string.report_launcher_stock
                : R.string.report_launcher_other);
    }

    private static String yesNo(Context c, boolean yes) {
        return c.getString(yes ? R.string.value_yes : R.string.value_no);
    }

    private static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}