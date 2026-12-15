package com.froglauncher;

import android.content.Context;
import android.content.Intent;
import android.location.LocationManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Apple-style pull-down panel (option A): connectivity block, mini player,
 *  brightness + volume pills, and a row of shortcut tiles. */
public class PanelView extends FrameLayout {

    public interface Host {
        void openScreensaver();
        void screenOff();
        void panelClosed();
    }

    private final Host host;
    private final View dim;
    private final FrameLayout sheet;
    private final ImageView[] connIcons = new ImageView[4];
    private final FrameLayout[] connBtns = new FrameLayout[4];
    private final LinearLayout[] tiles = new LinearLayout[6];
    private final TextView clock, date, mTitle, mArtist;
    private final ImageView mArt, mPlay;
    private final PillSlider bri, vol;
    private boolean night;
    private float nightRestore = .7f;
    private int acc = 0xFF8FD6A8, accInk = 0xFF08130C;
    private boolean open;

    private static final int[] CONN_ICONS = {R.drawable.ic_wifi, R.drawable.ic_bt, R.drawable.ic_hotspot, R.drawable.ic_plane};
    private static final int[] CONN_COLORS = {0xFF3B82F6, 0xFF3B82F6, 0xFF30D158, 0xFFFF9F0A};
    private static final int[] TILE_ICONS = {R.drawable.ic_moon, R.drawable.ic_saver, R.drawable.ic_location, R.drawable.ic_eq, R.drawable.ic_power, R.drawable.ic_settings};
    private static final String[] TILE_LABELS = {"Night", "Screensaver", "Location", "Sound", "Screen off", "Settings"};

