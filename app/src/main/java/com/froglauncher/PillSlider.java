package com.froglauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/** Tall bubbly iOS-style slider (volume / brightness): drag up or down anywhere on it. */
public class PillSlider extends View {
    public interface OnChange { void onChange(float value01, boolean fromUser); }

    private float value = .5f;
    private OnChange listener;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hi = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF r = new RectF();
    private final Drawable icon;

    public PillSlider(Context c, int iconRes) {
        super(c);
        icon = c.getDrawable(iconRes).mutate();
        bg.setColor(0x29FFFFFF);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1, Ui.px(1.5f)));
        edge.setColor(0x1FFFFFFF);
        setContentDescription("slider");
    }

    public void setListener(OnChange l) { listener = l; }

    public void setValue(float v) { value = Math.max(0, Math.min(1, v)); invalidate(); }
    public float getValue() { return value; }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        r.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(r, w / 2f, w / 2f, Path.Direction.CW);
        fill.setShader(new LinearGradient(0, 0, 0, h, 0xFFFFFFFF, 0xFFECE8E6, Shader.TileMode.CLAMP));
        hi.setShader(new LinearGradient(0, 0, 0, h * .4f, 0x38FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.save();
        c.clipPath(clip);
        c.drawRect(r, bg);
        c.drawRect(0, h * (1 - value), w, h, fill);
        c.drawRect(r, hi);
        c.restore();
        c.drawRoundRect(r, w / 2f, w / 2f, edge);
        int is = (int) (w * .3f);
        int ix = (w - is) / 2, iy = h - is - (int) (w * .2f);
        icon.setBounds(ix, iy, ix + is, iy + is);
        icon.setTint(value > .12f ? 0xFF141012 : 0xFFFFFFFF);
        icon.draw(c);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                animate().scaleX(1.07f).scaleY(1.03f).setDuration(350).setInterpolator(new OvershootInterpolator(2f)).start();
                // fall through
            case MotionEvent.ACTION_MOVE:
                setValue(1 - e.getY() / getHeight());
                if (listener != null) listener.onChange(value, true);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animate().scaleX(1f).scaleY(1f).setDuration(350).setInterpolator(new OvershootInterpolator(2f)).start();
                return true;
        }
        return super.onTouchEvent(e);
    }
}
