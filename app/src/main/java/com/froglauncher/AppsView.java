package com.froglauncher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;

/** All apps: coloured glass tiles, a big Maps tile on page 1, swipe left/right between pages. */
public class AppsView extends FrameLayout {

    public interface Host { void close(); }

    static final class App {
        String label, pkg;
        Drawable icon;
        int color;
        Intent launch;
    }

    private final Host host;
    private Ui.Theme T;
    private final FrameLayout pager;
    private final LinearLayout dots;
    private final TextView clock;
    private final View backBtn;
    private final List<App> apps = new ArrayList<>();
    private final List<FrameLayout> pages = new ArrayList<>();
    private int page = 0;
    private App maps;

    private static final float GX = 34, GY = 112, GW = 1212, TILE_H = 172, GAP = 16;
    private static final float TILE_W = (GW - 4 * GAP) / 5f;

    public AppsView(Context c, Host host, int theme) {
        super(c);
        this.host = host;
        T = Ui.theme(theme);
        setClickable(true);

        backBtn = new FrameLayout(c);
        ((FrameLayout) backBtn).addView(Ui.icon(c, R.drawable.ic_back, 0xFFFFFFFF, 28));
        backBtn.setOnClickListener(v -> host.close());
        addView(backBtn, Ui.at(34, 22, 64, 64));
        TextView title = Ui.text(c, "Apps", 34, 0xFFFFFFFF, true);
        addView(title, Ui.at(116, 37, -1, -1));
        clock = Ui.text(c, "", 40, 0, false);
        clock.setTypeface(Ui.clockFont());
        FrameLayout.LayoutParams cl = Ui.at(0, 30, -1, -1);
        cl.gravity = Gravity.TOP | Gravity.END;
        cl.leftMargin = 0;
        cl.rightMargin = Ui.px(34);
        addView(clock, cl);

        pager = new FrameLayout(c);
        addView(pager, Ui.at(0, 0, 1280, 720));

        dots = new LinearLayout(c);
        dots.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(-1, Ui.px(8), Gravity.BOTTOM);
        dl.bottomMargin = Ui.px(22);
        addView(dots, dl);

        GestureDetector gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null) return false;
                float dx = e2.getX() - e1.getX();
                if (Math.abs(dx) < Ui.px(60) || Math.abs(dx) < Math.abs(e2.getY() - e1.getY())) return false;
                showPage(page + (dx < 0 ? 1 : -1), true);
                return true;
            }
        });
        swipe = gd;
        slop = android.view.ViewConfiguration.get(c).getScaledTouchSlop();

        applyTheme(theme);
        reload();
    }

    private final GestureDetector swipe;
    private final int slop;
    private float downX, downY;

    /** Steal horizontal swipes from the tiles so swiping never opens an app by accident. */
    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        swipe.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float dx = Math.abs(e.getX() - downX), dy = Math.abs(e.getY() - downY);
            return dx > slop && dx > dy;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) swipe.onTouchEvent(e);
        else { swipe.onTouchEvent(e); downX = e.getX(); downY = e.getY(); }
        return true;
    }

    public void applyTheme(int theme) {
        T = Ui.theme(theme);
        setBackgroundColor(T.bg);
        backBtn.setBackground(Ui.round(T.card, 20));
        clock.setTextColor(T.acc);
        buildPages();
    }

    public void updateClock(String hhmm) { clock.setText(hhmm); }

    /** Load installed apps off the main thread (icons can be slow on this chip). */
    public void reload() {
        Context c = getContext();
        Handler main = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(() -> {
            LauncherApps la = (LauncherApps) c.getSystemService(Context.LAUNCHER_APPS_SERVICE);
            List<LauncherActivityInfo> list = la.getActivityList(null, Process.myUserHandle());
            List<App> out = new ArrayList<>();
            App mapsApp = null;
            for (LauncherActivityInfo i : list) {
                if (i.getApplicationInfo().packageName.equals(c.getPackageName())) continue;
                App a = new App();
                a.label = i.getLabel().toString();
                a.pkg = i.getApplicationInfo().packageName;
                a.icon = i.getBadgedIcon(0);
                a.color = iconColor(a.icon);
                a.launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(i.getComponentName())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                if (mapsApp == null && a.pkg.equals("com.google.android.apps.maps")) mapsApp = a;
                else out.add(a);
            }
            Collections.sort(out, (x, y) -> x.label.compareToIgnoreCase(y.label));
            App finalMaps = mapsApp;
            main.post(() -> {
                apps.clear();
                apps.addAll(out);
                maps = finalMaps;
                buildPages();
            });
        });
    }

    private void buildPages() {
        pager.removeAllViews();
        pages.clear();
        Context c = getContext();
        int idx = 0, p = 0;
        while (p == 0 || idx < apps.size()) {
            FrameLayout pg = new FrameLayout(c);
            int slot = 0;
            if (p == 0) {
                pg.addView(mapsTile(c), Ui.at(GX, GY, TILE_W * 2 + GAP, TILE_H * 2 + GAP));
            }
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 5; col++) {
                    if (p == 0 && row < 2 && col < 2) continue;
                    if (idx >= apps.size()) break;
                    View t = appTile(c, apps.get(idx++));
                    pg.addView(t, Ui.at(GX + col * (TILE_W + GAP), GY + row * (TILE_H + GAP), TILE_W, TILE_H));
                    t.setAlpha(0f);
                    t.setTranslationY(Ui.px(14));
                    t.animate().alpha(1f).translationY(0).setStartDelay(40L * ++slot).setDuration(400).start();
                }
            }
            pager.addView(pg, new LayoutParams(-1, -1));
            pages.add(pg);
            p++;
        }
        showPage(Math.min(page, pages.size() - 1), false);
    }

    private void showPage(int p, boolean animate) {
        if (p < 0 || p >= pages.size()) return;
        int dir = p > page ? 1 : -1;
        page = p;
        for (int i = 0; i < pages.size(); i++) {
            View v = pages.get(i);
            boolean on = i == page;
            if (animate) {
                if (on) { v.setVisibility(VISIBLE); v.setTranslationX(getWidth() * dir); }
                v.animate().translationX(on ? 0 : -getWidth() * dir).setDuration(380)
                        .withEndAction(on ? null : () -> v.setVisibility(INVISIBLE)).start();
            } else {
                v.setVisibility(on ? VISIBLE : INVISIBLE);
                v.setTranslationX(0);
            }
        }
        dots.removeAllViews();
        for (int i = 0; i < pages.size(); i++) {
            View d = new View(getContext());
            boolean on = i == page;
            d.setBackground(Ui.round(on ? T.acc : T.card2, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.px(on ? 26 : 8), Ui.px(8));
            lp.setMargins(Ui.px(4), 0, Ui.px(4), 0);
            dots.addView(d, lp);
        }
    }

    private View mapsTile(Context c) {
        FrameLayout t = new FrameLayout(c);
        ImageView img = new ImageView(c);
        img.setImageResource(R.drawable.map_tile);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setAlpha(.55f);
        t.addView(img, new LayoutParams(-1, -1));
        View shade = new View(c);
        shade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0x8C34A853, 0x26000000, 0xD9000000}));
        t.addView(shade, new LayoutParams(-1, -1));
        FrameLayout ib = new FrameLayout(c);
        ib.setBackground(Ui.round(0xFF34A853, 22));
        ib.addView(Ui.icon(c, R.drawable.ic_map, 0xFFFFFFFF, 40));
        t.addView(ib, Ui.at(28, 26, 74, 74));
        TextView name = Ui.text(c, "Maps", 44, 0xFFFFFFFF, true);
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        nl.leftMargin = Ui.px(28);
        nl.bottomMargin = Ui.px(64);
        t.addView(name, nl);
        TextView sub = Ui.text(c, maps != null ? "Tap to navigate" : "Install Google Maps", 21, 0xCCFFFFFF, false);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        sl.leftMargin = Ui.px(28);
        sl.bottomMargin = Ui.px(28);
        t.addView(sub, sl);
        LinearLayout go = new LinearLayout(c);
        go.setGravity(Gravity.CENTER);
        go.setBackground(Ui.round(0xFFFFFFFF, 26));
        ImageView gi = new ImageView(c);
        gi.setImageResource(R.drawable.ic_go);
        gi.setImageTintList(android.content.res.ColorStateList.valueOf(0xFF0B2A14));
        go.addView(gi, new LinearLayout.LayoutParams(Ui.px(20), Ui.px(20)));
        TextView gt = Ui.text(c, "Go", 19, 0xFF0B2A14, true);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-2, -2);
        gl.leftMargin = Ui.px(8);
        go.addView(gt, gl);
        FrameLayout.LayoutParams gol = new FrameLayout.LayoutParams(Ui.px(96), Ui.px(52), Gravity.BOTTOM | Gravity.END);
        gol.rightMargin = Ui.px(26);
        gol.bottomMargin = Ui.px(26);
        t.addView(go, gol);
        HomeView.roundClip(t, 32);
        t.setOnClickListener(v -> {
            if (maps != null) Sys.open(c, maps.launch); else Sys.openMaps(c);
        });
        Ui.pressable(t);
        return t;
    }

    private View appTile(Context c, App a) {
        FrameLayout t = new FrameLayout(c);
        t.setBackground(Ui.tint(a.color, 30, false, T.card));
        FrameLayout ib = new FrameLayout(c);
        ib.setBackground(Ui.round(Ui.alpha(a.color, .15f), 19));
        ImageView ic = new ImageView(c);
        ic.setImageDrawable(a.icon);
        ib.addView(ic, new LayoutParams(Ui.px(46), Ui.px(46), Gravity.CENTER));
        t.addView(ib, Ui.at(22, 20, 62, 62));
        TextView name = Ui.text(c, a.label, 22, T.txt, true);
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        nl.leftMargin = Ui.px(22);
        nl.rightMargin = Ui.px(16);
        nl.bottomMargin = Ui.px(22);
        t.addView(name, nl);
        t.setOnClickListener(v -> {
            t.setBackground(Ui.tint(a.color, 30, true, T.card));
            Sys.open(c, a.launch);
            t.postDelayed(() -> t.setBackground(Ui.tint(a.color, 30, false, T.card)), 600);
        });
        Ui.pressable(t);
        return t;
    }

    /** Average colour of the icon, made a bit more vivid; used to tint its tile. */
    static int iconColor(Drawable d) {
        try {
            Bitmap b = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            d.setBounds(0, 0, 24, 24);
            d.draw(c);
            long r = 0, g = 0, bl = 0, n = 0;
            for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) {
                int p = b.getPixel(x, y);
                if (Color.alpha(p) < 200) continue;
                float[] hsv = new float[3];
                Color.colorToHSV(p, hsv);
                if (hsv[1] < .2f || hsv[2] < .2f) continue; // skip white/black/grey pixels
                r += Color.red(p); g += Color.green(p); bl += Color.blue(p); n++;
            }
            if (n == 0) return 0xFF9A9AA2;
            float[] hsv = new float[3];
            Color.RGBToHSV((int) (r / n), (int) (g / n), (int) (bl / n), hsv);
            hsv[1] = Math.min(1f, hsv[1] * 1.2f);
            hsv[2] = Math.max(.75f, hsv[2]);
            return Color.HSVToColor(hsv);
        } catch (Exception e) {
            return 0xFF9A9AA2;
        }
    }
}