    public PanelView(Context c, Host host) {
        super(c);
        this.host = host;
        setVisibility(GONE);

        dim = new View(c);
        dim.setBackgroundColor(0xE6000000);
        dim.setAlpha(0f);
        addView(dim, new LayoutParams(-1, -1));

        sheet = new FrameLayout(c);
        addView(sheet, new LayoutParams(-1, -1));

        View handle = new View(c);
        handle.setBackground(Ui.round(0x73FFFFFF, 3));
        sheet.addView(handle, Ui.at(600, 14, 80, 6));

        clock = Ui.text(c, "", 46, 0xFFFFFFFF, false);
        clock.setTypeface(Ui.clockFont());
        sheet.addView(clock, Ui.at(134, 70, -1, -1));
        date = Ui.text(c, "", 20, 0x99FFFFFF, false);
        sheet.addView(date, Ui.at(250, 92, -1, -1));

        // connectivity block
        FrameLayout conn = new FrameLayout(c);
        conn.setBackground(Ui.glass(44));
        sheet.addView(conn, Ui.at(134, 152, 340, 300));
        float[][] pos = {{64, 50}, {192, 50}, {64, 166}, {192, 166}};
        for (int i = 0; i < 4; i++) {
            FrameLayout b = new FrameLayout(c);
            ImageView ic = Ui.icon(c, CONN_ICONS[i], 0xFFFFFFFF, 34);
            b.addView(ic);
            final int idx = i;
            b.setOnClickListener(v -> toggleConn(idx));
            Ui.pressable(b);
            conn.addView(b, Ui.at(pos[i][0], pos[i][1], 84, 84));
            connBtns[i] = b;
            connIcons[i] = ic;
        }

        // mini player
        FrameLayout mp = new FrameLayout(c);
        mp.setBackground(Ui.glass(44));
        sheet.addView(mp, Ui.at(498, 152, 340, 300));
        mArt = new ImageView(c);
        mArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mArt.setBackground(Ui.round(0xFF2A6B4A, 18));
        HomeView.roundClip(mArt, 18);
        mp.addView(mArt, Ui.at(28, 28, 82, 82));
        mTitle = Ui.text(c, "", 22, 0xFFFFFFFF, true);
        mp.addView(mTitle, Ui.at(126, 44, 190, -1));
        mArtist = Ui.text(c, "", 17, 0x99FFFFFF, false);
        mp.addView(mArtist, Ui.at(126, 76, 190, -1));
        ImageView prev = Ui.icon(c, R.drawable.ic_prev, 0xFFFFFFFF, 36);
        prev.setOnClickListener(v -> MediaWatcher.prev());
        mp.addView(prev, Ui.at(52, 203, 36, 36));
        FrameLayout play = new FrameLayout(c);
        play.setBackground(Ui.oval(0xFFFFFFFF));
        mPlay = Ui.icon(c, R.drawable.ic_pause, 0xFF111111, 32);
        play.addView(mPlay);
        play.setOnClickListener(v -> MediaWatcher.playPause());
        Ui.pressable(play);
        mp.addView(play, Ui.at(131, 182, 78, 78));
        ImageView next = Ui.icon(c, R.drawable.ic_next, 0xFFFFFFFF, 36);
        next.setOnClickListener(v -> MediaWatcher.next());
        mp.addView(next, Ui.at(252, 203, 36, 36));

        // brightness + volume pills
        bri = new PillSlider(c, R.drawable.ic_sun);
        bri.setListener((v, user) -> { if (!Sys.setBrightness(getContext(), v)) bri.setValue(Sys.getBrightness(getContext())); });
        sheet.addView(bri, Ui.at(862, 152, 130, 300));
        vol = new PillSlider(c, R.drawable.ic_volume);
        vol.setListener((v, user) -> Sys.setVolume(getContext(), v));
        sheet.addView(vol, Ui.at(1016, 152, 130, 300));

        // shortcut tiles
        float tw = (1012 - 5 * 24) / 6f;
        for (int i = 0; i < 6; i++) {
            LinearLayout t = new LinearLayout(c);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setGravity(Gravity.CENTER);
            ImageView ic = new ImageView(c);
            ic.setImageResource(TILE_ICONS[i]);
            t.addView(ic, new LinearLayout.LayoutParams(Ui.px(38), Ui.px(38)));
            TextView lab = Ui.text(c, TILE_LABELS[i], 17, 0xE6FFFFFF, false);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
            ll.topMargin = Ui.px(12);
            t.addView(lab, ll);
            final int idx = i;
            t.setOnClickListener(v -> tile(idx));
            Ui.pressable(t);
            sheet.addView(t, Ui.at(134 + i * (tw + 24), 482, tw, 150));
            tiles[i] = t;
        }

        dim.setOnClickListener(v -> close());
        sheet.setOnTouchListener(this::dragSheet);
    }

    public void setAccent(int a, int ink) { acc = a; accInk = ink; refresh(); }
    public boolean isOpen() { return open; }

    public void setClock(String hhmm, String dateText) { clock.setText(hhmm); date.setText(dateText); }

    // ---------- open / close / drag ----------
    private float dragStartY;
    private boolean dragging;

    /** Finger is pulling the panel down from the top edge (dy in px, >= 0). */
    public void dragOpen(float dy) {
        if (getVisibility() != VISIBLE) { setVisibility(VISIBLE); refresh(); }
        float h = getHeight() > 0 ? getHeight() : Ui.px(720);
        float p = Math.max(0, Math.min(1, dy / (h * .6f)));
        sheet.setTranslationY(-h * (1 - p));
        dim.setAlpha(p);
    }

    public void releaseOpen(float dy) {
        float h = getHeight() > 0 ? getHeight() : Ui.px(720);
        if (dy > h * .18f) open(); else close();
    }

    public void open() {
        open = true;
        setVisibility(VISIBLE);
        refresh();
        if (sheet.getTranslationY() == 0 && dim.getAlpha() == 0) sheet.setTranslationY(-Ui.px(720));
        sheet.animate().translationY(0).setDuration(450).setInterpolator(new PathInterpolator(.22f, 1f, .36f, 1f)).start();
        dim.animate().alpha(1f).setDuration(350).start();
    }

