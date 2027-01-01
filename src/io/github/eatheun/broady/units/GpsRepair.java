package io.github.eatheun.broady.units;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The GPS chip repair for the NWD K2401, ported from the GPS Fix app ({@code local.gpsfix.Fix}).
 *
 * <p>The AT6558R chip keeps its fast speed through a warm reboot, so the firmware's chip check can fail, record the
 * wrong chip and load the wrong GPS driver. When the stored chip is not {@link #GOOD}, this records the right chip
 * and restarts the GPS service, then watches for 3 minutes because the firmware's check can finish late. It does
 * nothing while the chip is recorded correctly.
 *
 * <p>Pure: the shell and the wait are supplied, so the rules can be tested without a device. Nothing calls this yet:
 * {@link NwdUnit#repairs()} still returns an empty list, and there is no UI, settings toggle or boot hook. Those
 * come after this class is read and the shell question in the piece-1 report is answered.
 */
public final class GpsRepair {
    /** The property that stores the GPS chip name. */
    public static final String PROP = "persist.sys.nwd.gps-hw.version";
    /** The chip name the AT6558R driver answers to. */
    public static final String GOOD = "zkwAT6558R";
    /** The GPS service restarted after the chip is recorded. */
    public static final String SERVICE = "vendor.gnss_service";
    /** The GPS driver library for {@link #GOOD}, as the firmware loads it. */
    public static final String LIBRARY = "gps." + GOOD + ".so";

    /** How many times a start-up check looks, 30 s apart: the firmware's chip check can finish late. */
    static final int STARTUP_CHECKS = 6;
    /** The most repairs one run makes; a chip that stays wrong after these is given up on. */
    static final int MAX_REPAIRS = 3;
    /** The wait between start-up checks, in ms. */
    static final long WAIT_MILLIS = 30_000;

    /**
     * Where the firmware can keep the driver library: the vendor partition first, then the system one, 64-bit
     * before 32-bit. A unit offers the repair only when one of these exists (see {@link #offered}).
     */
    static final String[] LIBRARY_PATHS = {
            "/vendor/lib64/" + LIBRARY,
            "/vendor/lib/" + LIBRARY,
            "/system/vendor/lib64/" + LIBRARY,
            "/system/vendor/lib/" + LIBRARY,
            "/system/lib64/" + LIBRARY,
            "/system/lib/" + LIBRARY,
    };

    /** Runs one shell command and returns its trimmed output, or {@code "error ..."} when it fails. */
    public interface Shell {
        String run(String cmd);
    }

    /** Sleeps {@code millis}, as {@code Thread.sleep} does: an interruption ends the check. */
    public interface Wait {
        void sleep(long millis) throws InterruptedException;
    }

    private GpsRepair() { }

    /**
     * Whether the repair is offered on this unit: the chip property is present (a {@code getprop} that answers
     * nothing, or an error, means it is not) and the {@link #LIBRARY} driver exists. Checking the property alone
     * would offer it on any unit that happens to have the property set; the library alone would offer it where
     * the firmware never records a chip.
     */
    public static boolean offered(Shell shell, Predicate<String> fileExists) {
        String chip = shell.run("getprop " + PROP);
        if (chip == null || chip.trim().isEmpty() || chip.startsWith("error ")) return false;
        for (String path : LIBRARY_PATHS) {
            if (fileExists.test(path)) return true;
        }
        return false;
    }

    /**
     * Check the recorded chip, repairing it when it is wrong. At start-up this checks {@link #STARTUP_CHECKS}
     * times, {@link #WAIT_MILLIS} apart, and makes at most {@link #MAX_REPAIRS} repairs; opened by hand it checks
     * once. Each result is reported through {@code notes} in the GPS Fix app's words.
     */
    public static void check(Shell shell, Wait wait, Consumer<String> notes, boolean boot) {
        String when = boot ? "At start-up: " : "Opened by hand: ";
        int repairs = 0;
        int checks = boot ? STARTUP_CHECKS : 1;
        for (int n = 0; n < checks; n++) {
            String chip = shell.run("getprop " + PROP);
            if (!GOOD.equals(chip)) {
                if (++repairs > MAX_REPAIRS) {
                    notes.accept(when + "gave up after " + MAX_REPAIRS + " repairs, chip recorded as " + chip + ".");
                    return;
                }
                notes.accept(when + "repairing, chip was recorded as " + chip + ".");
                String r = shell.run(repairCommand());
                String now = shell.run("getprop " + PROP);
                notes.accept(when + (GOOD.equals(now) ? "repaired (chip was recorded as " + chip + ")."
                        : "repair refused, chip still recorded as " + now + ". " + r));
            } else if (n == 0) {
                notes.accept(when + "chip recorded correctly, nothing to do.");
            }
            if (boot && n + 1 < checks) {
                try {
                    wait.sleep(WAIT_MILLIS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    /** Record the right chip and restart the GPS service, as one shell command. */
    public static String repairCommand() {
        return "setprop " + PROP + " " + GOOD + " && setprop ctl.restart " + SERVICE;
    }
}
