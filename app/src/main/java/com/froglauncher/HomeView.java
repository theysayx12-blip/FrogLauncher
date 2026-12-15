package com.froglauncher;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The home screen: map + 4 buttons on the left, pet (frog or car) in the middle,
 *  clock and music card on the right. Laid out on a 1280x720 design grid. */
public class HomeView extends FrameLayout {

    public interface Actions {
        void openSettings();
        void openApps();
        void openScreensaver();
        void openMusic();
        void openMaps();
        void chooseTheme(int theme);
        void setMood(boolean car);
        void setFrogMood(int mood); // -1 = auto
    }

    private final Actions actions;
    private Ui.Theme T;
    private int themeId;
    private boolean carMood;

    private final FrameLayout petCard, mapTile;
    private final FrogView frog;
    private final CarView car;
    private final LinearLayout poseDots;
    private final View[] themeDots = new View[3];
    private final LinearLayout moodChips;
    private LinearLayout themeRow;
    private final TextView[] chips = new TextView[4];
    private int moodSel = -1;
    private final LinearLayout buttons;
    private final TextView clock, day, date, title, artist, tElapsed, tTotal;
    private final FrameLayout clockCard, musicCard;
    private final ImageView art, playIcon;
    private final FrameLayout playBtn;
    private final HBar progress, volume;
    private final ImageView prevIcon, nextIcon, volLo, volHi;

    private static final int[] BTN_ICONS = {R.drawable.ic_settings, R.drawable.ic_apps, R.drawable.ic_saver, R.drawable.ic_bt};
    private static final String[] BTN_LABELS = {"Settings", "Apps", "Screensaver", "BT Music"};

    public HomeView(Context c, Actions a, int theme, boolean carMood) {
        super(c);
        this.actions = a;
        this.themeId = theme;
        this.carMood = carMood;
        T = Ui.theme(theme);

        // ---- left: map tile ----
        mapTile = new FrameLayout(c);
        ImageView map = new ImageView(c);
        map.setImageResource(R.drawable.map_tile);
        map.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mapTile.addView(map, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        roundClip(mapTile, 28);
        mapTile.setOnClickListener(v -> actions.openMaps());
        addView(mapTile, Ui.at(20, 20, 330, 562));

        // ---- left: 4 buttons ----
        buttons = new LinearLayout(c);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 4; i++) {
            LinearLayout b = new LinearLayout(c);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setGravity(Gravity.CENTER);
            ImageView ic = new ImageView(c);
            ic.setImageResource(BTN_ICONS[i]);
            b.addView(ic, new LinearLayout.LayoutParams(Ui.px(30), Ui.px(30)));
            TextView lab = Ui.text(c, BTN_LABELS[i], 12, 0, false);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
            llp.topMargin = Ui.px(8);
            b.addView(lab, llp);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
            if (i > 0) lp.leftMargin = Ui.px(10);
            final int idx = i;
            b.setOnClickListener(v -> {
                if (idx == 0) actions.openSettings();
                else if (idx == 1) actions.openApps();
                else if (idx == 2) actions.openScreensaver();
                else actions.openMusic();
            });
            Ui.pressable(b);
            buttons.addView(b, lp);
        }
        addView(buttons, Ui.at(20, 596, 330, 104));

        // ---- middle: pet card ----
        petCard = new FrameLayout(c);
        petCard.setClipChildren(false);
        addView(petCard, Ui.at(368, 20, 544, 680));

        frog = new FrogView(c);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(Ui.px(400), Ui.px(350), Gravity.CENTER);
        flp.bottomMargin = Ui.px(40);
        petCard.addView(frog, flp);

        car = new CarView(c);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(Ui.px(CarView.W), Ui.px(CarView.H + 11), Gravity.CENTER);
        clp.bottomMargin = Ui.px(30);
        petCard.addView(car, clp);

        poseDots = new LinearLayout(c);
        poseDots.setOrientation(LinearLayout.HORIZONTAL);
        poseDots.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams pdl = new FrameLayout.LayoutParams(-1, Ui.px(8), Gravity.TOP);
        pdl.topMargin = Ui.px(22);
        petCard.addView(poseDots, pdl);

        // frog mood chips: Auto / Awake / Nap / Dance
        moodChips = new LinearLayout(c);
        moodChips.setOrientation(LinearLayout.HORIZONTAL);
        moodChips.setGravity(Gravity.CENTER);
        String[] names = {"Auto", "Awake", "Nap", "Dance"};
        int[] moods = {-1, FrogView.AWAKE, FrogView.NAP, FrogView.DANCE};
        for (int i = 0; i < 4; i++) {
            TextView ch = Ui.text(c, names[i], 17, 0, true);
            ch.setGravity(Gravity.CENTER);
            ch.setPadding(Ui.px(20), 0, Ui.px(20), 0);
            final int m = moods[i];
            ch.setOnClickListener(v -> actions.setFrogMood(m));
            Ui.pressable(ch);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, Ui.px(44));
            cl.setMargins(Ui.px(5), 0, Ui.px(5), 0);
            moodChips.addView(ch, cl);
            chips[i] = ch;
        }
        FrameLayout.LayoutParams mcl = new FrameLayout.LayoutParams(-1, Ui.px(44), Gravity.TOP);
        mcl.topMargin = Ui.px(20);
        petCard.addView(moodChips, mcl);

