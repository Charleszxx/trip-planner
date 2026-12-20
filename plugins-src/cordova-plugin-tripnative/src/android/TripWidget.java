package com.tripfuel.plugin;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

/** Home-screen widget: fuel left, range, distance left. Tap to open the app. */
public class TripWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, views(c));
    }

    private static int rid(Context c, String name, String type) {
        return c.getResources().getIdentifier(name, type, c.getPackageName());
    }

    static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), rid(c, "trip_widget", "layout"));
        SharedPreferences sp = c.getSharedPreferences("trip", Context.MODE_PRIVATE);
        boolean low = sp.getBoolean("low", false);
        int fuel = rid(c, "w_fuel", "id");
        v.setTextViewText(fuel, sp.getString("fuel", "Fuel --"));
        v.setTextColor(fuel, low ? 0xFFF87171 : 0xFFFFFFFF);
        v.setTextViewText(rid(c, "w_range", "id"), sp.getString("range", "Range --"));
        String left = sp.getString("left", "");
        v.setTextViewText(rid(c, "w_left", "id"), left.isEmpty() ? "Open Trip & Fuel" : left);
        Intent li = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (li != null) {
            PendingIntent pi = PendingIntent.getActivity(c, 1, li,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            v.setOnClickPendingIntent(rid(c, "w_root", "id"), pi);
        }
        return v;
    }

    static void refresh(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, TripWidget.class));
            for (int id : ids) m.updateAppWidget(id, views(c));
        } catch (Exception ignored) {}
    }
}
