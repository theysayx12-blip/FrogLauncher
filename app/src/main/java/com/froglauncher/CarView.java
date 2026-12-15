package com.froglauncher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.List;

/** Your Alto: 4 angles (front corner, close-up, side, rear corner), headlights, lime fog lights
 *  with light throw, red tail lights, and wheels that spin once when the lights come on.
 *  Sized 440x259 design px; all positions are % of that box, taken from the design board. */
public class CarView extends FrameLayout {
    static final float W = 440, H = 259;

    private static final int[] POSES = {R.drawable.pose_f34, R.drawable.pose_zoom, R.drawable.pose_side, R.drawable.pose_r34};

    private static final int WHITE = 0xFFFFF6DC, LIME = 0xFFA8FF3E, RED = 0xFFFF3B30;
    // pose, left%, top%, width%, height%, colour
    private static final float[][] GLOWS = {
            {0, 9.0f, 56.0f, 7f, 14f, WHITE}, {0, 28.5f, 60.0f, 10f, 14f, WHITE},
            {0, 8.1f, 71.3f, 5f, 7f, LIME}, {0, 31.5f, 76.7f, 6.5f, 7.5f, LIME},
            {1, 14.8f, 30.5f, 11f, 19f, WHITE}, {1, 60.5f, 32.5f, 14f, 19f, WHITE},
            {1, 13.4f, 61.4f, 6f, 10f, LIME}, {1, 63.3f, 66.9f, 8f, 11f, LIME},
            {2, 4.3f, 58.9f, 3.5f, 10f, WHITE}, {2, 4.0f, 76.0f, 3.5f, 6f, LIME}, {2, 93.9f, 67.0f, 3f, 9f, RED},
            {3, 61.4f, 69.8f, 9f, 6.5f, RED}, {3, 81.9f, 66.8f, 7f, 6.5f, RED}, {3, 63.0f, 23.0f, 12f, 4f, RED},
    };
    // pose, left%, top%, width%, height%, rotation (beam points left, pivot at its right-middle = the lamp)
    private static final float[][] CONES = {
            {0, -6.4f, 63.8f, 17, 22, -12}, {0, 14.8f, 69.4f, 20, 22, -30},
            {1, 0.4f, 53.4f, 16, 26, -10}, {1, 41.3f, 59.4f, 26, 26, -24},
            {2, -9.2f, 69.0f, 15, 20, -3},
    };
    // pose, left%, top%, width%, height%
    // soft lime light on the ground in front of the fog lamps (like the screensaver)
    // pose, left%, top%, width%, height%
    private static final float[][] POOLS = {
            {0, -10f, 84f, 40f, 16f}, {0, 14f, 88f, 42f, 15f},
            {1, -8f, 80f, 44f, 18f}, {1, 38f, 84f, 46f, 17f},
            {2, -16f, 86f, 34f, 14f},
    };
    // pose, left%, top%, width%, height%, scaleX, drawable
    private static final Object[][] WHEELS = {
            {0, 40.54f, 71.67f, 12.86f, 21.82f, 0.653f, R.drawable.wheel_f34_0},
            {0, 80.45f, 60.39f, 11.96f, 20.30f, 0.552f, R.drawable.wheel_f34_1},
            {2, 11.04f, 72.42f, 12.50f, 21.21f, 1.0f, R.drawable.wheel_side_0},
            {2, 79.43f, 72.73f, 12.50f, 21.21f, 1.0f, R.drawable.wheel_side_1},
            {3, 7.43f, 61.12f, 11.79f, 20.00f, 0.682f, R.drawable.wheel_r34_0},
            {3, 43.21f, 70.06f, 13.39f, 22.73f, 0.6f, R.drawable.wheel_r34_1},
    };

    private final ImageView[] poseViews = new ImageView[4];
    private final List<View>[] lightViews = new List[4];
    private final List<View>[] wheelBoxes = new List[4];
    private final List<ImageView> wheelImgs = new ArrayList<>();
    private final FrameLayout floater;
    private int pose = 0;
    private boolean lights = true;

