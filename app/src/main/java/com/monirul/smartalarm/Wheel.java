package com.monirul.smartalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.OverScroller;

/** A smooth number wheel for choosing the time. */
final class Wheel extends View {
    interface Changed { void to(int index); }
    private final String[] items; private final boolean loop; private final Changed cb; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final OverScroller sc; private VelocityTracker vt; private float pos, lastY, moved; private int last; private final float rowH;

    Wheel(Context c, String[] items, int start, boolean loop, String says, Changed cb) {
        super(c); this.items = items; this.loop = loop; this.cb = cb; pos = last = start; sc = new OverScroller(c); rowH = Ui.dp(c, 58);
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Ui.SEMI); setContentDescription(says); setFocusable(true);
    }
    private int wrap(int i) { int n = items.length; return loop ? ((i % n) + n) % n : Math.max(0, Math.min(n - 1, i)); }

    @Override protected void onDraw(Canvas g) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f; int near = Math.round(pos);
        for (int i = near - 2; i <= near + 2; i++) {
            if (!loop && (i < 0 || i >= items.length)) continue;
            float d = i - pos, a = Math.max(0, 1 - Math.abs(d) / 2.1f), s = 1 - Math.min(1, Math.abs(d)) * .38f;
            p.setTextSize(Ui.dp(getContext(), items[0].length() > 1 && Character.isLetter(items[0].charAt(0)) ? 26 : 44) * s);
            p.setColor(Ui.mix(Ui.dim, Ui.text, Math.max(0, 1 - Math.abs(d)))); p.setAlpha((int) (255 * a * a));
            g.drawText(items[wrap(i)], cx, cy + d * rowH - (p.ascent() + p.descent()) / 2, p);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: getParent().requestDisallowInterceptTouchEvent(true); sc.forceFinished(true); vt = VelocityTracker.obtain(); vt.addMovement(e); lastY = e.getY(); moved = 0; return true;
            case MotionEvent.ACTION_MOVE: vt.addMovement(e); float dy = e.getY() - lastY; lastY = e.getY(); moved += Math.abs(dy); move(pos - dy / rowH); return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                if (vt == null) return true;
                vt.addMovement(e); vt.computeCurrentVelocity(1000); float v = -vt.getYVelocity(); vt.recycle(); vt = null;
                float to = pos;
                if (moved < Ui.dp(getContext(), 8)) { to = pos + Math.round((e.getY() - getHeight() / 2f) / rowH); performClick(); }
                else to = pos + Math.max(-14, Math.min(14, v / rowH * .22f));
                settle(Math.round(loop ? to : Math.max(0, Math.min(items.length - 1, to)))); return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { super.performClick(); return true; }
    private void settle(int to) { int a = (int) (pos * 1000); sc.startScroll(0, a, 0, to * 1000 - a, 320); postInvalidateOnAnimation(); }
    @Override public void computeScroll() { if (sc.computeScrollOffset()) { move(sc.getCurrY() / 1000f); postInvalidateOnAnimation(); } }
    private void move(float to) {
        pos = loop ? to : Math.max(0, Math.min(items.length - 1, to)); int i = wrap(Math.round(pos));
        if (i != last) { last = i; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); cb.to(i); } invalidate();
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) {
        super.onInitializeAccessibilityNodeInfo(i); i.setClassName("android.widget.SeekBar"); i.setText(items[last]); i.setScrollable(true);
        i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }
    @Override public boolean performAccessibilityAction(int a, Bundle b) {
        if (a == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) { move(Math.round(pos) + 1); return true; }
        if (a == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) { move(Math.round(pos) - 1); return true; }
        return super.performAccessibilityAction(a, b);
    }
}
