package com.tripfuel.plugin;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Window;
import android.view.WindowManager;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.PluginResult;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TripNative extends CordovaPlugin {
    private static final int REQ = 7001;

    private LocationManager lm;
    private L watchL;
    private CallbackContext watchCb;

    private static class Pending {
        final CallbackContext cb; final Runnable run;
        Pending(CallbackContext cb, Runnable run) { this.cb = cb; this.run = run; }
    }
    private final List<Pending> pending = new ArrayList<>();

    /* Implement all 4 methods: on Android 8-10 the system calls them and they are not default there. */
    private abstract static class L implements LocationListener {
        @Override public void onStatusChanged(String p, int s, Bundle e) {}
        @Override public void onProviderEnabled(String p) {}
        @Override public void onProviderDisabled(String p) {}
    }

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private final List<String> ttsQueue = new ArrayList<>();
    private AudioManager am;
    private AudioFocusRequest focusReq;
    private int speaking = 0;
    private final Handler main = new Handler(Looper.getMainLooper());

    private Context ctx() { return cordova.getActivity().getApplicationContext(); }

    @Override
    protected void pluginInitialize() {
        lm = (LocationManager) ctx().getSystemService(Context.LOCATION_SERVICE);
        am = (AudioManager) ctx().getSystemService(Context.AUDIO_SERVICE);
        initTts();
    }

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext cb) throws JSONException {
        switch (action) {
            case "init":      withLoc(cb, () -> cb.success()); return true;
            case "once":      withLoc(cb, () -> once(cb)); return true;
            case "watch":     withLoc(cb, () -> watch(cb)); return true;
            case "unwatch":   unwatch(); cb.success(); return true;
            case "start":     startService(args.optJSONObject(0), cb); return true;
            case "stop":      stopService(); cb.success(); return true;
            case "update":    TripService.apply(ctx(), args.optJSONObject(0) == null ? new JSONObject() : args.optJSONObject(0)); cb.success(); return true;
            case "speak":     speak(args.optString(0)); cb.success(); return true;
            case "stopSpeak": stopSpeak(); cb.success(); return true;
            case "keepAwake": keepAwake(args.optBoolean(0)); cb.success(); return true;
            case "showOnLock": showOnLock(args.optBoolean(0)); cb.success(); return true;
            case "ignoreBattery": ignoreBattery(); cb.success(); return true;
            case "moveToBack": cordova.getActivity().moveTaskToBack(true); cb.success(); return true;
            default: return false;
        }
    }

    /* ------------------------------------------------------------ permissions */

    private boolean hasLoc() { return cordova.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION); }

    private void withLoc(CallbackContext cb, Runnable r) {
        if (hasLoc()) { r.run(); return; }
        synchronized (pending) {
            pending.add(new Pending(cb, r));
            if (pending.size() > 1) return;
        }
        List<String> p = new ArrayList<>();
        p.add(Manifest.permission.ACCESS_FINE_LOCATION);
        p.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        if (Build.VERSION.SDK_INT >= 33) p.add("android.permission.POST_NOTIFICATIONS");
        cordova.requestPermissions(this, REQ, p.toArray(new String[0]));
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) throws JSONException {
        if (code != REQ) return;
        boolean ok = hasLoc();
        List<Pending> l;
        synchronized (pending) { l = new ArrayList<>(pending); pending.clear(); }
        for (Pending x : l) { if (ok) x.run.run(); else x.cb.error(1); }
    }

    /* ------------------------------------------------------------ location */

    private static JSONObject json(Location l) {
        JSONObject o = new JSONObject();
        try {
            o.put("lat", l.getLatitude());
            o.put("lng", l.getLongitude());
            o.put("acc", l.hasAccuracy() ? l.getAccuracy() : 20);
            o.put("spd", l.hasSpeed() ? l.getSpeed() : -1);
            o.put("hd", l.hasBearing() ? l.getBearing() : -1);
            o.put("t", l.getTime());
        } catch (JSONException ignored) {}
        return o;
    }

    private void once(final CallbackContext cb) {
        try {
            Location last = null;
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                try {
                    Location x = lm.getLastKnownLocation(p);
                    if (x != null && (last == null || x.getTime() > last.getTime())) last = x;
                } catch (SecurityException ignored) {}
            }
            if (last != null && System.currentTimeMillis() - last.getTime() < 20000) { cb.success(json(last)); return; }

            final String[] provs = {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER};
            final List<L> ls = new ArrayList<>();
            final boolean[] done = {false};
            final Runnable stop = () -> { for (L x : ls) try { lm.removeUpdates(x); } catch (Exception ignored) {} ls.clear(); };
            boolean any = false;
            for (String p : provs) {
                if (!lm.isProviderEnabled(p)) continue;
                L l = new L() {
                    @Override public void onLocationChanged(Location loc) {
                        if (done[0]) return;
                        done[0] = true; stop.run(); cb.success(json(loc));
                    }
                };
                ls.add(l); any = true;
                lm.requestLocationUpdates(p, 0, 0, l, Looper.getMainLooper());
            }
            if (!any) { cb.error(2); return; }
            main.postDelayed(() -> { if (!done[0]) { done[0] = true; stop.run(); cb.error(3); } }, 20000);
        } catch (SecurityException e) { cb.error(1); }
        catch (Exception e) { cb.error(2); }
    }

    private void watch(CallbackContext cb) {
        unwatch();
        try {
            if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) { cb.error(2); return; }
            watchCb = cb;
            watchL = new L() {
                @Override public void onLocationChanged(Location loc) {
                    CallbackContext c = watchCb;
                    if (c == null) return;
                    PluginResult pr = new PluginResult(PluginResult.Status.OK, json(loc));
                    pr.setKeepCallback(true);
                    c.sendPluginResult(pr);
                }
            };
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, watchL, Looper.getMainLooper());
            PluginResult keep = new PluginResult(PluginResult.Status.NO_RESULT);
            keep.setKeepCallback(true);
            cb.sendPluginResult(keep);
        } catch (SecurityException e) { cb.error(1); }
        catch (Exception e) { cb.error(2); }
    }

    private void unwatch() {
        if (watchL != null) { try { lm.removeUpdates(watchL); } catch (Exception ignored) {} }
        watchL = null; watchCb = null;
    }

    /* ------------------------------------------------------------ foreground service */

    private void startService(JSONObject o, CallbackContext cb) {
        try {
            if (o == null) o = new JSONObject();
            Intent i = new Intent(ctx(), TripService.class);
            i.putExtra("title", o.optString("title", "Navigation running"));
            i.putExtra("text", o.optString("text", ""));
            i.putExtra("big", o.optString("big", ""));
            i.putExtra("low", o.optBoolean("low", false));
            ctx().startForegroundService(i);
            TripService.apply(ctx(), o);
            cb.success();
        } catch (Exception e) {
            cb.error(String.valueOf(e.getMessage()));
        }
    }

    private void stopService() {
        try { ctx().stopService(new Intent(ctx(), TripService.class)); } catch (Exception ignored) {}
    }

    /* ------------------------------------------------------------ window / battery */

    private void keepAwake(final boolean on) {
        cordova.getActivity().runOnUiThread(() -> {
            Window w = cordova.getActivity().getWindow();
            if (on) w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        });
    }

    @SuppressWarnings("deprecation")
    private void showOnLock(final boolean on) {
        cordova.getActivity().runOnUiThread(() -> {
            Activity a = cordova.getActivity();
            if (Build.VERSION.SDK_INT >= 27) {
                a.setShowWhenLocked(on);
            } else if (on) {
                a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
            } else {
                a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
            }
        });
    }

    private void ignoreBattery() {
        try {
            PowerManager pm = (PowerManager) ctx().getSystemService(Context.POWER_SERVICE);
            String pkg = ctx().getPackageName();
            if (pm != null && !pm.isIgnoringBatteryOptimizations(pkg)) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + pkg));
                cordova.getActivity().startActivity(i);
            }
        } catch (Exception ignored) {}
    }

    /* ------------------------------------------------------------ text to speech */

    private void initTts() {
        tts = new TextToSpeech(ctx(), status -> {
            if (status != TextToSpeech.SUCCESS) { ttsReady = false; return; }
            int r = tts.setLanguage(Locale.US);
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.getDefault());
            tts.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { finished(); }
                @Override public void onError(String id) { finished(); }
            });
            ttsReady = true;
            synchronized (ttsQueue) { for (String s : ttsQueue) say(s); ttsQueue.clear(); }
        });
    }

    private void speak(String text) {
        if (text == null || text.trim().isEmpty()) return;
        if (!ttsReady) { synchronized (ttsQueue) { ttsQueue.add(text); } return; }
        say(text);
    }

    private void say(String text) {
        synchronized (this) {
            if (speaking++ == 0) requestFocus();
        }
        int r = tts.speak(text, TextToSpeech.QUEUE_ADD, null, "t" + System.nanoTime());
        if (r != TextToSpeech.SUCCESS) finished();
    }

    private void finished() {
        synchronized (this) {
            if (speaking > 0 && --speaking == 0) abandonFocus();
        }
    }

    private void stopSpeak() {
        if (tts != null) tts.stop();
        synchronized (this) { speaking = 0; }
        abandonFocus();
    }

    private void requestFocus() {
        try {
            if (am == null) return;
            focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .build();
            am.requestAudioFocus(focusReq);
        } catch (Exception ignored) {}
    }

    private void abandonFocus() {
        try { if (am != null && focusReq != null) am.abandonAudioFocusRequest(focusReq); } catch (Exception ignored) {}
        focusReq = null;
    }

    /* ------------------------------------------------------------ lifecycle */

    @Override
    public void onDestroy() {
        unwatch();
        stopService();
        if (tts != null) { try { tts.stop(); tts.shutdown(); } catch (Exception ignored) {} }
        abandonFocus();
    }
}
