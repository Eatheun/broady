package io.github.eatheun.broady.units;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.io.File;

/**
 * At start-up, run the GPS chip repair when it is offered and turned on, as the GPS Fix app's {@code Boot} receiver
 * did. Off by default, so when it is off this does not even look.
 */
public final class GpsBoot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i == null || !Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        if (!GpsService.enabled(c)) return;
        if (!GpsRepair.offered(new GpsShell(), path -> new File(path).isFile())) return;
        Intent service = new Intent(c, GpsService.class).putExtra(GpsService.EXTRA_BOOT, true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(service);
        else c.startService(service);
    }
}
