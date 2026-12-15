package com.froglauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.MaskFilter;
import android.graphics.BlurMaskFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** The pet frog, drawn in code (no images) so it stays light. Three moods:
 *  AWAKE (breathes, blinks, looks around), NAP (eyes shut, slow breathing, "zu zu Zu"),
 *  DANCE (sways to the music, happy eyes, music notes). Tap = hop (done by the parent). */
public class FrogView extends View {
    public static final int AWAKE = 0, NAP = 1, DANCE = 2;

    private int mode = AWAKE;
    private final long start = SystemClock.uptimeMillis();
    private long hopStart = -1;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    private static final int BODY_HI = 0xFFD6F5DF, BODY = 0xFF8FD6A8, BODY_LO = 0xFF3F7F58;
    private int accent = 0xFF8FD6A8;

    private final Shader shLegL, shLegR, shBody, shBelly, shHead, shBumpL, shBumpR, shEyeL, shEyeR;
    private final MaskFilter shadowBlur = new BlurMaskFilter(6, BlurMaskFilter.Blur.NORMAL);

    public FrogView(Context c) {
        super(c);
        shLegL = bodyShader(62, 168, 32, 22);
        shLegR = bodyShader(178, 168, 32, 22);
        shBody = bodyShader(120, 140, 68, 54);
        shBelly = new RadialGradient(120, 146, 40, new int[]{0xFFF7FBEF, 0xFFCFE3BD}, null, Shader.TileMode.CLAMP);
        shHead = bodyShader(120, 100, 64, 42);
        shBumpL = bodyShader(82, 70, 27, 27);
        shBumpR = bodyShader(158, 70, 27, 27);
        shEyeL = new RadialGradient(76, 63, 22, new int[]{0xFF3A3F3C, 0xFF050605}, null, Shader.TileMode.CLAMP);
        shEyeR = new RadialGradient(152, 63, 22, new int[]{0xFF3A3F3C, 0xFF050605}, null, Shader.TileMode.CLAMP);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        shadow.setColor(0x8C000000);
        textP.setFakeBoldText(true);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void setMode(int m) { if (m != mode) { mode = m; invalidate(); } }
    public int getMode() { return mode; }
    public void setAccent(int c) { accent = c; }

    public void hop() { hopStart = SystemClock.uptimeMillis(); invalidate(); }

    private static Shader bodyShader(float cx, float cy, float rx, float ry) {
        // highlight up-left, like light from above
        return new RadialGradient(cx - rx * 0.24f, cy - ry * 0.44f, Math.max(rx, ry) * 1.6f,
                new int[]{BODY_HI, BODY, BODY_LO}, new float[]{0f, .45f, 1f}, Shader.TileMode.CLAMP);
    }

    private void ellipse(Canvas c, float cx, float cy, float rx, float ry, Shader s, int color) {
        if (s != null) { fill.setColor(0xFF000000); fill.setShader(s); } else { fill.setShader(null); fill.setColor(color); }
        r.set(cx - rx, cy - ry, cx + rx, cy + ry);
        c.drawOval(r, fill);
    }

    private void arc(Canvas c, float x1, float y1, float qx, float qy, float x2, float y2, int color, float w) {
        path.reset();
        path.moveTo(x1, y1);
        path.quadTo(qx, qy, x2, y2);
        stroke.setColor(color);
        stroke.setStrokeWidth(w);
        c.drawPath(path, stroke);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w == 0) return;
        long now = SystemClock.uptimeMillis();
        float t = (now - start) / 1000f;

        // fit the 240x210 drawing into the view, bottom-centred
        float s = Math.min(w / 240f, h / 210f);
        c.save();
        c.translate((w - 240 * s) / 2f, h - 210 * s);
        c.scale(s, s);

        // hop
        float hopY = 0;
        if (hopStart > 0) {
            float ht = (now - hopStart) / 600f;
            if (ht >= 1) hopStart = -1;
            else hopY = ht < .35f ? -26f * (float) Math.sin(ht / .35f * Math.PI / 2)
                    : -26f * (float) Math.cos((ht - .35f) / .25f * Math.PI / 2) * (ht < .6f ? 1 : 0);
        }

        // shadow
        shadow.setMaskFilter(shadowBlur);
        r.set(42, 186 + Math.min(0, hopY) * -0.05f, 198, 206);
        c.drawOval(r, shadow);
        shadow.setMaskFilter(null);

        c.save();
        c.translate(0, hopY);

        // dance sway / bob
        if (mode == DANCE) {
            float p = (t % 0.9f) / 0.9f;
            float ang = (float) Math.sin(p * Math.PI * 2) * -7f;
            float bob = -10f * (float) Math.abs(Math.sin(p * Math.PI * 2));
            c.translate(0, bob);
            c.rotate(ang, 120, 200);
        }

        // breathing
        float period = mode == NAP ? 4.5f : 3f;
        float amp = mode == NAP ? 1f : .5f;
        float b = (float) (0.5 - 0.5 * Math.cos(t / period * Math.PI * 2));
        c.scale(1 + 0.012f * amp * b * 2, 1 + 0.03f * amp * b * 2, 120, 200);

        // legs, body, belly, feet
        ellipse(c, 62, 168, 32, 22, shLegL, 0);
        ellipse(c, 178, 168, 32, 22, shLegR, 0);
        ellipse(c, 120, 140, 68, 54, shBody, 0);
        fill.setColor(0xFF000000);
        fill.setShader(shBelly);
        r.set(78, 122, 162, 190);
        c.drawOval(r, fill);
        ellipse(c, 88, 190, 17, 7, null, 0xFF6FBF8C);
        ellipse(c, 152, 190, 17, 7, null, 0xFF6FBF8C);
        // head + eye bumps
        ellipse(c, 120, 100, 64, 42, shHead, 0);
        ellipse(c, 82, 70, 27, 27, shBumpL, 0);
        ellipse(c, 158, 70, 27, 27, shBumpR, 0);
        // cheeks
        ellipse(c, 78, 106, 11, 6, null, 0x73FF8FA3);
        ellipse(c, 162, 106, 11, 6, null, 0x73FF8FA3);

        // mouth
        if (mode == DANCE) arc(c, 98, 116, 120, 136, 142, 116, 0xFF2F6B47, 3);
        else if (mode == NAP) arc(c, 110, 122, 120, 126, 130, 122, 0xFF2F6B47, 3);
        else arc(c, 100, 118, 120, 130, 140, 118, 0xFF2F6B47, 3);

        // eyes
        if (mode == AWAKE) {
            float bp = (t % 4.6f) / 4.6f;
            float lid = (bp > .93f && bp < .97f) ? .08f : 1f;
            float lt = (t % 7f) / 7f;
            float lx = lt < .3f ? 0 : lt < .6f ? 4 : lt < .9f ? -3 : 0;
            c.save();
            c.scale(1, lid, 120, 70);
            fill.setColor(0xFF000000);
            fill.setShader(shEyeL);
            c.drawCircle(82, 70, 18, fill);
            fill.setShader(shEyeR);
            c.drawCircle(158, 70, 18, fill);
            fill.setShader(null);
            fill.setColor(Color.WHITE);
            c.drawCircle(76 + lx, 63, 6, fill);
            c.drawCircle(152 + lx, 63, 6, fill);
            fill.setColor(0xB3FFFFFF);
            c.drawCircle(88 + lx, 77, 2.5f, fill);
            c.drawCircle(164 + lx, 77, 2.5f, fill);
            c.restore();
        } else if (mode == NAP) {
            arc(c, 68, 72, 82, 82, 96, 72, 0xFF2F6B47, 3.5f);
            arc(c, 144, 72, 158, 82, 172, 72, 0xFF2F6B47, 3.5f);
        } else {
            arc(c, 68, 76, 82, 60, 96, 76, 0xFF14301F, 4);
            arc(c, 144, 76, 158, 60, 172, 76, 0xFF14301F, 4);
        }
        c.restore(); // hop

        // floating "zu zu Zu" or music notes
        if (mode == NAP) {
            // each letter rises from the same spot, one after another, so they never stack
            floatZ(c, "zu", 18, t, 0f);
            floatZ(c, "zu", 22, t, 1.2f);
            floatZ(c, "Zu", 27, t, 2.4f);
        } else if (mode == DANCE) {
            floatText(c, "♪", 26, 80, 28, t, 0f, 2.4f);
            floatText(c, "♫", 196, 60, 28, t, .8f, 2.4f);
            floatText(c, "♪", 40, 40, 28, t, 1.6f, 2.4f);
        }
        c.restore();

        if (isShown()) postInvalidateOnAnimation();
    }

    private void floatZ(Canvas c, String s, float size, float t, float delay) {
        if (t < delay) return;
        float dur = 3.6f, p = ((t - delay) % dur) / dur;
        float a = p < .15f ? p / .15f : (p > .7f ? 1 - (p - .7f) / .3f : 1f);
        textP.setColor(accent);
        textP.setAlpha(Math.round(255 * Math.max(0, a)));
        textP.setTextSize(size);
        c.drawText(s, 176 + 34 * p, 74 - 96 * p, textP);
    }

    private void floatText(Canvas c, String s, float x, float y, float size, float t, float delay, float dur) {
        float p = ((t - delay) % dur + dur) % dur / dur;
        if (t < delay) return;
        float a = p < .25f ? p / .25f : 1 - (p - .25f) / .75f;
        textP.setColor(accent);
        textP.setAlpha(Math.round(255 * Math.max(0, a)));
        textP.setTextSize(size);
        c.drawText(s, x + 14 * p, y - 36 * p, textP);
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) invalidate();
    }
}
