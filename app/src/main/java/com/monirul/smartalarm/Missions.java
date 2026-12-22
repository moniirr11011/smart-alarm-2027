package com.monirul.smartalarm;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** The wake-up missions. Each shows itself inside a box and reports each finished round. */
final class Missions {
    interface Host { void active(); void done(); }

    private final Context c; private final Alarm a; private final Host host; private final FrameLayout box; private final TextView progress;
    private final Random r = new Random(); private int round; private Runnable stop = () -> { };
    final LinearLayout view;

    Missions(Context c, Alarm a, Host host) {
        this.c = c; this.a = a; this.host = host;
        view = Ui.col(c); view.setGravity(Gravity.CENTER_HORIZONTAL);
        progress = Ui.text(c, "", 14, 0xFFFFFFFF, Ui.SEMI); progress.setGravity(Gravity.CENTER); progress.setAlpha(.85f);
        box = new FrameLayout(c);
        view.addView(progress, Ui.fill(c, 0));
        view.addView(box, new LinearLayout.LayoutParams(-1, 0, 1));
        next();
    }

    static boolean canShake(Context c) { return c.getSystemService(SensorManager.class).getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null; }

    void close() { stop.run(); stop = () -> { }; }

    private void next() {
        close();
        int kind = a.mission == Alarm.SHAKE && !canShake(c) ? Alarm.MATH : a.mission;
        int total = kind == Alarm.SHAKE ? 1 : Math.max(1, a.rounds);
        if (round >= total) { host.done(); return; }
        progress.setText(total == 1 ? Alarm.MISSION[kind] : Alarm.MISSION[kind] + "  " + (round + 1) + " of " + total);
        box.removeAllViews();
        switch (kind) {
            case Alarm.MATH: math(); break;
            case Alarm.SHAKE: shake(); break;
            case Alarm.TYPING: typing(); break;
            case Alarm.MEMORY: memory(); break;
            case Alarm.ORDER: order(); break;
            default: host.done();
        }
    }
    private void won() { round++; next(); }

    private LinearLayout page() {
        LinearLayout l = Ui.col(c); l.setGravity(Gravity.CENTER); int p = Ui.dp(c, 20); l.setPadding(p, 0, p, p);
        box.addView(l, new FrameLayout.LayoutParams(-1, -1)); return l;
    }
    private void wrong(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        v.animate().translationX(Ui.dp(c, 12)).setDuration(50).withEndAction(() -> v.animate().translationX(-Ui.dp(c, 12)).setDuration(50).withEndAction(() -> v.animate().translationX(0).setDuration(50)));
    }

    static int[] sum(Random r, int level) { // {a, op, b, op2, c, answer}; op 0 = plus, 1 = times, 2 = none
        switch (level) {
            case 0: { int x = 2 + r.nextInt(8), y = 2 + r.nextInt(8); return new int[]{x, 0, y, 2, 0, x + y}; }
            case 1: { int x = 13 + r.nextInt(77), y = 13 + r.nextInt(77); return new int[]{x, 0, y, 2, 0, x + y}; }
            default: { int x = 6 + r.nextInt(14), y = 3 + r.nextInt(7), z = 11 + r.nextInt(80); return new int[]{x, 1, y, 0, z, x * y + z}; }
        }
    }

