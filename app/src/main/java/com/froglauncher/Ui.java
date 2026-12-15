package com.froglauncher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Layout helpers. Every size in the app is written in "design px" for a 1280x720 screen
 *  and scaled to the real screen, so the launcher looks the same at any resolution. */
public final class Ui {
    private Ui() {}

    public static float scale = 1f;

    public static int px(float designPx) { return Math.round(designPx * scale); }

    // ---------- Themes ----------
    public static final int BLACK = 0, GREEN = 1, RED = 2;

    public static final class Theme {
        public final int bg, card, card2, txt, sub, sel, selIcon, icon, acc, accInk, glow;
        Theme(int bg, int card, int card2, int txt, int sub, int sel, int selIcon, int icon, int acc, int accInk, int glow) {
            this.bg = bg; this.card = card; this.card2 = card2; this.txt = txt; this.sub = sub;
            this.sel = sel; this.selIcon = selIcon; this.icon = icon; this.acc = acc; this.accInk = accInk; this.glow = glow;
        }
    }

    public static Theme theme(int id) {
        switch (id) {
            case GREEN:
                return new Theme(0xFF07100B, 0xFF1D3A2A, 0xFF2F5A46, 0xFFEEF7F1, 0xFFA9C7B5,
                        0xFF000000, 0xFF8FD6A8, 0xFFE6F3EA, 0xFF8FD6A8, 0xFF08130C, 0x478FD6A8);
            case RED:
                return new Theme(0xFF000000, 0xFF171010, 0xFF2E1C1A, 0xFFF6EFEE, 0xFFA39391,
                        0xFFFF5A36, 0xFF170806, 0xFFEEE5E3, 0xFFFF5A36, 0xFF170806, 0x4DFF5A36);
            default:
                return new Theme(0xFF000000, 0xFF141416, 0xFF26262A, 0xFFF2F2F2, 0xFF8E9196,
                        0xFF8FD6A8, 0xFF08130C, 0xFFE8E8E8, 0xFF8FD6A8, 0xFF08130C, 0x478FD6A8);
        }
    }

    // ---------- Drawables ----------
    public static GradientDrawable round(int color, float radiusDesign) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(radiusDesign));
        return d;
    }

    public static GradientDrawable oval(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    /** Frosted-glass look without a real blur (cheap on the RK3326 GPU). */
    public static GradientDrawable glass(float radiusDesign) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x2EFFFFFF, 0x0DFFFFFF, 0x17FFFFFF});
        d.setCornerRadius(px(radiusDesign));
        d.setStroke(Math.max(1, px(1.5f)), 0x24FFFFFF);
        return d;
    }

    /** Tinted glass tile used on the All apps screen. */
    public static GradientDrawable tint(int color, float radiusDesign, boolean strong, int base) {
        int a1 = strong ? 0x66 : 0x3D;
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{blend(base, color, a1 / 255f), blend(base, color, 0x0D / 255f), base});
        d.setCornerRadius(px(radiusDesign));
        d.setStroke(Math.max(1, px(1.5f)), (strong ? 0xCC000000 : 0x4D000000) | (color & 0xFFFFFF));
        return d;
    }

    /** Soft round glow (for lamps and fog lights). */
    public static GradientDrawable glowDot(int color) {
        // radius is in pixels, so it must follow the view's size
        GradientDrawable d = new GradientDrawable() {
            @Override
            protected void onBoundsChange(android.graphics.Rect r) {
                setGradientRadius(Math.max(1, Math.max(r.width(), r.height()) / 2f));
                super.onBoundsChange(r);
            }
        };
        d.setShape(GradientDrawable.OVAL);
        d.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        d.setColors(new int[]{color, (color & 0xFFFFFF) | 0x66000000, color & 0x00FFFFFF});
        d.setUseLevel(false);
        return d;
    }

    public static int blend(int a, int b, float t) {
        int ar = Color.red(a), ag = Color.green(a), ab = Color.blue(a);
        int br = Color.red(b), bg = Color.green(b), bb = Color.blue(b);
        return Color.rgb(Math.round(ar + (br - ar) * t), Math.round(ag + (bg - ag) * t), Math.round(ab + (bb - ab) * t));
    }

    public static int alpha(int color, float a) {
        return (Math.round(a * 255) << 24) | (color & 0xFFFFFF);
    }

    // ---------- Views ----------
    public static TextView text(Context c, String s, float sizeDesign, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(sizeDesign));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create("sans-serif" + (bold ? "-medium" : ""), Typeface.NORMAL));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    /** Tall condensed digits for clocks (closest built-in match to the design's clock font). */
    public static Typeface clockFont() {
        return Typeface.create("sans-serif-condensed", Typeface.BOLD);
    }

    public static ImageView icon(Context c, int res, int color, float sizeDesign) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(color));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setLayoutParams(new FrameLayout.LayoutParams(px(sizeDesign), px(sizeDesign), Gravity.CENTER));
        return v;
    }

    public static FrameLayout.LayoutParams at(float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                w < 0 ? FrameLayout.LayoutParams.WRAP_CONTENT : px(w),
                h < 0 ? FrameLayout.LayoutParams.WRAP_CONTENT : px(h));
        lp.leftMargin = px(x);
        lp.topMargin = px(y);
        lp.gravity = Gravity.TOP | Gravity.START;
        return lp;
    }

    /** Springy press feedback, like iOS buttons. */
    public static void pressable(View v) {
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(.94f).scaleY(.94f).setDuration(90).start();
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).setDuration(260)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(2.5f)).start();
                    break;
            }
            return false;
        });
    }
}