    public CarView(Context c) {
        super(c);
        setClipChildren(false);
        setClipToPadding(false);
        for (int i = 0; i < 4; i++) { lightViews[i] = new ArrayList<>(); wheelBoxes[i] = new ArrayList<>(); }

        // soft shadow under the car
        View shadow = new View(c);
        shadow.setBackground(Ui.glowDot(0xCC000000));
        addView(shadow, Ui.at(70, 230, 300, 26));

        floater = new FrameLayout(c);
        floater.setClipChildren(false);
        addView(floater, new LayoutParams(Ui.px(W), Ui.px(H)));

        for (float[] p : POOLS) add(new PoolView(c), p, (int) p[0]);
        for (int i = 0; i < 4; i++) {
            ImageView iv = new ImageView(c);
            iv.setImageResource(POSES[i]);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            iv.setAlpha(i == 0 ? 1f : 0f);
            poseViews[i] = iv;
            floater.addView(iv, new LayoutParams(Ui.px(W), Ui.px(H)));
        }
        for (Object[] w : WHEELS) {
            FrameLayout box = new FrameLayout(c);
            ImageView img = new ImageView(c);
            img.setImageResource((Integer) w[6]);
            img.setScaleType(ImageView.ScaleType.FIT_XY);
            box.addView(img, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            int poseIdx = (Integer) w[0];
            float[] r = {poseIdx, (Float) w[1], (Float) w[2], (Float) w[3], (Float) w[4]};
            add(box, r, -1);
            box.setScaleX((Float) w[5]);
            box.setAlpha(poseIdx == 0 ? 1f : 0f);
            wheelBoxes[poseIdx].add(box);
            wheelImgs.add(img);
        }
        for (float[] g : GLOWS) {
            View v = new View(c);
            v.setBackground(Ui.glowDot((int) g[5]));
            add(v, g, (int) g[0]);
        }
        for (float[] k : CONES) {
            ConeView v = new ConeView(c);
            add(v, k, (int) k[0]);
            int wpx = Ui.px(k[3] / 100f * W), hpx = Ui.px(k[4] / 100f * H);
            v.setPivotX(wpx);
            v.setPivotY(hpx / 2f);
            v.setRotation(k[5]);
        }
        applyLights(false);

        // gentle float
        ValueAnimator fl = ValueAnimator.ofFloat(0, 1);
        fl.setDuration(3200);
        fl.setRepeatCount(ValueAnimator.INFINITE);
        fl.setRepeatMode(ValueAnimator.REVERSE);
        fl.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        fl.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            floater.setTranslationY(-Ui.px(5) * f);
            shadow.setScaleX(1 - 0.06f * f);
            shadow.setAlpha(0.7f - 0.15f * f);
        });
        fl.start();
    }

    /** Add a view at a %-based rect; lightPose >= 0 registers it as a light for that pose. */
    private void add(View v, float[] r, int lightPose) {
        LayoutParams lp = new LayoutParams(Ui.px(r[3] / 100f * W), Ui.px(r[4] / 100f * H));
        lp.leftMargin = Ui.px(r[1] / 100f * W);
        lp.topMargin = Ui.px(r[2] / 100f * H);
        floater.addView(v, lp);
        if (lightPose >= 0) lightViews[lightPose].add(v);
    }

    public int getPose() { return pose; }
    public boolean lightsOn() { return lights; }

    public void setPose(int p, boolean animate) {
        p = ((p % 4) + 4) % 4;
        int dir = p > pose ? 1 : -1;
        pose = p;
        for (int i = 0; i < 4; i++) {
            boolean on = i == pose;
            ImageView v = poseViews[i];
            if (animate) {
                if (on) v.setTranslationX(Ui.px(24) * dir);
                v.animate().alpha(on ? 1f : 0f).translationX(on ? 0 : -Ui.px(24) * dir)
                        .scaleX(on ? 1f : .97f).scaleY(on ? 1f : .97f).setDuration(450)
                        .setInterpolator(new DecelerateInterpolator()).start();
            } else {
                v.setAlpha(on ? 1f : 0f);
            }
            for (View w : wheelBoxes[i]) w.animate().alpha(on ? 1f : 0f).setDuration(animate ? 450 : 0).start();
        }
        applyLights(animate);
    }

    public void nextPose() { setPose(pose + 1, true); }
    public void prevPose() { setPose(pose + 3, true); }

    public void setLights(boolean on, boolean spinWheels) {
        boolean turnedOn = on && !lights;
        lights = on;
        applyLights(true);
        if (turnedOn && spinWheels) spin();
    }

    public void toggleLights() { setLights(!lights, true); }

    private void applyLights(boolean animate) {
        for (int i = 0; i < 4; i++) {
            float target = (lights && i == pose) ? .85f : 0f;
            for (View v : lightViews[i]) {
                if (animate) v.animate().alpha(target).setDuration(500).start();
                else v.setAlpha(target);
            }
        }
    }

    /** One quick 3-turn spin that slows to a stop exactly where it started (6 spokes). */
    private void spin() {
        for (ImageView img : wheelImgs) {
            img.setRotation(0);
            img.animate().rotation(1080).setDuration(1600)
                    .setInterpolator(new PathInterpolator(.3f, .55f, .25f, 1f))
                    .withEndAction(() -> img.setRotation(0)).start();
        }
    }

    /** Very soft lime glow on the road: no hard edge, fades out in every direction. */
    static class PoolView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        PoolView(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            float r = w / 2f;
            p.setShader(new android.graphics.RadialGradient(0, 0, r,
                    new int[]{0x66A8FF3E, 0x40A8FF3E, 0x1AA8FF3E, 0x08A8FF3E, 0x00A8FF3E},
                    new float[]{0f, .3f, .6f, .82f, 1f}, Shader.TileMode.CLAMP));
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            c.save();
            c.translate(w / 2f, h / 2f);
            c.scale(1f, h / w); // squash the circle into a flat ellipse on the ground
            c.drawCircle(0, 0, w / 2f, p);
            c.restore();
        }
    }

    /** Soft lime beam of light from a fog lamp. */
    static class ConeView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        ConeView(Context c) {
            super(c);
            p.setMaskFilter(new BlurMaskFilter(Ui.px(7), BlurMaskFilter.Blur.NORMAL));
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            p.setShader(new LinearGradient(w, 0, 0, 0, new int[]{0x6BA8FF3E, 0x1FA8FF3E, 0x00A8FF3E},
                    new float[]{0f, .55f, 1f}, Shader.TileMode.CLAMP));
            path.reset();
            path.moveTo(w, h * .38f);
            path.lineTo(w, h * .62f);
            path.lineTo(0, h);
            path.lineTo(0, 0);
            path.close();
        }

        @Override
        protected void onDraw(Canvas c) { c.drawPath(path, p); }
    }
}
