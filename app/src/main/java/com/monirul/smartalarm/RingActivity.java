package com.monirul.smartalarm;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Date;

/** Full-screen alarm, shown over the lock screen. */
public final class RingActivity extends Activity {
    static boolean visible;
    @SuppressLint("StaticFieldLeak") private static RingActivity self;

    private final Handler h = new Handler(Looper.getMainLooper());
    private FrameLayout root; private LinearLayout page; private Missions mission; private Alarm shown; private boolean finished; private int waits;

    static Intent intent(Context c) { return new Intent(c, RingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION | Intent.FLAG_ACTIVITY_SINGLE_TOP); }
    static void serviceEnded() { if (self != null && !self.finished) self.finishAndRemoveTask(); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        self = this;
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        Ui.load(this, 1);
        root = new FrameLayout(this);
        setContentView(root);
        begin();
    }

    /** The service may still be starting; wait for it a moment. */
    private void begin() {
        RingService s = RingService.self;
        if (s == null || s.alarm == null) {
            if (++waits > 25) { finishAndRemoveTask(); return; }
            if (waits == 1 && new Store(this).ringing() != null) RingService.resume(this);
            h.postDelayed(this::begin, 120); return;
        }
        shown = s.alarm.copy();
        if (visible) s.screen(true);
        root.addView(Scenes.of(this, shown, true), new FrameLayout.LayoutParams(-1, -1));
        View shade = Scenes.shade(this); root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        page = Ui.col(this); root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        page.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()); v.setPadding(i.left, i.top, i.right, i.bottom); }
            else v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in; });
        ringing();
    }

    private TextView center(CharSequence s, float sp, int color, android.graphics.Typeface f) { TextView t = Ui.text(this, s, sp, color, f); t.setGravity(Gravity.CENTER); t.setShadowLayer(14, 0, 2, 0x80000000); return t; }

    private void ringing() {
        closeMission(); page.removeAllViews();
        RingService s = RingService.self; if (s == null || s.alarm == null) { finishAndRemoveTask(); return; }
        TextView date = center("", 17, 0xFFFFFFFF, Ui.SEMI), time = center("", 76, 0xFFFFFFFF, Ui.BOLD);
        page.addView(date, Ui.fill(this, 56)); page.addView(time, Ui.fill(this, 10));
        Runnable clock = new Runnable() { @Override public void run() { Date d = new Date(); String t = DateFormat.format(DateFormat.is24HourFormat(RingActivity.this) ? "HH:mm" : "h:mm", d).toString(); if (!t.contentEquals(time.getText())) { time.setText(t); date.setText(DateFormat.format("EEEE, d MMMM", d)); } if (time.isAttachedToWindow() || time.getParent() != null) h.postDelayed(this, 1000); } };
        clock.run();
        if (!shown.label.isEmpty()) page.addView(center(shown.label, 21, 0xFFFFFFFF, Ui.SEMI), Ui.fill(this, 12));
        page.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        if (s.canSnooze()) {
            TextView z = Ui.button(this, "Snooze " + shown.snoozeMin + " min  (" + (shown.snoozeMax - s.snoozes) + " left)", 0x66000000, 0xFFFFFFFF, () -> { if (RingService.self != null) RingService.self.snooze(); });
            page.addView(z, side(0));
        }
        java.util.List<int[]> plan = shown.plan(); boolean none = true; for (int[] m : plan) none &= m[0] == Kinds.OFF; boolean off = none;
        String go = off ? "Stop alarm" : plan.size() > 1 ? "Start " + plan.size() + " missions" : "Start mission: " + Kinds.NAME[shown.mission];
        TextView stop = Ui.button(this, go, Ui.AMBER, Ui.INDIGO, () -> { if (off) won(); else play(); }); stop.setTextSize(18); stop.setMinHeight(Ui.dp(this, 68));
        page.addView(stop, side(12)); page.addView(Ui.gap(this, 28));
    }
    private LinearLayout.LayoutParams side(int top) { LinearLayout.LayoutParams p = Ui.fill(this, top); p.leftMargin = p.rightMargin = Ui.dp(this, 20); return p; }

    private final Runnable idle = this::ringing;

    private void play() {
        page.removeAllViews();
        page.setBackgroundColor(0xB3080620);
        page.addView(Ui.iconButton(this, R.drawable.ic_back, 0xFFFFFFFF, "Back to alarm", () -> { page.setBackground(null); ringing(); }), Ui.lp(this, 48, 48, 4));
        active();
        mission = new Missions(this, shown, shown.plan(), new Missions.Host() { @Override public void silent() { if (RingService.self != null) RingService.self.mute(); } @Override public void active() { RingActivity.this.active(); } @Override public void done() { h.post(RingActivity.this::won); } });
        page.addView(mission.view, new LinearLayout.LayoutParams(-1, 0, 1));
    }
    /** Quiet while working on the mission; full sound and the alarm screen come back after a while of nothing. */
    private void active() { if (RingService.self != null) RingService.self.hush(); h.removeCallbacks(idle); long wait = 45_000; for (int[] m : shown.plan()) for (int k : Kinds.IN[2]) if (m[0] == k) wait = 180_000; h.postDelayed(idle, wait); }
    private void closeMission() { h.removeCallbacks(idle); if (page != null) page.setBackground(null); if (mission != null) { mission.close(); mission = null; } }

    private void won() {
        if (finished) return;
        finished = true; closeMission();
        if (RingService.self != null) RingService.self.finish(false);
        page.removeAllViews(); page.setGravity(Gravity.CENTER_HORIZONTAL);
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        page.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        page.addView(center(hour < 12 ? "Good morning!" : hour < 17 ? "Good afternoon!" : "Good evening!", 36, 0xFFFFFFFF, Ui.BOLD), Ui.fill(this, 0));
        page.addView(center("You're up. Have a great day.", 17, 0xFFFFFFFF, Ui.REG), Ui.fill(this, 12));
        page.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        page.addView(Ui.button(this, "Close", Ui.AMBER, Ui.INDIGO, this::finishAndRemoveTask), side(0)); page.addView(Ui.gap(this, 28));
        h.postDelayed(this::finishAndRemoveTask, 30_000);
    }

    private void back() { if (finished) finishAndRemoveTask(); else if (mission != null) ringing(); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { back(); }
    /** Volume keys must not silence the alarm. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode(); if (!finished && (k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_MUTE)) return true;
        return super.dispatchKeyEvent(e);
    }
    @Override protected void onStart() { super.onStart(); visible = true; if (shown != null && RingService.self != null) RingService.self.screen(true); }
    @Override protected void onStop() { super.onStop(); visible = false; if (finished) finishAndRemoveTask(); else if (RingService.self != null) RingService.self.screen(false); }
    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); if (mission != null) mission.close(); if (self == this) self = null; super.onDestroy(); }
}
