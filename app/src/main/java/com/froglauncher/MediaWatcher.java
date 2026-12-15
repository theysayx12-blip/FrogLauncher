package com.froglauncher;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;

import java.util.ArrayList;
import java.util.List;

/** Reads what's playing (Bluetooth music, Spotify, YouTube, radio app...) through Android's
 *  media sessions. Android only allows this for apps the user has granted "notification access",
 *  which is why this is a NotificationListenerService. */
public class MediaWatcher extends NotificationListenerService {

    public interface Listener { void onMediaChanged(); }

    public static final class Now {
        public String title = "", artist = "", source = "";
        public Bitmap art;
        public boolean playing;
        public long position, duration, updatedAt;
    }

    private static final List<Listener> listeners = new ArrayList<>();
    private static final Now now = new Now();
    private static MediaController controller;
    private static MediaSessionManager msm;
    private static final Handler main = new Handler(Looper.getMainLooper());

    public static Now now() { return now; }
    public static MediaController controller() { return controller; }

    public static void addListener(Listener l) { listeners.add(l); }

    public static boolean hasAccess(Context c) {
        String flat = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(c.getPackageName());
    }

    /** Call from the launcher once; safe to call again after access is granted. */
    private static boolean started;

    private static Context appCtx;

    public static void start(Context c) {
        appCtx = c.getApplicationContext();
        if (started || !hasAccess(c)) return;
        try {
            msm = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName me = new ComponentName(c, MediaWatcher.class);
            msm.addOnActiveSessionsChangedListener(MediaWatcher::pick, me, main);
            pick(msm.getActiveSessions(me));
            started = true;
        } catch (SecurityException ignored) {
            // access not granted yet
        }
    }

    private static final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { read(); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { read(); }
        @Override public void onSessionDestroyed() { controller = null; read(); }
    };

    private static void pick(List<MediaController> list) {
        MediaController best = null;
        if (list != null) {
            for (MediaController mc : list) {
                PlaybackState s = mc.getPlaybackState();
                if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { best = mc; break; }
                if (best == null) best = mc;
            }
        }
        if (controller != null) controller.unregisterCallback(cb);
        controller = best;
        if (controller != null) controller.registerCallback(cb, main);
        read();
    }

    private static void read() {
        MediaController mc = controller;
        if (mc == null) {
            now.title = ""; now.artist = ""; now.art = null; now.playing = false; now.duration = 0; now.position = 0;
        } else {
            MediaMetadata m = mc.getMetadata();
            PlaybackState s = mc.getPlaybackState();
            now.title = m != null ? str(m.getString(MediaMetadata.METADATA_KEY_TITLE)) : "";
            now.artist = m != null ? str(m.getString(MediaMetadata.METADATA_KEY_ARTIST)) : "";
            if (now.artist.isEmpty() && m != null) now.artist = str(m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST));
            Bitmap art = null;
            if (m != null) {
                art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            }
            now.art = art;
            now.duration = m != null ? m.getLong(MediaMetadata.METADATA_KEY_DURATION) : 0;
            now.playing = s != null && s.getState() == PlaybackState.STATE_PLAYING;
            now.position = s != null ? s.getPosition() : 0;
            now.updatedAt = s != null ? s.getLastPositionUpdateTime() : 0;
            now.source = mc.getPackageName();
        }
        for (Listener l : new ArrayList<>(listeners)) l.onMediaChanged();
    }

    private static String str(String s) { return s == null ? "" : s; }

    /** Current position, moved on by the time since the player last reported it. */
    public static long livePosition() {
        if (!now.playing || now.updatedAt == 0) return now.position;
        long p = now.position + (android.os.SystemClock.elapsedRealtime() - now.updatedAt);
        return now.duration > 0 ? Math.min(p, now.duration) : p;
    }

    public static boolean hasMedia() { return controller != null && !now.title.isEmpty(); }

    public static void playPause() {
        if (controller == null) return;
        if (now.playing) controller.getTransportControls().pause();
        else controller.getTransportControls().play();
    }
    /** Jump to a point in the song (0..1). Works when the player allows seeking. */
    public static void seekTo(float fraction) {
        if (controller == null || now.duration <= 0) return;
        long ms = (long) (Math.max(0, Math.min(1, fraction)) * now.duration);
        PlaybackState ps = controller.getPlaybackState();
        boolean canSeek = ps != null && (ps.getActions() & PlaybackState.ACTION_SEEK_TO) != 0;
        if (!canSeek) {
            // Bluetooth players often refuse jumps; say so instead of silently doing nothing
            if (appCtx != null) android.widget.Toast.makeText(appCtx,
                    "This music app doesn't let the car jump in the song", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        try { controller.getTransportControls().seekTo(ms); } catch (Exception ignored) {}
        now.position = ms;
        now.updatedAt = android.os.SystemClock.elapsedRealtime();
    }
    public static void next() { if (controller != null) controller.getTransportControls().skipToNext(); }
    public static void prev() { if (controller != null) controller.getTransportControls().skipToPrevious(); }

    @Override
    public void onListenerConnected() {
        start(getApplicationContext());
    }
}
