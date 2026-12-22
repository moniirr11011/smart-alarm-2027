package com.monirul.smartalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewOutlineProvider;

import java.util.Random;

/** Moving alarm wallpapers, drawn live by code: no image files and nobody else's pictures. */
final class Scenes extends View {
    static final int SUNRISE = 0, NIGHT = 1, PLAIN = 2, NEWYEAR = 3, AURORA = 4, OCEAN = 5, SIREN = 6, CITY = 7;
    static final int PHOTO = 100;
    static final String[] NAME = {"Sunrise", "Starry night", "Plain dark", "New Year 2027", "Northern lights", "Calm ocean", "Red alert", "Night city",
            "Snowy night", "Christmas tree", "Lanterns", "Hot-air balloons", "Planet Earth", "Ringed planet", "Shooting stars", "Full moon", "Rainy day", "Misty forest", "Desert walk", "Cherry blossom", "Mountain lake",
            "Sleepy cat", "Morning chick", "Panda", "Happy clock", "Penguins", "Wake up!", "One alarm", "Your year 2027", "Get up", "Digital clock", "Warning", "Rose dawn", "Mint morning", "Golden hour"};
    static final String[] GROUP = {"New for 2027", "Cute", "Motivation", "Loud wake-up", "Nature", "Space", "Festive", "Simple"};
    static final int[][] IN = {{3, 28, 11, 27}, {21, 23, 22, 25, 24}, {26, 29, 27, 28}, {30, 6, 31, 26}, {0, 19, 20, 4, 5, 17, 16, 18}, {1, 12, 13, 15, 14}, {9, 8, 10, 3}, {2, 32, 33, 34, 7}};
    private static final int FREE = bits(0, 1, 2, 3, 8, 11, 12, 16, 21, 22, 24, 26, 27, 30);
    private static int bits(int... v) { int b = 0; for (int i : v) if (i < 32) b |= 1 << i; return b; }
    static boolean pro(int k) { return k != PHOTO && k != 32 && k != 33 && (k >= 32 || (FREE & 1 << k) == 0); }
    static int proCount() { int n = 0; for (int i = 0; i < NAME.length; i++) if (pro(i)) n++; return n; }
    static String name(int k) { return k == PHOTO ? "My photo" : NAME[k]; }

