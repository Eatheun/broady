package io.github.eatheun.broady;

import android.app.Notification;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import io.github.eatheun.broady.core.Media;
import io.github.eatheun.broady.core.Nav;
import io.github.eatheun.broady.core.NotifText;

/**
 * Notification access is used for only two things: reading other apps' media sessions (Media) and reading Google
 * Maps/Waze navigation notifications for the turn instruction on home (Nav). Other apps' notifications are not read.
 */
public final class NotifListener extends NotificationListenerService {
    static final String[] NAV_PKGS = {"com.google.android.apps.maps", "com.waze", "com.sygic.aura", "net.osmand"};
    // The one bitmap a drawn (non-bitmap) large icon is drawn into, reused for every post instead
    // of allocating a fresh 128x128 bitmap each time.
    private Bitmap iconReuse;
    // The key of the notification the held instruction came from, or null when none is held.
    private String currentKey;

    @Override public void onListenerConnected() {
        Media.get(this).start();
        scan();
    }

    @Override public void onListenerDisconnected() {
        clear();
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        // Only the notification that was posted: a drive reposts it every second, and scanning
        // every active notification for each post cost a binder round trip and a redraw of the
        // same text. A scan is left for when the system's ranking has to pick the instruction:
        // another notification posts, or the held one no longer carries an instruction.
        if (!isNav(sbn.getPackageName())) return;
        String[] text = instruction(sbn);
        if (text != null && (currentKey == null || sbn.getKey().equals(currentKey))) hold(sbn, text);
        else if (currentKey != null) scan();
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        if (!isNav(sbn.getPackageName())) return;
        // Removals are rare, so a scan is affordable here: it drops the held instruction when no
        // navigation notification is left, and falls back to another one still posted.
        scan();
    }

    private static boolean isNav(String pkg) {
        for (String p : NAV_PKGS) if (p.equals(pkg)) return true;
        return false;
    }

    private void scan() {
        StatusBarNotification[] all;
        try {
            all = getActiveNotifications();
        } catch (RuntimeException e) {
            return;
        }
        if (all != null) {
            for (StatusBarNotification sbn : all) {
                if (!isNav(sbn.getPackageName())) continue;
                String[] text = instruction(sbn);
                if (text == null) continue;
                hold(sbn, text);
                return;
            }
        }
        clear();
    }

    private void hold(StatusBarNotification sbn, String[] text) {
        Notification n = sbn.getNotification();
        currentKey = sbn.getKey();
        if (Nav.unchanged(text[0], text[1], text[2])) Nav.open = n.contentIntent;
        else Nav.set(text[0], text[1], text[2], largeIcon(n), n.contentIntent);
    }

    private void clear() {
        currentKey = null;
        Nav.clear();
    }

    /** The {primary, secondary, footer} of a navigation notification, or null when it carries no instruction. */
    private static String[] instruction(StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        boolean ongoing = (n.flags & Notification.FLAG_ONGOING_EVENT) != 0;
        if (!ongoing && !"navigation".equals(n.category)) return null;
        Bundle e = n.extras;
        if (e == null || e.containsKey(Notification.EXTRA_MEDIA_SESSION)) return null;
        String title = str(e.getCharSequence(Notification.EXTRA_TITLE));
        String text = str(e.getCharSequence(Notification.EXTRA_TEXT));
        if (title == null && text == null) return null;
        // The distance ("300 m") is shown large and the instruction below it, whatever order the app sends them in.
        if (text != null && NotifText.isDistance(text) && (title == null || !NotifText.isDistance(title))) {
            String t = title;
            title = text;
            text = t;
        }
        return new String[] {title != null ? title : text, title != null ? text : null, str(e.getCharSequence(Notification.EXTRA_SUB_TEXT))};
    }

    private static String str(CharSequence s) {
        return TextUtils.isEmpty(s) ? null : s.toString().trim();
    }

    private Bitmap largeIcon(Notification n) {
        try {
            Icon ic = n.getLargeIcon();
            if (ic != null) {
                Drawable d = ic.loadDrawable(this);
                if (d instanceof BitmapDrawable) return ((BitmapDrawable) d).getBitmap();
                if (d != null) {
                    if (iconReuse == null) iconReuse = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
                    else iconReuse.eraseColor(0);
                    d.setBounds(0, 0, 128, 128);
                    d.draw(new Canvas(iconReuse));
                    return iconReuse;
                }
            }
            Object o = n.extras.get(Notification.EXTRA_LARGE_ICON);
            if (o instanceof Bitmap) return (Bitmap) o;
        } catch (RuntimeException ignored) { }
        return null;
    }
}