        LinearLayout dots = new LinearLayout(c);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        for (int i = 0; i < 3; i++) {
            // dot stays 34px, but the tap area around it is a big 76x64 box
            View d = new View(c);
            FrameLayout hit = new FrameLayout(c);
            hit.addView(d, new FrameLayout.LayoutParams(Ui.px(34), Ui.px(34), Gravity.CENTER));
            final int id = i;
            hit.setOnClickListener(v -> actions.chooseTheme(id));
            hit.setClickable(true);
            dots.addView(hit, new LinearLayout.LayoutParams(Ui.px(76), Ui.px(64)));
            themeDots[i] = d;
        }
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(-2, Ui.px(64), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dlp.bottomMargin = Ui.px(8);
        petCard.addView(dots, dlp);
        themeRow = dots;

        GestureDetector gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) {
                if (HomeView.this.carMood) car.toggleLights(); else frog.hop();
                return true;
            }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (!HomeView.this.carMood || e1 == null) return false;
                float dx = e2.getX() - e1.getX();
                if (Math.abs(dx) < Ui.px(40) || Math.abs(dx) < Math.abs(e2.getY() - e1.getY())) return false;
                if (dx < 0) car.nextPose(); else car.prevPose();
                updatePoseDots();
                return true;
            }
            @Override public void onLongPress(MotionEvent e) {
                actions.setMood(!HomeView.this.carMood);
            }
        });
        View touch = new View(c);
        touch.setOnTouchListener((v, e) -> gd.onTouchEvent(e));
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -1);
        tl.topMargin = Ui.px(72);
        tl.bottomMargin = Ui.px(76);
        petCard.addView(touch, tl);
        themeRow.bringToFront(); // nothing may sit over the colour dots
        themeRow.setElevation(Ui.px(4));

        // ---- right: clock ----
        clockCard = new FrameLayout(c);
        clock = Ui.text(c, "12:32", 96, 0, false);
        clock.setTypeface(Ui.clockFont());
        FrameLayout.LayoutParams ckl = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.START);
        ckl.leftMargin = Ui.px(26);
        clockCard.addView(clock, ckl);
        LinearLayout dd = new LinearLayout(c);
        dd.setOrientation(LinearLayout.VERTICAL);
        dd.setGravity(Gravity.END);
        day = Ui.text(c, "Tue", 20, 0, false);
        date = Ui.text(c, "15 Dec", 20, 0, false);
        dd.addView(day);
        LinearLayout.LayoutParams dtl = new LinearLayout.LayoutParams(-2, -2);
        dtl.topMargin = Ui.px(8);
        dd.addView(date, dtl);
        FrameLayout.LayoutParams ddl = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.END);
        ddl.rightMargin = Ui.px(26);
        clockCard.addView(dd, ddl);
        addView(clockCard, Ui.at(930, 20, 330, 230));

        // ---- right: music card ----
        musicCard = new FrameLayout(c);
        musicCard.setOnClickListener(v -> actions.openMusic());
        addView(musicCard, Ui.at(930, 268, 330, 432));
        art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        roundClip(art, 16);
        art.setVisibility(GONE); // cover box removed
        musicCard.addView(art, Ui.at(24, 24, 84, 84));
        title = Ui.text(c, "Nothing playing", 22, 0, true);
        musicCard.addView(title, Ui.at(26, 34, 278, -1));
        artist = Ui.text(c, "Connect your phone", 17, 0, false);
        musicCard.addView(artist, Ui.at(26, 70, 278, -1));

        progress = new HBar(c, true);
        progress.barH = Ui.px(18);
        progress.setOnRelease(MediaWatcher::seekTo); // tap or slide to jump in the song
        musicCard.addView(progress, Ui.at(24, 149, 282, 40));
        tElapsed = Ui.text(c, "0:00", 15, 0, false);
        musicCard.addView(tElapsed, Ui.at(24, 186, -1, -1));
        tTotal = Ui.text(c, "0:00", 15, 0, false);
        FrameLayout.LayoutParams ttl = Ui.at(0, 186, -1, -1);
        ttl.gravity = Gravity.TOP | Gravity.END;
        ttl.leftMargin = 0;
        ttl.rightMargin = Ui.px(24);
        musicCard.addView(tTotal, ttl);

        prevIcon = new ImageView(c);
        prevIcon.setImageResource(R.drawable.ic_prev);
        prevIcon.setPadding(Ui.px(8), Ui.px(8), Ui.px(8), Ui.px(8));
        prevIcon.setOnClickListener(v -> MediaWatcher.prev());
        musicCard.addView(prevIcon, Ui.at(48, 252, 48, 48));
        playBtn = new FrameLayout(c);
        playIcon = new ImageView(c);
        playIcon.setImageResource(R.drawable.ic_play);
        playBtn.addView(playIcon, new LayoutParams(Ui.px(30), Ui.px(30), Gravity.CENTER));
        playBtn.setOnClickListener(v -> MediaWatcher.playPause());
        Ui.pressable(playBtn);
        musicCard.addView(playBtn, Ui.at(131, 242, 68, 68));
        nextIcon = new ImageView(c);
        nextIcon.setImageResource(R.drawable.ic_next);
        nextIcon.setPadding(Ui.px(8), Ui.px(8), Ui.px(8), Ui.px(8));
        nextIcon.setOnClickListener(v -> MediaWatcher.next());
        musicCard.addView(nextIcon, Ui.at(234, 252, 48, 48));

        volLo = new ImageView(c);
        volLo.setImageResource(R.drawable.ic_volume_low);
        musicCard.addView(volLo, Ui.at(24, 345, 22, 22));
        volume = new HBar(c, true);
        volume.setListener(v -> Sys.setVolume(getContext(), v));
        musicCard.addView(volume, Ui.at(58, 348, 214, 16));
        volHi = new ImageView(c);
        volHi.setImageResource(R.drawable.ic_volume);
        musicCard.addView(volHi, Ui.at(284, 345, 22, 22));

        applyTheme(theme);
        applyMood(false);
        updateClock();
        updateMedia();
    }

    static void roundClip(View v, float radiusDesign) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Ui.px(radiusDesign));
            }
        });
        v.setClipToOutline(true);
    }

    public FrogView frog() { return frog; }
    public CarView car() { return car; }

    public void applyTheme(int id) {
        themeId = id;
        T = Ui.theme(id);
        setBackgroundColor(T.bg);
        petCard.setBackground(Ui.round(T.card, 28));
        clockCard.setBackground(Ui.round(T.card, 28));
        musicCard.setBackground(Ui.round(T.card, 28));
        clock.setTextColor(T.acc);
        day.setTextColor(T.txt);
        date.setTextColor(T.sub);
        title.setTextColor(T.txt);
        artist.setTextColor(T.sub);
        tElapsed.setTextColor(T.sub);
        tTotal.setTextColor(T.sub);
        art.setBackground(Ui.round(T.card2, 16));
        progress.setColors(T.card2, T.txt);
        volume.setColors(T.card2, T.txt);
        prevIcon.setImageTintList(android.content.res.ColorStateList.valueOf(T.txt));
        nextIcon.setImageTintList(android.content.res.ColorStateList.valueOf(T.txt));
        playBtn.setBackground(Ui.oval(T.txt));
        playIcon.setImageTintList(android.content.res.ColorStateList.valueOf(T.bg));
        volLo.setImageTintList(android.content.res.ColorStateList.valueOf(T.sub));
        volHi.setImageTintList(android.content.res.ColorStateList.valueOf(T.sub));
        frog.setAccent(0xFF8FD6A8);
        updateButtons();
        // theme dots: black, black+green, black+red
        int[] fills = {0xFF000000, 0xFF2F6B4A, 0xFFFF5A36};
        for (int i = 0; i < 3; i++) {
            GradientDrawable d = Ui.oval(fills[i]);
            d.setStroke(Ui.px(i == id ? 3 : 2), i == id ? T.sub : 0xFF666666);
            themeDots[i].setBackground(d);
            themeDots[i].setAlpha(i == id ? 1f : .45f);
        }
        car.setElevation(0);
        updatePoseDots();
        paintChips();
    }

    private void updateButtons() {
        boolean musicOn = MediaWatcher.now().playing;
        for (int i = 0; i < 4; i++) {
            LinearLayout b = (LinearLayout) buttons.getChildAt(i);
            boolean sel = i == 3 && musicOn;
            b.setBackground(Ui.round(sel ? T.sel : T.card, 22));
            ((ImageView) b.getChildAt(0)).setImageTintList(android.content.res.ColorStateList.valueOf(sel ? T.selIcon : T.icon));
            ((TextView) b.getChildAt(1)).setTextColor(sel ? T.selIcon : T.sub);
        }
    }

    public void setCarMood(boolean car) { carMood = car; applyMood(true); }

    private void applyMood(boolean animate) {
        View show = carMood ? car : frog, hide = carMood ? frog : car;
        if (animate) {
            hide.animate().alpha(0f).scaleX(.9f).scaleY(.9f).setDuration(250).withEndAction(() -> hide.setVisibility(GONE)).start();
            show.setVisibility(VISIBLE);
            show.setAlpha(0f);
            show.setScaleX(.9f);
            show.setScaleY(.9f);
            show.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(350).setStartDelay(150).start();
        } else {
            hide.setVisibility(GONE);
            show.setVisibility(VISIBLE);
        }
        poseDots.setVisibility(carMood ? VISIBLE : GONE);
        moodChips.setVisibility(carMood ? GONE : VISIBLE);
    }

    public void setMoodChip(int mood) { moodSel = mood; paintChips(); }

    private void paintChips() {
        int[] moods = {-1, FrogView.AWAKE, FrogView.NAP, FrogView.DANCE};
        for (int i = 0; i < 4; i++) {
            boolean on = moods[i] == moodSel;
            chips[i].setBackground(Ui.round(on ? 0xFF8FD6A8 : T.card2, 22));
            chips[i].setTextColor(on ? 0xFF0D2A18 : T.txt);
        }
    }

    private void updatePoseDots() {
        poseDots.removeAllViews();
        for (int i = 0; i < 4; i++) {
            View d = new View(getContext());
            boolean on = i == car.getPose();
            d.setBackground(Ui.round(on ? T.acc : T.card2, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.px(on ? 22 : 8), Ui.px(8));
            lp.setMargins(Ui.px(4), 0, Ui.px(4), 0);
            poseDots.addView(d, lp);
        }
    }

    public void updateClock() {
        Date d = new Date();
        clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(d));
        day.setText(new SimpleDateFormat("EEE", Locale.getDefault()).format(d));
        date.setText(new SimpleDateFormat("d MMM", Locale.getDefault()).format(d));
    }

    public void updateMedia() {
        MediaWatcher.Now n = MediaWatcher.now();
        boolean has = MediaWatcher.hasMedia();
        title.setText(has ? n.title : "Nothing playing");
        artist.setText(has ? n.artist : (MediaWatcher.hasAccess(getContext()) ? "Play music on your phone" : "Tap to allow music access"));
        if (n.art != null) art.setImageBitmap(n.art); else art.setImageDrawable(null);
        playIcon.setImageResource(n.playing ? R.drawable.ic_pause : R.drawable.ic_play);
        updateProgress();
        updateButtons();
    }

    public void updateProgress() {
        MediaWatcher.Now n = MediaWatcher.now();
        long pos = MediaWatcher.livePosition();
        if (progress.dragging) {
            tElapsed.setText(fmt((long) (progress.value * n.duration)));
            tTotal.setText(fmt(n.duration));
            return;
        }
        progress.setValue(n.duration > 0 ? pos / (float) n.duration : 0);
        tElapsed.setText(fmt(pos));
        tTotal.setText(fmt(n.duration));
    }

    public void setVolumeBar(float v) { volume.setValue(v); }

    static String fmt(long ms) {
        long s = Math.max(0, ms / 1000);
        return (s / 60) + ":" + String.format(Locale.US, "%02d", s % 60);
    }

    /** Thick rounded horizontal bar (progress, or a draggable volume bar). */
    static class HBar extends View {
        interface OnChange { void onChange(float v); }
        private float value;
        private int bgc, fgc;
        private final boolean draggable;
        private OnChange l, release;
        boolean dragging;
        float barH = -1; // drawn thickness; view can be taller for an easier touch
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF r = new android.graphics.RectF();

        HBar(Context c, boolean draggable) { super(c); this.draggable = draggable; }
        void setColors(int bg, int fg) { bgc = bg; fgc = fg; invalidate(); }
        void setValue(float v) { value = Math.max(0, Math.min(1, v)); invalidate(); }
        void setListener(OnChange l) { this.l = l; }
        void setOnRelease(OnChange r) { this.release = r; }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float vh = getHeight(), w = getWidth();
            float h = barH > 0 ? Math.min(barH, vh) : vh, top = (vh - h) / 2f, rad = h / 2f;
            p.setColor(bgc);
            r.set(0, top, w, top + h);
            c.drawRoundRect(r, rad, rad, p);
            p.setColor(fgc);
            r.set(0, top, Math.max(h, w * value), top + h);
            if (value > 0) c.drawRoundRect(r, rad, rad, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!draggable) return false;
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
                dragging = true;
                setValue(e.getX() / getWidth());
                if (l != null) l.onChange(value);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                dragging = false;
                if (a == MotionEvent.ACTION_UP && release != null) release.onChange(value);
            }
            return true;
        }
    }
}