    private void math() {
        int[] q = sum(r, a.level); LinearLayout l = page();
        String s = q[0] + (q[1] == 0 ? " + " : " × ") + q[2] + (q[3] == 2 ? "" : " + " + q[4]);
        TextView ask = Ui.text(c, s, 42, 0xFFFFFFFF, Ui.BOLD); ask.setGravity(Gravity.CENTER); l.addView(ask, Ui.fill(c, 0));
        TextView out = Ui.text(c, " ", 34, Ui.AMBER, Ui.BOLD); out.setGravity(Gravity.CENTER); out.setBackground(Ui.round(c, 0x33FFFFFF, 18)); out.setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 14));
        l.addView(out, Ui.fill(c, 18));
        StringBuilder typed = new StringBuilder(); GridLayout g = new GridLayout(c); g.setColumnCount(3); l.addView(g, Ui.fill(c, 14));
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK"};
        for (String k : keys) {
            TextView b = Ui.text(c, k, 24, k.equals("OK") ? Ui.INDIGO : 0xFFFFFFFF, Ui.SEMI); b.setGravity(Gravity.CENTER); b.setBackground(Ui.press(c, k.equals("OK") ? Ui.AMBER : 0x33FFFFFF, 18));
            Ui.asButton(b); if (k.equals("⌫")) b.setContentDescription("Delete");
            b.setOnClickListener(v -> {
                host.active();
                if (k.equals("⌫")) { if (typed.length() > 0) typed.setLength(typed.length() - 1); }
                else if (k.equals("OK")) { if (typed.toString().equals("" + q[5])) { won(); return; } typed.setLength(0); wrong(out); }
                else if (typed.length() < 5) typed.append(k);
                out.setText(typed.length() == 0 ? " " : typed);
            });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            p.width = 0; p.height = Ui.dp(c, 60); int m = Ui.dp(c, 5); p.setMargins(m, m, m, m); g.addView(b, p);
        }
    }

    private void shake() {
        int[] left = {a.rounds * new int[]{10, 20, 40}[a.level]}; LinearLayout l = page();
        TextView n = Ui.text(c, "" + left[0], 96, 0xFFFFFFFF, Ui.BOLD); n.setGravity(Gravity.CENTER); l.addView(n, Ui.fill(c, 0));
        TextView t = Ui.text(c, "Shake the phone!", 20, 0xFFFFFFFF, Ui.SEMI); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 10));
        SensorManager sm = c.getSystemService(SensorManager.class); long[] lastHit = {0};
        SensorEventListener sl = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) {
                double g = Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) / SensorManager.GRAVITY_EARTH; long now = SystemClock.elapsedRealtime();
                if (g > 2.1 && now - lastHit[0] > 220 && left[0] > 0) { lastHit[0] = now; host.active(); n.setText("" + --left[0]); if (left[0] == 0) n.post(Missions.this::won); }
            }
            @Override public void onAccuracyChanged(Sensor s, int i) { }
        };
        sm.registerListener(sl, sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_GAME); stop = () -> sm.unregisterListener(sl);
    }

    private static final String[] LINES = {"I am awake", "Good morning to me", "Today starts now", "Up and ready", "One alarm is enough",
            "I will get out of bed right now", "Small steps make a great year", "The best part of the day is early", "My plans need me on my feet today",
            "I set this alarm because this morning matters to me", "Nobody ever regretted getting up on time in 2027", "First I stand up, then I drink water, then I begin"};

    private void typing() {
        String want = LINES[a.level == 0 ? r.nextInt(5) : a.level == 1 ? 5 + r.nextInt(4) : 9 + r.nextInt(3)]; LinearLayout l = page(); l.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        TextView t = Ui.text(c, want, 25, 0xFFFFFFFF, Ui.BOLD); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 24));
        EditText e = new EditText(c); e.setTypeface(Ui.SEMI); e.setTextSize(19); e.setTextColor(0xFFFFFFFF); e.setHint("Type it here"); e.setHintTextColor(0x99FFFFFF); e.setGravity(Gravity.CENTER); e.setBackground(Ui.round(c, 0x33FFFFFF, 18));
        int p = Ui.dp(c, 16); e.setPadding(p, p, p, p); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD); e.setTypeface(Ui.SEMI);
        e.setLongClickable(false); e.setTextIsSelectable(false); l.addView(e, Ui.fill(c, 22));
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int n, int m) { }
            @Override public void onTextChanged(CharSequence s, int i, int n, int m) { }
            @Override public void afterTextChanged(Editable s) {
                host.active(); String now = s.toString().trim(); e.setTextColor(want.toLowerCase(java.util.Locale.ROOT).startsWith(now.toLowerCase(java.util.Locale.ROOT)) ? 0xFFFFFFFF : 0xFFFF9C86);
                if (now.equalsIgnoreCase(want)) { e.removeTextChangedListener(this); e.post(Missions.this::won); }
            }
        });
        e.requestFocus(); e.postDelayed(() -> c.getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(e, 0), 250);
    }

    private TextView tile(GridLayout g, int n, int size) {
        TextView b = Ui.text(c, "", 22, Ui.INDIGO, Ui.BOLD); b.setGravity(Gravity.CENTER); b.setBackground(Ui.round(c, 0x40FFFFFF, 14)); Ui.asButton(b);
        GridLayout.LayoutParams p = new GridLayout.LayoutParams(); p.width = p.height = size; int m = Ui.dp(c, 4); p.setMargins(m, m, m, m); g.addView(b, p); return b;
    }
    private GridLayout grid(LinearLayout l, int n) { GridLayout g = new GridLayout(c); g.setColumnCount(n); LinearLayout.LayoutParams p = Ui.lp(c, -2, -2, 18); p.gravity = Gravity.CENTER_HORIZONTAL; l.addView(g, p); return g; }
    private int side(int n) { return Math.min(Ui.dp(c, 78), (c.getResources().getDisplayMetrics().widthPixels - Ui.dp(c, 56)) / n - Ui.dp(c, 8)); }

    private void memory() {
        int n = 3 + a.level, k = 3 + a.level * 2; LinearLayout l = page(); TextView t = Ui.text(c, "Remember the lit tiles", 20, 0xFFFFFFFF, Ui.SEMI); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 0));
        GridLayout g = grid(l, n); List<Integer> all = new ArrayList<>(); for (int i = 0; i < n * n; i++) all.add(i); Collections.shuffle(all, r); Set<Integer> want = new HashSet<>(all.subList(0, k)), hit = new HashSet<>();
        TextView[] ts = new TextView[n * n]; boolean[] ready = {false};
        Runnable[] reveal = new Runnable[1];
        Runnable hide = () -> { for (TextView b : ts) b.setBackground(Ui.round(c, 0x40FFFFFF, 14)); hit.clear(); t.setText("Now tap them"); ready[0] = true; };
        reveal[0] = () -> { ready[0] = false; t.setText("Remember the lit tiles"); for (int i = 0; i < ts.length; i++) ts[i].setBackground(Ui.round(c, want.contains(i) ? Ui.AMBER : 0x40FFFFFF, 14)); g.postDelayed(hide, 1700); };
        for (int i = 0; i < ts.length; i++) { int id = i; TextView b = ts[i] = tile(g, n, side(n)); b.setContentDescription("Tile " + (i + 1)); b.setOnClickListener(v -> {
            if (!ready[0]) return; host.active();
            if (want.contains(id)) { b.setBackground(Ui.round(c, Ui.AMBER, 14)); if (hit.add(id) && hit.size() == k) { ready[0] = false; g.postDelayed(this::won, 200); } }
            else { ready[0] = false; b.setBackground(Ui.round(c, Ui.CORAL, 14)); wrong(g); g.postDelayed(reveal[0], 600); } }); }
        stop = () -> g.removeCallbacks(hide); g.postDelayed(reveal[0], 300);
    }

    private void order() {
        int n = 3 + a.level, count = n * n; LinearLayout l = page(); int[] at = {1}; TextView t = Ui.text(c, "Tap 1", 24, 0xFFFFFFFF, Ui.BOLD); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 0));
        GridLayout g = grid(l, n); List<Integer> all = new ArrayList<>(); for (int i = 1; i <= count; i++) all.add(i); Collections.shuffle(all, r);
        for (int v : all) { TextView b = tile(g, n, side(n)); b.setText("" + v); b.setTextColor(0xFFFFFFFF); b.setOnClickListener(x -> {
            host.active(); if (v < at[0]) return; if (v != at[0]) { wrong(b); return; }
            b.setBackground(Ui.round(c, Ui.AMBER, 14)); b.setTextColor(Ui.INDIGO); at[0]++; if (at[0] > count) won(); else t.setText("Tap " + at[0]); }); }
    }
}
