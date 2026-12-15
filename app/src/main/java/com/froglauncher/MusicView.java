package com.froglauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full music player: glass panel over a glow made from the album art,
 *  song info + waveform + controls on the left, bubbly volume pill on the right. */
public class MusicView extends FrameLayout {

    private final ImageView glow;
    private final TextView title, artist, source, tL, tR, clock, volPct;
    private final Wave wave;
    private final ImageView playIcon, heart;
    private final PillSlider vol;
    private final View backBtn;
    private boolean liked;
    private int acc = 0xFF8FD6A8;

    public MusicView(Context c, Runnable onClose) {
        super(c);
        setClickable(true);
        setBackgroundColor(0xFF050404);

        glow = new ImageView(c);
        glow.setScaleType(ImageView.ScaleType.FIT_XY);
        glow.setAlpha(.55f);
        addView(glow, new LayoutParams(-1, -1));
        View vignette = new View(c);
        GradientDrawable vg = new GradientDrawable();
        vg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        vg.setColors(new int[]{0x00000000, 0xCC000000});
        vg.setGradientRadius(Ui.px(900));
        vignette.setBackground(vg);
        addView(vignette, new LayoutParams(-1, -1));

        backBtn = new FrameLayout(c);
        ((FrameLayout) backBtn).addView(Ui.icon(c, R.drawable.ic_back, 0xFFFFFFFF, 28));
        backBtn.setBackground(Ui.round(0x8C000000, 20));
        backBtn.setOnClickListener(v -> onClose.run());
        addView(backBtn, Ui.at(28, 24, 64, 64));
        clock = Ui.text(c, "", 40, acc, false);
        clock.setTypeface(Ui.clockFont());
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        cl.topMargin = Ui.px(30);
        cl.rightMargin = Ui.px(36);
        addView(clock, cl);

        FrameLayout panel = new FrameLayout(c);
        panel.setBackground(Ui.glass(44));
        addView(panel, Ui.at(112, 112, 1056, 548));

        source = Ui.text(c, "Now playing", 18, 0x8CFFFFFF, false);
        panel.addView(source, Ui.at(48, 96, 700, -1));
        heart = new ImageView(c);
        heart.setImageResource(R.drawable.ic_heart);
        heart.setImageTintList(android.content.res.ColorStateList.valueOf(0xB3FFFFFF));
        heart.setOnClickListener(v -> {
            liked = !liked;
            heart.setImageTintList(android.content.res.ColorStateList.valueOf(liked ? acc : 0xB3FFFFFF));
        });
        panel.addView(heart, Ui.at(776, 90, 30, 30));
        title = Ui.text(c, "Nothing playing", 58, 0xFFFFFFFF, true);
        panel.addView(title, Ui.at(48, 132, 760, -1));
        artist = Ui.text(c, "", 26, 0x99FFFFFF, false);
        panel.addView(artist, Ui.at(48, 210, 760, -1));

        wave = new Wave(c);
        panel.addView(wave, Ui.at(48, 268, 790, 66));
        tL = Ui.text(c, "0:00", 17, 0x8CFFFFFF, false);
        panel.addView(tL, Ui.at(48, 342, -1, -1));
        tR = Ui.text(c, "-0:00", 17, 0x8CFFFFFF, false);
        FrameLayout.LayoutParams trl = Ui.at(0, 342, 790, -1);
        trl.leftMargin = Ui.px(48);
        tR.setGravity(Gravity.END);
        panel.addView(tR, trl);

        LinearLayout ctr = new LinearLayout(c);
        ctr.setGravity(Gravity.CENTER_VERTICAL);
        ctr.addView(ctrl(c, R.drawable.ic_shuffle, 30, 0x99FFFFFF, null));
        ctr.addView(ctrl(c, R.drawable.ic_prev, 42, 0xFFFFFFFF, MediaWatcher::prev));
        FrameLayout play = new FrameLayout(c);
        play.setBackground(Ui.oval(0xFFF7F4F2));
        playIcon = new ImageView(c);
        playIcon.setImageResource(R.drawable.ic_play);
        playIcon.setImageTintList(android.content.res.ColorStateList.valueOf(0xFF120A08));
        play.addView(playIcon, new LayoutParams(Ui.px(40), Ui.px(40), Gravity.CENTER));
        play.setOnClickListener(v -> MediaWatcher.playPause());
        Ui.pressable(play);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Ui.px(100), Ui.px(100));
        pl.setMargins(Ui.px(46), 0, Ui.px(46), 0);
        ctr.addView(play, pl);
        ctr.addView(ctrl(c, R.drawable.ic_next, 42, 0xFFFFFFFF, MediaWatcher::next));
        View rep = ctrl(c, R.drawable.ic_repeat, 30, 0x99FFFFFF, null);
        ((LinearLayout.LayoutParams) rep.getLayoutParams()).leftMargin = Ui.px(46);
        ctr.addView(rep);
        panel.addView(ctr, Ui.at(48, 384, -1, 100));