    /** The face behind an alarm: a drawn one, or the person's own photo. */
    static View of(Context c, Alarm a, boolean live) {
        if (a.scene != PHOTO) return new Scenes(c, a.scene, live);
        android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(Own.file(c, a.photo).getPath());
        if (b == null) return new Scenes(c, SUNRISE, live);
        android.widget.ImageView i = new android.widget.ImageView(c); i.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); i.setImageBitmap(b); return i;
    }
    /** Darkens the top a little so the white time is readable on bright faces. */
    static View shade(Context c) {
        View v = new View(c); v.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x8A000000, 0x2E000000, 0x10000000, 0x2E000000})); return v;
    }

    private final int kind; private final boolean live;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), sky = new Paint(), glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path(); private final float[] rnd = new float[480]; private final Faces faces;

    Scenes(Context c, int kind, boolean live) { super(c); this.kind = kind; this.live = live && android.animation.ValueAnimator.areAnimatorsEnabled(); Random r = new Random(7 + kind); for (int i = 0; i < rnd.length; i++) rnd[i] = r.nextFloat(); faces = new Faces(rnd, Ui.BOLD); }

    void rounded(int dp) {
        setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Ui.dp(v.getContext(), dp)); } });
    }

    private static final int[][] SKY = {
            {0xFF241A6B, 0xFF7B3FA6, 0xFFFF7A59, 0xFFFFC466}, {0xFF070720, 0xFF15144A, 0xFF2C2370, 0xFF3D2F86}, {0xFF0B0A1C, 0xFF0B0A1C, 0xFF100E28, 0xFF14112F},
            {0xFF0B0830, 0xFF1B1464, 0xFF3B1F86, 0xFF6A2B8F}, {0xFF04101F, 0xFF072A3A, 0xFF0B3A44, 0xFF061822}, {0xFF123C69, 0xFF2D7FA8, 0xFF8ED0D3, 0xFFF7D9A8},
            {0xFF2A0008, 0xFF5E0010, 0xFF3A0009, 0xFF140004}, {0xFF0A0A2A, 0xFF251C63, 0xFF6B2C7E, 0xFFE06A5B}};

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        sky.setShader(new LinearGradient(0, 0, 0, h, kind < 8 ? SKY[kind] : Faces.SKY[kind - 8], new float[]{0, .4f, .75f, 1}, Shader.TileMode.CLAMP));
        float r = w * .75f;
        int g = kind == SUNRISE ? 0xFFFFE3A0 : kind == SIREN ? 0xFFFF2A2A : 0;
        glow.setShader(g == 0 ? null : new RadialGradient(0, 0, r, new int[]{g, (g & 0xFFFFFF) | 0x66000000, g & 0xFFFFFF}, new float[]{0, .35f, 1}, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), t = live ? (SystemClock.uptimeMillis() % 3_600_000L) / 1000f : 1.35f;
        if (w == 0) return;
        c.drawRect(0, 0, w, h, sky);
        switch (kind) {
            case SUNRISE: {
                float k = live ? Math.min(1, .35f + (float) (.5 - .5 * Math.cos(t * .25)) * .65f) : .7f, y = h * (.80f - .16f * k);
                c.save(); c.translate(w / 2, y); c.drawCircle(0, 0, w * .75f, glow); c.restore();
                p.setColor(0xFFFFF0C4); c.drawCircle(w / 2, y, w * .15f, p);
                hill(c, w, h, .76f, .045f, 1.3f, 0, 0xFF6C2F86); hill(c, w, h, .83f, .05f, 1.9f, 2, 0xFF3F2071); hill(c, w, h, .91f, .03f, 1.2f, 4, 0xFF1D1450); break;
            }
            case NIGHT: stars(c, w, h, t, 90, 1f); p.setColor(0xFFFFF3D0); c.drawCircle(w * .74f, h * .52f, w * .11f, p); p.setColor(0xFF221C5E); c.drawCircle(w * .69f, h * .505f, w * .098f, p);
                hill(c, w, h, .84f, .05f, 1.5f, 1, 0xFF151147); hill(c, w, h, .92f, .03f, 2.2f, 3, 0xFF0B0930); break;
            case PLAIN: break;
            case NEWYEAR: stars(c, w, h, t, 40, .7f); for (int i = 0; i < 6; i++) burst(c, w, h, t, i);
                p.setTypeface(Ui.BOLD); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(w * .33f); p.setColor(Ui.AMBER); c.drawText("2027", w / 2, h * .74f, p); break;
            case AURORA: stars(c, w, h, t, 60, .8f);
                for (int b = 0; b < 3; b++) for (int i = 0; i < 44; i++) {
                    float x = w * i / 43f, y = h * (.52f + .07f * b) + (float) (Math.sin(i * .22 + t * .5 + b * 2) * h * .06f), l = h * (.16f + .10f * (float) Math.sin(i * .5 + t * .9 + b));
                    p.setColor(Color.argb((int) (46 + 30 * Math.sin(i * .37 + t + b)), b == 2 ? 150 : 60, b == 2 ? 110 : 240, b == 2 ? 255 : 175)); p.setStrokeWidth(w / 30); p.setStrokeCap(Paint.Cap.ROUND); c.drawLine(x, y, x, y - l, p); }
                hill(c, w, h, .88f, .05f, 2.1f, 5, 0xFF020A12); break;
            case OCEAN: p.setColor(0xFFFFF4D8); c.drawCircle(w * .5f, h * .56f, w * .1f, p);
                for (int i = 0; i < 6; i++) wave(c, w, h, .60f + i * .065f, t, i); break;
            case SIREN: {
                float a = t * 5; c.save(); c.translate(w / 2 + (float) Math.sin(a) * w * .3f, h * .6f); glow.setAlpha((int) (150 + 100 * Math.sin(a * 2))); c.drawCircle(0, 0, w * .75f, glow); c.restore();
                float r = w * .15f; p.setColor(0xFFFF4B4B); c.drawArc(w / 2 - r, h * .6f - r, w / 2 + r, h * .6f + r, 180, 180, true, p); p.setColor(0xFF1A0306); c.drawRoundRect(w / 2 - r * 1.3f, h * .6f, w / 2 + r * 1.3f, h * .6f + r * .42f, r * .12f, r * .12f, p);
                p.setColor(0xCCFFFFFF); c.drawRoundRect(w / 2 + (float) Math.sin(a) * r * .55f - r * .1f, h * .6f - r * .7f, w / 2 + (float) Math.sin(a) * r * .55f + r * .1f, h * .6f - r * .12f, r * .1f, r * .1f, p); break;
            }
            case CITY: stars(c, w, h, t, 45, .7f);
                for (int l = 0; l < 2; l++) for (int i = 0; i < 9; i++) {
                    float bw = w / 8f, x = i * bw - (l == 0 ? bw / 2 : 0), top = h * ((l == 0 ? .58f : .70f) + .16f * rnd[i + l * 20]); p.setColor(l == 0 ? 0xFF2B1C5C : 0xFF120D33); c.drawRect(x, top, x + bw * .92f, h, p);
                    if (l == 1) for (int j = 0; j < 27; j++) { float on = rnd[(i * 27 + j + 40) % 480]; if (on > .5f) { p.setColor(on > .5f + .45f * (float) Math.abs(Math.sin(t * .15 + j)) ? 0xFFFFC765 : 0xFF8A5A6E); float q = bw * .16f; c.drawRect(x + bw * .14f + j % 3 * bw * .25f, top + q + (j / 3) * q * 2, x + bw * .14f + j % 3 * bw * .25f + q, top + q * 2 + (j / 3) * q * 2, p); } } }
                break;
            default: faces.draw(kind, c, w, h, t);
        }
        if (live) postInvalidateDelayed(33);
    }

    private void stars(Canvas c, float w, float h, float t, int n, float s) {
        for (int i = 0; i < n; i++) { p.setColor(0xFFFFFFFF); p.setAlpha((int) (90 + 150 * Math.abs(Math.sin(t * (.4 + rnd[i * 3]) + i)))); c.drawCircle(rnd[i * 3 + 1] * w, rnd[i * 3 + 2] * h * .8f, w * (.0022f + .0034f * rnd[i * 3]) * s, p); }
        p.setAlpha(255);
    }
    private void hill(Canvas c, float w, float h, float y, float a, float f, float ph, int col) {
        path.rewind(); path.moveTo(0, h); for (int i = 0; i <= 40; i++) path.lineTo(w * i / 40f, h * (y + a * (float) (Math.sin(i / 40f * Math.PI * 2 * f + ph) * .7 + Math.sin(i / 40f * 9 + ph * 2) * .3))); path.lineTo(w, h); path.close(); p.setColor(col); c.drawPath(path, p);
    }
    private void wave(Canvas c, float w, float h, float y, float t, int k) {
        path.rewind(); path.moveTo(0, h); for (int i = 0; i <= 40; i++) path.lineTo(w * i / 40f, h * (y + .012f * (float) Math.sin(i * .35 + t * (.7 + k * .12) + k * 1.7))); path.lineTo(w, h); path.close(); p.setColor(Ui.mix(0xFF5FB3BF, 0xFF0B2F55, k / 5f)); c.drawPath(path, p);
    }
    private void burst(Canvas c, float w, float h, float t, int i) {
        float cyc = 2.6f, q = (t + i * .87f) / cyc, k = q - (float) Math.floor(q); int seed = ((int) q * 7 + i * 13) % 200;
        float x = w * (.12f + .76f * rnd[seed]), y = h * (.12f + .36f * rnd[seed + 60]), r = w * (.12f + .14f * rnd[seed + 120]) * (float) (1 - Math.pow(1 - k, 3)); int[] cs = {Ui.AMBER, Ui.CORAL, 0xFF8EE3FF, 0xFFFF8AD1};
        p.setColor(cs[(seed + i) % 4]); p.setAlpha((int) (255 * (1 - k)));
        for (int j = 0; j < 22; j++) for (int m = 1; m <= 2; m++) { double a = j * Math.PI / 11; c.drawCircle(x + (float) Math.cos(a) * r * m / 2, y + (float) Math.sin(a) * r * m / 2 + k * k * h * .04f, w * .006f * (1.3f - k), p); }
        p.setAlpha(255);
    }
}
