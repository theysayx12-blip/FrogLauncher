package com.froglauncher;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Screensaver from your two designs: Alto parked in the dark. Tap the car: headlights,
 *  green fog lights and ground glow fade on, and the clock turns glowing green.
 *  Tap anywhere else to go back to the home screen. */
public class SaverView extends FrameLayout {
    private final ImageView on;
    private final TextView clock;
    private boolean lights;
    private final Runnable onExit;

    public SaverView(Context c, Runnable onExit) {
        super(c);
        this.onExit = onExit;
        setBackgroundColor(0xFF000000);
        ImageView off = new ImageView(c);
        off.setImageResource(R.drawable.saver_off);
        off.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(off, new LayoutParams(-1, -1));
        on = new ImageView(c);
        on.setImageResource(R.drawable.saver_on);
        on.setScaleType(ImageView.ScaleType.CENTER_CROP);
        on.setAlpha(0f);
        addView(on, new LayoutParams(-1, -1));

        clock = Ui.text(c, "", 64, 0xFFF4F4F4, false);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clock.setLetterSpacing(.02f);
        addView(clock, Ui.at(80, 572, -1, -1));
    }

    public void updateClock(String s) { clock.setText(s); }

    public void reset() {
        lights = false;
        on.setAlpha(0f);
        clock.setTextColor(0xFFF4F4F4);
        clock.setShadowLayer(0, 0, 0, 0);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_UP) return true;
        float x = e.getX() / Ui.scale, y = e.getY() / Ui.scale;
        if (x > 760 && x < 1220 && y > 410 && y < 670) toggle();
        else onExit.run();
        return true;
    }

    private void toggle() {
        lights = !lights;
        on.animate().alpha(lights ? 1f : 0f).setDuration(700).start();
        int from = lights ? 0xFFF4F4F4 : 0xFF52E352, to = lights ? 0xFF52E352 : 0xFFF4F4F4;
        ValueAnimator a = ValueAnimator.ofObject(new ArgbEvaluator(), from, to);
        a.setDuration(700);
        a.addUpdateListener(v -> {
            int col = (int) v.getAnimatedValue();
            clock.setTextColor(col);
            float f = v.getAnimatedFraction();
            float glow = lights ? f : 1 - f;
            clock.setShadowLayer(Ui.px(16) * glow + 0.01f, 0, 0, Ui.alpha(0xFF52E352, .75f * glow));
        });
        a.start();
    }
}
