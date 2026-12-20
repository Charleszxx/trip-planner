package com.tripfuel.plugin;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import org.json.JSONObject;

/**
 * Foreground service. While it runs, Android keeps the app process alive and
 * keeps GPS access when the screen is off or the app is in the background.
 * It shows the ongoing notification (visible on the lock screen).
 */
public class TripService extends Service {
    static final String CH = "trip_nav";
    static final int ID = 4711;
    static volatile boolean running = false;

    private PowerManager.WakeLock wl;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        ensureChannel(this);
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tripfuel:nav");
            wl.setReferenceCounted(false);
        }
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        String title = i != null && i.getStringExtra("title") != null ? i.getStringExtra("title") : "Navigation running";
        String text  = i != null && i.getStringExtra("text")  != null ? i.getStringExtra("text")  : "";
        String big   = i != null && i.getStringExtra("big")   != null ? i.getStringExtra("big")   : "";
        boolean low  = i != null && i.getBooleanExtra("low", false);
        Notification n = build(this, title, text, big, low);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(ID, n);
        }
        running = true;
        try { if (wl != null && !wl.isHeld()) wl.acquire(12 * 60 * 60 * 1000L); } catch (Exception ignored) {}
        return START_NOT_STICKY;
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        // user swiped the app away: stop, so no orphan notification stays
        stopSelf();
        super.onTaskRemoved(rootIntent);
    }

    @Override public void onDestroy() {
        running = false;
        try { if (wl != null && wl.isHeld()) wl.release(); } catch (Exception ignored) {}
        super.onDestroy();
    }

    /* ---------- helpers used by the plugin ---------- */

    static void ensureChannel(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CH) != null) return;
        NotificationChannel ch = new NotificationChannel(CH, "Navigation", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Distance and fuel left while you drive");
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    static Notification build(Context c, String title, String text, String big, boolean low) {
        int icon = c.getResources().getIdentifier("ic_stat_trip", "drawable", c.getPackageName());
        if (icon == 0) icon = android.R.drawable.ic_menu_mylocation;
        Intent li = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent pi = li == null ? null : PendingIntent.getActivity(
                c, 0, li, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(c, CH)
                .setSmallIcon(icon)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(big == null || big.isEmpty() ? text : text + "\n" + big))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_NAVIGATION)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(low ? 0xFFDC2626 : 0xFF2563EB);
        if (pi != null) b.setContentIntent(pi);
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    /** Save the numbers for the widget, refresh it, and update the notification if the service runs. */
    static void apply(Context c, JSONObject o) {
        SharedPreferences sp = c.getSharedPreferences("trip", Context.MODE_PRIVATE);
        sp.edit()
          .putString("fuel",  o.optString("wFuel",  "Fuel --"))
          .putString("range", o.optString("wRange", "Range --"))
          .putString("left",  o.optString("wLeft",  ""))
          .putBoolean("low",  o.optBoolean("low", false))
          .apply();
        TripWidget.refresh(c);
        if (running && o.has("title")) {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                try {
                    nm.notify(ID, build(c, o.optString("title"), o.optString("text"),
                            o.optString("big"), o.optBoolean("low", false)));
                } catch (Exception ignored) {}
            }
        }
    }
}
