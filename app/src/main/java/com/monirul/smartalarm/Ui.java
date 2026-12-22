package com.monirul.smartalarm;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colours and small building blocks shared by every screen. */
final class Ui {
    static final int INDIGO = 0xFF1B1464, VIOLET = 0xFF5B2A9D, CORAL = 0xFFFF6B4A, AMBER = 0xFFFFB53D, GREEN = 0xFF27B27A;
    static int bg, card, card2, text, dim, line, accent, accentText;
    static Typeface REG, SEMI, BOLD;

    private Ui() {}

    static void load(Context c, int theme) {
        boolean sys = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean dark = theme == 1 || (theme == 0 && sys);
        if (dark) { bg = 0xFF0F0C29; card = 0xFF1D1942; card2 = 0xFF2B2659; text = 0xFFFFFFFF; dim = 0xFFB4AED6; line = 0xFF332D66; accent = AMBER; accentText = INDIGO; }
        else { bg = 0xFFF6F3FF; card = 0xFFFFFFFF; card2 = 0xFFE9E3FB; text = 0xFF1B1464; dim = 0xFF655E8C; line = 0xFFDCD5F2; accent = VIOLET; accentText = 0xFFFFFFFF; }
        if (REG == null) {
            REG = c.getResources().getFont(R.font.sora_regular);
            SEMI = c.getResources().getFont(R.font.sora_semi);
            BOLD = c.getResources().getFont(R.font.sora_bold);
        }
    }
    static boolean dark() { return bg == 0xFF0F0C29; }

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(Context c, int color, float r) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(c, r)); return d;
    }
    static Drawable press(Context c, int color, float r) {
        return new RippleDrawable(ColorStateList.valueOf(0x33888888), round(c, color, r), round(c, 0xFFFFFFFF, r));
    }

    static TextView text(Context c, CharSequence s, float sp, int color, Typeface f) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setTypeface(f); t.setIncludeFontPadding(false);
        t.setLineSpacing(0, 1.18f); return t;
    }
    static TextView title(Context c, String s) { TextView t = text(c, s, 26, text, BOLD); if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); return t; }
    static TextView body(Context c, CharSequence s) { return text(c, s, 14, dim, REG); }

    static ImageView icon(Context c, int res, int color, int size) {
        ImageView i = new ImageView(c); i.setImageResource(res); i.setColorFilter(color);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(c, size), dp(c, size))); return i;
    }
    static ImageView iconButton(Context c, int res, int color, String says, Runnable r) {
        ImageView i = icon(c, res, color, 48); int p = dp(c, 12); i.setPadding(p, p, p, p); i.setContentDescription(says);
        i.setBackground(press(c, 0, 24)); i.setOnClickListener(v -> r.run()); return i;
    }

    static LinearLayout col(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    static LinearLayout row(Context c) { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    static LinearLayout card(Context c) {
        LinearLayout l = col(c); l.setBackground(round(c, card, 20)); int p = dp(c, 16); l.setPadding(p, p, p, p); return l;
    }
    static LinearLayout.LayoutParams lp(Context c, int w, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w > 0 ? dp(c, w) : w, h > 0 ? dp(c, h) : h); p.topMargin = dp(c, top); return p;
    }
    static LinearLayout.LayoutParams fill(Context c, int top) { return lp(c, -1, -2, top); }
    static LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, -2, 1); }
    static View gap(Context c, int h) { View v = new View(c); v.setLayoutParams(lp(c, 1, h, 0)); return v; }

    static TextView button(Context c, String s, int fill, int ink, Runnable r) {
        TextView b = text(c, s, 16, ink, SEMI); b.setGravity(Gravity.CENTER); b.setBackground(press(c, fill, 18));
        b.setMinHeight(dp(c, 56)); int p = dp(c, 18); b.setPadding(p, dp(c, 8), p, dp(c, 8)); asButton(b); b.setOnClickListener(v -> r.run()); return b;
    }
    static TextView primary(Context c, String s, Runnable r) { return button(c, s, accent, accentText, r); }

    static TextView chip(Context c, String s, boolean on, Runnable r) {
        TextView b = text(c, s, 13, on ? accentText : text, SEMI); b.setGravity(Gravity.CENTER); b.setBackground(press(c, on ? accent : card2, 22));
        b.setMinHeight(dp(c, 44)); int p = dp(c, 14); b.setPadding(p, 0, p, 0); b.setSelected(on); asButton(b); b.setOnClickListener(v -> r.run()); return b;
    }
    static TextView badge(Context c, String s, int fill, int ink) {
        TextView b = text(c, s, 10.5f, ink, BOLD); b.setBackground(round(c, fill, 8)); b.setPadding(dp(c, 7), dp(c, 4), dp(c, 7), dp(c, 4)); b.setMaxLines(1); return b;
    }
    static void asButton(View v) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(h, i); i.setClassName("android.widget.Button"); }
        });
    }

    /** icon | title + detail | trailing view */
    static LinearLayout item(Context c, int icon, int tint, String title, String detail, View end, Runnable r) {
        LinearLayout l = row(c); l.setMinimumHeight(dp(c, 60)); l.setPadding(0, dp(c, 8), 0, dp(c, 8));
        if (icon != 0) {
            FrameLayout f = new FrameLayout(c); f.setBackground(round(c, (tint & 0xFFFFFF) | 0x2E000000, 12));
            ImageView i = icon(c, icon, tint, 22); f.addView(i, new FrameLayout.LayoutParams(dp(c, 22), dp(c, 22), Gravity.CENTER));
            l.addView(f, new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40)));
        }
        LinearLayout t = col(c); t.setPadding(icon != 0 ? dp(c, 14) : 0, 0, dp(c, 10), 0);
        t.addView(text(c, title, 15, text, SEMI));
        if (!TextUtils.isEmpty(detail)) { TextView d = text(c, detail, 12.5f, dim, REG); t.addView(d, fill(c, 5)); }
        l.addView(t, weight());
        if (end != null) l.addView(end);
        if (r != null) { l.setBackground(press(c, 0, 14)); l.setOnClickListener(v -> r.run()); asButton(l); }
        return l;
    }
    static View divider(Context c) { View v = new View(c); v.setBackgroundColor(line); v.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, dp(c, 1)))); return v; }

    static final class Toggle extends View {
        interface On { boolean set(boolean on); }
        private boolean on; private float k; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Toggle(Context c, boolean start, String says, On l) {
            super(c); on = start; k = start ? 1 : 0; setContentDescription(says); setLayoutParams(new LinearLayout.LayoutParams(dp(c, 56), dp(c, 48)));
            setClickable(true); setFocusable(true);
            setOnClickListener(v -> { if (l.set(!on)) { on = !on; ValueAnimator a = ValueAnimator.ofFloat(k, on ? 1 : 0).setDuration(160); a.addUpdateListener(x -> { k = (float) x.getAnimatedValue(); invalidate(); }); a.start(); } });
        }
        @Override protected void onDraw(Canvas g) {
            float u = getResources().getDisplayMetrics().density, w = 50 * u, h = 30 * u, x = getWidth() - w, y = (getHeight() - h) / 2;
            p.setColor(mix(dark() ? 0xFF4A447A : 0xFFC2BADF, accent, k)); g.drawRoundRect(x, y, x + w, y + h, h / 2, h / 2, p);
            p.setColor(k > .5f ? accentText : 0xFFFFFFFF); g.drawCircle(x + h / 2 + k * (w - h), y + h / 2, h / 2 - 4 * u, p);
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(i); i.setClassName("android.widget.Switch"); i.setCheckable(true); i.setChecked(on); }
    }

    static int mix(int a, int b, float k) {
        int r = 0; for (int s = 0; s < 32; s += 8) { int x = a >>> s & 255, y = b >>> s & 255; r |= Math.round(x + (y - x) * k) << s; } return r;
    }

    static void clear(View v) { if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); }
}