    public void close() {
        open = false;
        float h = getHeight() > 0 ? getHeight() : Ui.px(720);
        sheet.animate().translationY(-h).setDuration(380).setInterpolator(new PathInterpolator(.4f, 0f, .2f, 1f))
                .withEndAction(() -> { setVisibility(GONE); host.panelClosed(); }).start();
        dim.animate().alpha(0f).setDuration(300).start();
    }

    private boolean dragSheet(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragStartY = e.getRawY();
                dragging = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) sheet.setTranslationY(Math.min(0, e.getRawY() - dragStartY));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                float dy = e.getRawY() - dragStartY;
                if (dy < -Ui.px(100)) close();
                else if (Math.abs(dy) < Ui.px(8) && e.getY() > Ui.px(640)) close(); // tap on empty bottom area
                else sheet.animate().translationY(0).setDuration(250).start();
                return true;
        }
        return false;
    }

    // ---------- state ----------
    public void refresh() {
        Context c = getContext();
        boolean[] on = {Sys.wifiOn(c), Sys.btOn(), false, Sys.airplaneOn(c)};
        for (int i = 0; i < 4; i++) {
            connBtns[i].setBackground(Ui.oval(on[i] ? CONN_COLORS[i] : 0x24FFFFFF));
        }
        LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        boolean[] tOn = {night, false, lm != null && lm.isLocationEnabled(), false, false, false};
        for (int i = 0; i < 6; i++) {
            LinearLayout t = tiles[i];
            t.setBackground(tOn[i] ? Ui.round(acc, 34) : Ui.glass(34));
            ((ImageView) t.getChildAt(0)).setImageTintList(android.content.res.ColorStateList.valueOf(tOn[i] ? accInk : 0xFFFFFFFF));
            ((TextView) t.getChildAt(1)).setTextColor(tOn[i] ? accInk : 0xE6FFFFFF);
        }
        bri.setValue(Sys.getBrightness(c));
        vol.setValue(Sys.getVolume(c));
        updateMedia();
    }

    public void updateMedia() {
        MediaWatcher.Now n = MediaWatcher.now();
        boolean has = MediaWatcher.hasMedia();
        mTitle.setText(has ? n.title : "Nothing playing");
        mArtist.setText(has ? n.artist : "");
        if (n.art != null) mArt.setImageBitmap(n.art); else mArt.setImageDrawable(null);
        mPlay.setImageResource(n.playing ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private void toggleConn(int i) {
        Context c = getContext();
        switch (i) {
            case 0: Sys.setWifi(c, !Sys.wifiOn(c)); break;
            case 1: Sys.setBt(c, !Sys.btOn()); break;
            case 2:
                Intent t = new Intent(Intent.ACTION_MAIN);
                t.setClassName("com.android.settings", "com.android.settings.TetherSettings");
                if (t.resolveActivity(c.getPackageManager()) == null) t = new Intent(Settings.ACTION_WIRELESS_SETTINGS);
                Sys.open(c, t);
                break;
            case 3: Sys.open(c, new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)); break;
        }
        // Wi-Fi/Bluetooth take a moment to switch
        postDelayed(this::refresh, 600);
        postDelayed(this::refresh, 2000);
    }

    private void tile(int i) {
        Context c = getContext();
        switch (i) {
            case 0: // Night: drop the brightness right down, tap again to restore
                if (!night) { nightRestore = Sys.getBrightness(c); if (Sys.setBrightness(c, .12f)) night = true; }
                else { Sys.setBrightness(c, nightRestore); night = false; }
                break;
            case 1: close(); host.openScreensaver(); return;
            case 2: Sys.open(c, new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); break;
            case 3: Sys.open(c, new Intent(Settings.ACTION_SOUND_SETTINGS)); break;
            case 4: close(); host.screenOff(); return;
            case 5: Sys.open(c, new Intent(Settings.ACTION_SETTINGS)); break;
        }
        refresh();
    }
}
