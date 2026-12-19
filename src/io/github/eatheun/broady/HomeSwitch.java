package io.github.eatheun.broady;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * Making Broady the main display, or going back to the built-in launcher, without a computer. NWD firmware ignores
 * the Android "Home app" choice at boot and uses the {@link #NWD_PROP} property, which only a shell can change;
 * Broady changes it through the head unit's own ADB ({@link LocalAdb}). On other head units the same ADB is used for
 * set-home-activity; when ADB is off, the Android "Home app" settings open instead.
 */
final class HomeSwitch {
    static final String NWD_PROP = "persist.nwd.launcher.default";
    private static final String GOLDENDASH = "com.goldendash.launcher";

    private HomeSwitch() { }

    static String getprop(String key) {
        try {
            Process p = Runtime.getRuntime().exec(new String[] {"getprop", key});
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String s = r.readLine();
                return s == null ? "" : s.trim();
            }
        } catch (Exception e) {
            return "";
        }
    }

    /** getprop starts a process: once per process is enough, the firmware does not change while it runs. */
    private static Boolean nwd;

    static boolean isNwd() {
        if (nwd == null) nwd = "true".equals(getprop("ro.nwd.start.launcher.by.fw")) || !getprop(NWD_PROP).isEmpty();
        return nwd;
    }

    static boolean isDefault(Context c) {
        if (isNwd()) return c.getPackageName().equals(getprop(NWD_PROP));
        ResolveInfo r = c.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && c.getPackageName().equals(r.activityInfo.packageName);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE);
    }

    /** {@code done} is called on the UI thread after the attempt finishes (to refresh the status in Settings). */
    static void makeDefault(HomeActivity a, Runnable done) {
        String me = a.getPackageName();
        String cmd = "cmd package set-home-activity " + me + "/.HomeActivity";
        if (isNwd()) {
            String cur = getprop(NWD_PROP);
            if (!cur.isEmpty() && !cur.equals(me) && !cur.equals(GOLDENDASH)) {
                prefs(a).edit().putString("nwdPrev", cur).apply();
            }
            cmd = "setprop " + NWD_PROP + " " + me + "; " + cmd;
        }
        LocalAdb.run(a, cmd, () -> a.runOnUiThread(() -> toast(a,
                "Muncul pertanyaan \"Allow USB debugging?\": centang \"Always allow\", lalu ketuk OK.")),
                (r, out) -> a.runOnUiThread(() -> {
                    done.run();
                    if (isDefault(a)) {
                        toast(a, "Broady sekarang tampilan utama");
                    } else if (!isNwd() && r != LocalAdb.DONE) {
                        // An ordinary head unit without ADB: the Android home choice is enough.
                        openHomeSettings(a);
                    } else {
                        fail(a, failure(a, r));
                    }
                }));
    }

    /** Go back to the built-in launcher; Broady stays installed. */
    static void restore(HomeActivity a, Runnable done) {
        if (!isNwd()) {
            openHomeSettings(a);
            return;
        }
        new AlertDialog.Builder(a, Ui.DIALOG)
                .setMessage("Kembali ke launcher bawaan? Broady tetap terpasang: buka dari daftar aplikasi"
                        + " untuk menjadikannya tampilan utama lagi.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Kembali", (d, w) -> {
                    String prev = prefs(a).getString("nwdPrev", "com.android.launcher");
                    if (prev.equals(GOLDENDASH)) prev = "com.android.launcher";
                    ComponentName stock = stockHome(a, prev);
                    String cmd = "setprop " + NWD_PROP + " " + prev
                            + (stock != null ? "; cmd package set-home-activity " + stock.flattenToShortString() : "")
                            + "; input keyevent KEYCODE_HOME";
                    LocalAdb.run(a, cmd, null, (r, out) -> a.runOnUiThread(() -> {
                        done.run();
                        if (r != LocalAdb.DONE) fail(a, failure(a, r));
                    }));
                })
                .show();
    }

    private static String failure(Context c, int r) {
        if (r == LocalAdb.NOT_ALLOWED) {
            return "Belum diizinkan. Ketuk tombolnya lagi, centang \"Always allow\" pada pertanyaan"
                    + " \"Allow USB debugging?\", lalu ketuk OK.";
        }
        if (r == LocalAdb.NO_ADB) {
            if (!LocalAdb.debuggingOn(c)) {
                return "ADB headunit belum aktif. Buka Pengaturan Android › Tentang perangkat, ketuk \"Nomor build\""
                        + " 7 kali, lalu di Opsi pengembang nyalakan USB debugging. Setelah itu ketuk tombolnya lagi.";
            }
            return "USB debugging sudah aktif, tapi headunit ini belum membuka ADB untuk aplikasi (port 5555). Buka"
                    + " sekali dari komputer dengan: adb tcpip 5555, lalu ketuk tombolnya lagi.";
        }
        return "Headunit ini menolak mengganti tampilan utama lewat ADB.";
    }

    private static void fail(HomeActivity a, String msg) {
        new AlertDialog.Builder(a, Ui.DIALOG)
                .setTitle("Belum berhasil")
                .setMessage(msg)
                .setNegativeButton("Tutup", null)
                .setPositiveButton("Opsi pengembang", (d, w) ->
                        Ui.start(a, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)))
                .show();
    }

    private static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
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

    static void openHomeSettings(Context c) {
        if (!Ui.start(c, new Intent(Settings.ACTION_HOME_SETTINGS))) Ui.start(c, new Intent(Settings.ACTION_SETTINGS));
    }
}