        volPct = Ui.text(c, "60%", 18, 0xB3FFFFFF, true);
        volPct.setGravity(Gravity.CENTER);
        panel.addView(volPct, Ui.at(888, 78, 120, -1));
        vol = new PillSlider(c, R.drawable.ic_volume);
        vol.setListener((v, user) -> {
            Sys.setVolume(getContext(), v);
            volPct.setText(Math.round(v * 100) + "%");
        });
        panel.addView(vol, Ui.at(896, 114, 104, 320));
    }

    private View ctrl(Context c, int res, float size, int color, Runnable r) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(android.content.res.ColorStateList.valueOf(color));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.px(size), Ui.px(size));
        if (res == R.drawable.ic_prev) lp.leftMargin = Ui.px(46);
        v.setLayoutParams(lp);
        if (r != null) { v.setOnClickListener(x -> r.run()); Ui.pressable(v); }
        return v;
    }

    public void setAccent(int a) { acc = a; clock.setTextColor(a); }

    public void updateClock(String s) { clock.setText(s); }

    public void syncVolume() {
        float v = Sys.getVolume(getContext());
        vol.setValue(v);
        volPct.setText(Math.round(v * 100) + "%");
    }

    public void update() {
        MediaWatcher.Now n = MediaWatcher.now();
        boolean has = MediaWatcher.hasMedia();
        title.setText(has ? n.title : "Nothing playing");
        artist.setText(has ? n.artist : "Play music on your phone over Bluetooth");
        source.setText(n.playing ? "Now playing" : "Paused");
        playIcon.setImageResource(n.playing ? R.drawable.ic_pause : R.drawable.ic_play);
        wave.playing = n.playing;
        if (n.art != null) {
            // a tiny copy stretched full-screen = free, smooth blur
            glow.setImageBitmap(Bitmap.createScaledBitmap(n.art, 12, 8, true));
            glow.setBackground(null);
        } else {
            glow.setImageDrawable(null);
            GradientDrawable g = new GradientDrawable();
            g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            g.setColors(new int[]{0xFF8A3510, 0xFF050404});
            g.setGradientRadius(Ui.px(700));
            g.setGradientCenter(.35f, .1f);
            glow.setBackground(g);
        }
        updateProgress();
    }

    public void updateProgress() {
        MediaWatcher.Now n = MediaWatcher.now();
        long pos = MediaWatcher.livePosition();
        if (wave.dragging) return;
        wave.progress = n.duration > 0 ? pos / (float) n.duration : 0;
        wave.invalidate();
        tL.setText(HomeView.fmt(pos));
        tR.setText("-" + HomeView.fmt(Math.max(0, n.duration - pos)));
    }

    /** Waveform progress bar (bars are decorative; played part is bright). */
    static class Wave extends View {
        static final int[] H = {23,29,32,34,38,22,42,27,40,33,36,22,54,36,29,28,62,62,37,28,24,19,29,42,34,26,32,55,30,44,41,44,25,20,31,23,27,49,39,44,35,23,27,50,29,56,62,25,20,35,28,29,60,36,32,38,49,25,30,56,31,31,27,45};
        float progress;
        boolean playing;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        boolean dragging;

        Wave(Context c) { super(c); }

        /** Tap or slide on the waveform to jump in the song. */
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            int a = e.getActionMasked();
            float f = Math.max(0, Math.min(1, e.getX() / getWidth()));
            if (a == android.view.MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (a == android.view.MotionEvent.ACTION_DOWN || a == android.view.MotionEvent.ACTION_MOVE) {
                dragging = true; progress = f; invalidate();
            } else if (a == android.view.MotionEvent.ACTION_UP) {
                dragging = false; progress = f; invalidate();
                MediaWatcher.seekTo(f);
            } else if (a == android.view.MotionEvent.ACTION_CANCEL) {
                dragging = false;
            }
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            int n = H.length;
            float gap = Ui.px(4), bw = (w - gap * (n - 1)) / n;
            int played = Math.round(n * progress);
            for (int i = 0; i < n; i++) {
                float bh = Ui.px(H[i]);
                float x = i * (bw + gap), y = (h - bh) / 2f;
                p.setColor(i < played ? 0xFFF7F4F2 : 0x38FFFFFF);
                r.set(x, y, x + bw, y + bh);
                c.drawRoundRect(r, Ui.px(3), Ui.px(3), p);
            }
        }
    }
}
