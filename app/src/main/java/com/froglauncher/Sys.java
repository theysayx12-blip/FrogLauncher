package com.froglauncher;

import android.bluetooth.BluetoothAdapter;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.provider.Settings;
import android.widget.Toast;

/** Talks to the head unit: volume, brightness, Wi-Fi, Bluetooth, opening apps. */
public final class Sys {
    private Sys() {}

    // ---- volume (music stream) ----
    public static float getVolume(Context c) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        return am.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    }

    public static void setVolume(Context c, float v) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(v * max), 0);
    }

    // ---- brightness (needs "Modify system settings", asked once) ----
    public static float getBrightness(Context c) {
        try {
            return Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS) / 255f;
        } catch (Settings.SettingNotFoundException e) {
            return .7f;
        }
    }

    public static boolean setBrightness(Context c, float v) {
        if (!Settings.System.canWrite(c)) {
            open(c, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + c.getPackageName())));
            return false;
        }
        Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
        Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(8, Math.round(v * 255)));
        return true;
    }

    // ---- Wi-Fi / Bluetooth ----
    public static boolean wifiOn(Context c) {
        WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        return wm != null && wm.isWifiEnabled();
    }

    @SuppressWarnings("deprecation")
    public static void setWifi(Context c, boolean on) {
        WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        // works because the app targets Android 9 (see build.gradle); otherwise open the panel
        if (wm == null || !wm.setWifiEnabled(on)) open(c, new Intent(Settings.ACTION_WIFI_SETTINGS));
    }

    public static boolean btOn() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        return a != null && a.isEnabled();
    }

    @SuppressWarnings({"deprecation", "MissingPermission"})
    public static void setBt(Context c, boolean on) {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        boolean ok = a != null && (on ? a.enable() : a.disable());
        if (!ok) open(c, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }

    public static boolean airplaneOn(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
    }

    // ---- opening things ----
    public static void open(Context c, Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(c, "Not available on this unit", Toast.LENGTH_SHORT).show();
        }
    }

    public static void openPackage(Context c, String pkg) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) open(c, i);
    }

    public static void openMaps(Context c) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="));
        if (i.resolveActivity(c.getPackageManager()) != null) open(c, i);
        else Toast.makeText(c, "No maps app installed", Toast.LENGTH_SHORT).show();
    }
}
