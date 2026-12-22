package com.tripfuel.plugin;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.widget.RemoteViews;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Home-screen widget: fuel ring, fuel left, km left. Tap to open the app. */
public class TripWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, views(c));
    }

    private static int rid(Context c, String name, String type) {
        return c.getResources().getIdentifier(name, type, c.getPackageName());
    }

    /** Uses the saved "pct" number, or else the "NN%" inside the fuel text. */
    private static int percent(SharedPreferences sp) {
        int p = sp.getInt("pct", -1);
        if (p < 0) {
            Matcher x = Pattern.compile("(\\d{1,3})\\s*%").matcher(sp.getString("fuel", ""));
            if (x.find()) p = Integer.parseInt(x.group(1));
        }
        return Math.min(p, 100);
    }

    private static Bitmap ring(int pct, boolean low) {
        int size = 240;
        float stroke = 26, mid = size / 2f, r = mid - stroke / 2 - 2;
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setColor(0x40FFFFFF);
        cv.drawCircle(mid, mid, r, p);

        if (pct > 0) {
            float sweep = pct * 3.6f;
            float cap = (float) Math.toDegrees(stroke / 2 / r);
            int light = low ? 0xFFFCA5A5 : 0xFFC4A7F5;
            int dark = low ? 0xFFDC2626 : 0xFF6D3FD1;
            float end = Math.min(0.98f, (sweep + 2 * cap) / 360f);
            SweepGradient g = new SweepGradient(mid, mid,
                    new int[]{light, dark, dark, light}, new float[]{0, end, 0.99f, 1});
            Matrix mx = new Matrix();
            mx.setRotate(-90 - cap, mid, mid);
            g.setLocalMatrix(mx);
            p.setShader(g);
            p.setStrokeCap(Paint.Cap.ROUND);
            cv.drawArc(new RectF(mid - r, mid - r, mid + r, mid + r), -90, sweep, false, p);
        }

        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(0xFFFFFFFF);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(58);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawText(pct < 0 ? "--" : pct + "%", mid, mid - (t.ascent() + t.descent()) / 2, t);
        return b;
    }

    static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), rid(c, "trip_widget", "layout"));
        SharedPreferences sp = c.getSharedPreferences("trip", Context.MODE_PRIVATE);
        boolean low = sp.getBoolean("low", false);
        v.setImageViewBitmap(rid(c, "w_ring", "id"), ring(percent(sp), low));

        int fuel = rid(c, "w_fuel", "id");
        v.setTextViewText(fuel, sp.getString("fuel", "--").replaceFirst("^Fuel\\s*(left)?:?\\s*", ""));
        v.setTextColor(fuel, low ? 0xFFF87171 : 0xFFFFFFFF);
        v.setTextViewText(rid(c, "w_range", "id"),
                sp.getString("range", "--").replaceFirst("^Range:?\\s*", ""));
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