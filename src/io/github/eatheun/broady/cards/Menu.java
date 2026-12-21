package io.github.eatheun.broady.cards;

import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.widget.ImageView;
import android.widget.Toast;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Apps;
import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.ui.Ui;

/**
 * What the side menu of All Apps and Settings and the top strip of Home share: the Maps and Music buttons, and the
 * WiFi and Bluetooth icons with the broadcasts that change them.
 */
public final class Menu {

    private Menu() { }

    /** Opens a maps app, or says none is installed. */
    public static void maps(Context c) {
        if (!Apps.get(c).launchAny(c, Apps.MAPS)) toast(c, R.string.toast_app_not_installed);
    }

    /** Opens the music player, or says there is none. */
    public static void music(Context c) {
        if (!Media.openPlayer(c)) toast(c, R.string.toast_no_music_player);
    }

    /** The clock's broadcasts, and the ones that turn WiFi or Bluetooth on or off. */
    @SuppressWarnings("deprecation")
    public static IntentFilter filter() {
        IntentFilter f = Clock.filter();
        f.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        return f;
    }

    /** Lights the WiFi icon while WiFi is connected and the Bluetooth icon while Bluetooth is on. */
    @SuppressWarnings("deprecation")
    public static void links(Context c, ImageView wifi, ImageView bt) {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        boolean wifiOn = ni != null && ni.isConnected() && ni.getType() == ConnectivityManager.TYPE_WIFI;
        wifi.setImageTintList(ColorStateList.valueOf(wifiOn ? Ui.TEXT : Ui.OFF));
        boolean btOn = false;
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            btOn = ba != null && ba.isEnabled();
        } catch (RuntimeException ignored) { }
        bt.setImageTintList(ColorStateList.valueOf(btOn ? Ui.TEXT : Ui.OFF));
    }

    private static void toast(Context c, int text) {
        Toast.makeText(c, c.getString(text), Toast.LENGTH_SHORT).show();
    }
}
