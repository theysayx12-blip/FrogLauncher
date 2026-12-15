package com.froglauncher;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** The launcher. One activity, screens are views on top of each other (fast to switch). */
public class MainActivity extends Activity implements HomeView.Actions, MediaWatcher.Listener,
        AppsView.Host, PanelView.Host, LocationListener {

    private SharedPreferences prefs;
    private boolean crashScreen;
    private FrameLayout root;
    private HomeView home;
    private AppsView apps;
    private MusicView music;
    private SaverView saver;
    private PanelView panel;
    private View screenOff, pullStrip;
    private int theme;
    private boolean carMood;
    private final Handler h = new Handler(Looper.getMainLooper());

    // parked / driving detection
    private long lastMovingAt = System.currentTimeMillis();
    private static final float MOVING_KMH = 3f;
    private static final long PARKED_AFTER_MS = 60_000;
    private Boolean lastNight;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        CrashCatcher.install(this);
        if (CrashCatcher.showIfAny(this)) { crashScreen = true; return; }
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
        theme = prefs.getInt("theme", Ui.BLACK);
        carMood = prefs.getBoolean("car", false);

        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        int w = Math.max(dm.widthPixels, dm.heightPixels), hgt = Math.min(dm.widthPixels, dm.heightPixels);
        Ui.scale = Math.min(w / 1280f, hgt / 720f);

        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(0xFF000000);
        root = new FrameLayout(this);
        root.setClipChildren(true);
        outer.addView(root, new FrameLayout.LayoutParams(Ui.px(1280), Ui.px(720), Gravity.CENTER));
        setContentView(outer);

        home = new HomeView(this, this, theme, carMood);
        frogPick = prefs.getInt("frogPick", -1);
        home.setMoodChip(frogPick);
        root.addView(home, full());

        // thin strip at the top edge: swipe down to pull the panel
        pullStrip = new View(this);
        pullStrip.setOnTouchListener(this::onPullStrip);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, Ui.px(36), Gravity.TOP);
        root.addView(pullStrip, sl);

        panel = new PanelView(this, this);
        root.addView(panel, full());
        panel.setAccent(Ui.theme(theme).acc, Ui.theme(theme).accInk);

        MediaWatcher.addListener(this);
        MediaWatcher.start(this);

        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
        } else {
            startGps();
        }

        getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, new ContentObserver(h) {
            @Override public void onChange(boolean self) { syncVolume(); }
        });
        updateNightLights(true);
        float sb = Sys.savedBrightness(this);
        if (sb > 0) Sys.applyWindowBrightness(this, sb);
    }

    private FrameLayout.LayoutParams full() { return new FrameLayout.LayoutParams(-1, -1); }

    // ---------- lifecycle ----------
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { tickClock(); }
    };

    private final Runnable progressLoop = new Runnable() {
        @Override public void run() {
            home.updateProgress();
            if (music != null && music.getVisibility() == View.VISIBLE) music.updateProgress();
            updateFrogMood();
            syncVolume();
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (crashScreen) return;
        immersive();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(tick, f);
        tickClock();
        MediaWatcher.start(this);
        home.updateMedia();
        syncVolume();
        h.post(progressLoop);
        if (apps != null) apps.reload();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (crashScreen) return;
        try { unregisterReceiver(tick); } catch (IllegalArgumentException ignored) {}
        h.removeCallbacks(progressLoop);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !crashScreen) immersive();
    }

    private boolean immersiveHooked = false;

    @SuppressWarnings("deprecation")
    private void immersive() {
        android.view.Window win = getWindow();
        win.addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN
                | android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        android.view.WindowManager.LayoutParams lp = win.getAttributes();
        lp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        win.setAttributes(lp);
        View d = win.getDecorView();
        // older method: many car head units only obey this one
        d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        WindowInsetsController c = win.getInsetsController();
        if (c != null) {
            c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
        if (!immersiveHooked) {
            immersiveHooked = true;
            // if the bars come back, hide them again shortly after
            d.setOnSystemUiVisibilityChangeListener(v -> {
                if ((v & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
                    h.removeCallbacks(reHide);
                    h.postDelayed(reHide, 2500);
                }
            });
        }
    }

    private final Runnable reHide = () -> { if (!crashScreen && hasWindowFocus()) immersive(); };

    /** Home button pressed while we're already home: close whatever is open. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!crashScreen) closeOverlays();
    }

    @Override
    public void onBackPressed() {
        if (!crashScreen && !closeOverlays()) { /* launcher: nothing behind home */ }
    }

    private boolean closeOverlays() {
        boolean any = false;
        if (screenOff != null && screenOff.getVisibility() == View.VISIBLE) { screenOff.setVisibility(View.GONE); any = true; }
        if (panel.isOpen()) { panel.close(); any = true; }
        if (saver != null && saver.getVisibility() == View.VISIBLE) { hide(saver); any = true; }
        if (music != null && music.getVisibility() == View.VISIBLE) { hide(music); any = true; }
        if (apps != null && apps.getVisibility() == View.VISIBLE) { hide(apps); any = true; }
        return any;
    }

    // ---------- screens ----------
    private void show(View v) {
        v.setVisibility(View.VISIBLE);
        v.setAlpha(0f);
        v.setScaleX(1.03f);
        v.setScaleY(1.03f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).start();
        pullStrip.bringToFront();
        panel.bringToFront();
        if (screenOff != null) screenOff.bringToFront();
    }

    private void hide(View v) {
        v.animate().alpha(0f).scaleX(1.03f).scaleY(1.03f).setDuration(200)
                .withEndAction(() -> v.setVisibility(View.GONE)).start();
    }

    @Override public void openSettings() { Sys.open(this, new Intent(Settings.ACTION_SETTINGS)); }

    @Override public void openApps() {
        if (apps == null) { apps = new AppsView(this, this, theme); root.addView(apps, full()); }
        apps.updateClock(hhmm());
        show(apps);
    }

    @Override public void close() { if (apps != null) hide(apps); }

    @Override public void openMusic() {
        if (!MediaWatcher.hasAccess(this)) {
            Sys.open(this, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            return;
        }
        if (music == null) {
            music = new MusicView(this, () -> hide(music));
            root.addView(music, full());
        }
        music.setAccent(Ui.theme(theme).acc);
        music.updateClock(hhmm());
        music.update();
        music.syncVolume();
        show(music);
    }

    @Override public void openScreensaver() {
        if (saver == null) { saver = new SaverView(this, () -> hide(saver)); root.addView(saver, full()); }
        saver.reset();
        saver.updateClock(hhmm());
        show(saver);
    }

    @Override public void openMaps() { Sys.openMaps(this); }

    @Override public void chooseTheme(int t) {
        theme = t;
        prefs.edit().putInt("theme", t).apply();
        home.applyTheme(t);
        if (apps != null) apps.applyTheme(t);
        if (music != null) music.setAccent(Ui.theme(t).acc);
        panel.setAccent(Ui.theme(t).acc, Ui.theme(t).accInk);
    }

    @Override public void setMood(boolean car) {
        carMood = car;
        prefs.edit().putBoolean("car", car).apply();
        home.setCarMood(car);
    }

    @Override public void screenOff() {
        if (screenOff == null) {
            screenOff = new View(this);
            screenOff.setBackgroundColor(0xFF000000);
            screenOff.setOnClickListener(v -> v.setVisibility(View.GONE));
            root.addView(screenOff, full());
        }
        screenOff.setVisibility(View.VISIBLE);
        screenOff.bringToFront();
    }

    @Override public void panelClosed() { immersive(); }

    // ---------- pull-down gesture ----------
    private float pullStartY;

    private boolean onPullStrip(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pullStartY = e.getRawY();
                panel.bringToFront();
                return true;
            case MotionEvent.ACTION_MOVE:
                panel.dragOpen(e.getRawY() - pullStartY);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                float dy = e.getRawY() - pullStartY;
                if (Math.abs(dy) < Ui.px(8)) panel.open(); // a tap on the top edge also opens it
                else panel.releaseOpen(dy);
                return true;
        }
        return false;
    }

    // ---------- clock, media, volume ----------
    private String hhmm() { return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()); }

    private void tickClock() {
        String t = hhmm();
        home.updateClock();
        if (apps != null) apps.updateClock(t);
        if (music != null) music.updateClock(t);
        if (saver != null) saver.updateClock(t);
        panel.setClock(t, new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(new Date()));
        updateNightLights(false);
    }

    @Override public void onMediaChanged() {
        home.updateMedia();
        if (music != null) music.update();
        panel.updateMedia();
        updateFrogMood();
    }

    private void syncVolume() {
        home.setVolumeBar(Sys.getVolume(this));
        if (music != null) music.syncVolume();
    }

    // ---------- frog mood: music = dance, parked = nap, driving = awake ----------
    private int frogPick = -1; // -1 = auto

    @Override public void setFrogMood(int mood) {
        frogPick = mood;
        prefs.edit().putInt("frogPick", mood).apply();
        home.setMoodChip(mood);
        updateFrogMood();
    }

    private void updateFrogMood() {
        if (frogPick >= 0) { home.frog().setMode(frogPick); return; }
        int mode;
        if (MediaWatcher.now().playing) mode = FrogView.DANCE;
        else if (System.currentTimeMillis() - lastMovingAt > PARKED_AFTER_MS) mode = FrogView.NAP;
        else mode = FrogView.AWAKE;
        home.frog().setMode(mode);
    }

    /** Car lights come on by themselves after 6 pm and go off after 6 am (you can still tap them). */
    private void updateNightLights(boolean first) {
        int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean night = hr >= 18 || hr < 6;
        if (first || lastNight == null || lastNight != night) {
            home.car().setLights(night, false);
            lastNight = night;
        }
    }

    // ---------- GPS speed ----------
    private void startGps() {
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (lm != null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000, 0, this, Looper.getMainLooper());
        } catch (SecurityException ignored) {}
    }

    @Override public void onLocationChanged(Location l) {
        if (l.hasSpeed() && l.getSpeed() * 3.6f > MOVING_KMH) lastMovingAt = System.currentTimeMillis();
    }
    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) {}
    @Override public void onStatusChanged(String p, int s, Bundle e) {}

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == 1 && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) startGps();
    }
}
