package io.github.eatheun.broady.units;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * The real {@link GpsRepair.Shell}: one command through {@code /system/bin/sh}, as the GPS Fix app's {@code Fix.run}
 * did. A command that fails, or cannot be started at all, answers {@code "error ..."}, so the repair reports it
 * instead of throwing.
 */
public final class GpsShell implements GpsRepair.Shell {
    /** The wait between start-up checks: {@link Thread#sleep}. */
    public static final GpsRepair.Wait SLEEP = Thread::sleep;

    @Override public String run(String cmd) {
        try {
            Process p = new ProcessBuilder("/system/bin/sh", "-c", cmd).redirectErrorStream(true).start();
            p.getOutputStream().close();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder b = new StringBuilder();
            for (String l; (l = r.readLine()) != null; ) b.append(l).append(' ');
            return result(p.waitFor(), b.toString());
        } catch (Exception e) {
            return "error " + e;
        }
    }

    /** What a command answers: its trimmed output when it succeeds, {@code "error <code> <output>"} when it does not. */
    static String result(int rc, String output) {
        String out = output.trim();
        return rc == 0 ? out : "error " + rc + " " + out;
    }
}
