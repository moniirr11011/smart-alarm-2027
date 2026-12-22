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
    interface Host { void active(); void done(); default void silent() { } }

    private final Context c; private final Alarm a; private final Host host; private final FrameLayout box; private final TextView progress; private final LinearLayout bar;
    private final Random r = new Random(); private int round, step, level, rounds, kind; private final List<int[]> plan; private Runnable stop = () -> { };
    final LinearLayout view;

    Missions(Context c, Alarm a, List<int[]> plan, Host host) {
        this.c = c; this.a = a; this.host = host; this.plan = new ArrayList<>(plan);
        view = Ui.col(c); view.setGravity(Gravity.CENTER_HORIZONTAL);
        progress = Ui.text(c, "", 15, 0xFFFFFFFF, Ui.SEMI); progress.setGravity(Gravity.CENTER);
        bar = Ui.row(c); int p = Ui.dp(c, 24); bar.setPadding(p, 0, p, 0); box = new FrameLayout(c);
        view.addView(progress, Ui.fill(c, 0)); view.addView(bar, Ui.fill(c, 12));
        view.addView(box, new LinearLayout.LayoutParams(-1, 0, 1));
        next();
    }

    static boolean sensor(Context c, int type) { return c.getSystemService(SensorManager.class).getDefaultSensor(type) != null; }
    static boolean canHear(Context c) { return c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
    /** Can this mission be finished on this phone right now? */
    boolean possible(int k) {
        switch (k) {
            case Kinds.SHAKE: case Kinds.STEPS: case Kinds.SQUATS: case Kinds.JUMPS: case Kinds.BALANCE: return sensor(c, Sensor.TYPE_ACCELEROMETER);
            case Kinds.SPIN: return sensor(c, Sensor.TYPE_GYROSCOPE) && sensor(c, Sensor.TYPE_ACCELEROMETER);
            case Kinds.LIGHT: return sensor(c, Sensor.TYPE_LIGHT); case Kinds.VOICE: return canHear(c);
            case Kinds.BARCODE: return Cam.allowed(c) && !a.code.isEmpty(); case Kinds.PHOTO: return Cam.allowed(c) && Own.file(c, a.shot).isFile(); case Kinds.HUNT: return Cam.allowed(c); default: return true;
        }
    }
    void close() { stop.run(); stop = () -> { }; }

    private void next() {
        close();
        while (true) {
            if (step >= plan.size()) { host.done(); return; }
            int[] m = plan.get(step); kind = m[0]; level = m[1]; rounds = m[2]; if (kind != Kinds.OFF && !possible(kind)) { plan.set(step, new int[]{Kinds.MATH, 1, 3}); continue; }
            int total = Kinds.effort(kind) || Kinds.single(kind) ? 1 : Math.max(1, rounds); if (kind == Kinds.OFF || round >= total) { step++; round = 0; continue; } break;
        }
        int total = Kinds.effort(kind) || Kinds.single(kind) ? 1 : Math.max(1, rounds);
        progress.setText((plan.size() > 1 ? (step + 1) + "/" + plan.size() + "  " : "") + Kinds.NAME[kind] + (total > 1 ? "  " + (round + 1) + " of " + total : "")); bars(total > 1 ? total : 1, total > 1 ? round : 0); box.removeAllViews();
        switch (kind) {
            case Kinds.MATH: math(); break; case Kinds.TYPING: typing(); break; case Kinds.MEMORY: memory(); break; case Kinds.ORDER: order(); break; case Kinds.COLOUR: colours(); break;
            case Kinds.SHAKE: move(Motion.Kind.SHAKE, "Shake the phone!"); break; case Kinds.STEPS: move(Motion.Kind.STEP, "Get up and walk"); break; case Kinds.SQUATS: move(Motion.Kind.SQUAT, "Down, then up. Hold the phone to your chest."); break; case Kinds.JUMPS: move(Motion.Kind.JUMP, "Jump! Hold the phone tightly."); break;
            case Kinds.SIMON: simon(); break; case Kinds.ODD: odd(); break; case Kinds.TRUTH: truth(); break; case Kinds.SCRAMBLE: scramble(); break; case Kinds.TRICK: trick(); break; case Kinds.PAIRS: pairs(); break; case Kinds.CATCH: dot(); break; case Kinds.CLOCK: clock(); break;
            case Kinds.SPIN: spin(); break; case Kinds.BALANCE: balance(); break; case Kinds.BARCODE: barcode(); break; case Kinds.PHOTO: photo(); break; case Kinds.HUNT: hunt(); break; case Kinds.LIGHT: light(); break; default: voice();
        }
        if (Kinds.single(kind) || kind == Kinds.HUNT || kind == Kinds.VOICE || Kinds.effort(kind) && kind != Kinds.CATCH) {
            TextView t = Ui.text(c, "Can't do this now? Solve 5 sums", 14, 0xFFFFFFFF, Ui.SEMI); t.setGravity(Gravity.CENTER); t.setBackground(Ui.press(c, 0x66000000, 22)); Ui.asButton(t); t.setMinHeight(Ui.dp(c, 44)); int p = Ui.dp(c, 18); t.setPadding(p, 0, p, 0);
            t.setOnClickListener(v -> { plan.set(step, new int[]{Kinds.MATH, 1, 5}); round = 0; host.active(); next(); }); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); q.bottomMargin = Ui.dp(c, 14); box.addView(t, q);
        }
    }
    private void giveUp() { plan.set(step, new int[]{Kinds.MATH, 1, 5}); round = 0; next(); }
    private void won() { round++; next(); }
    private void bars(int n, float done) {
        bar.removeAllViews(); for (int i = 0; i < n; i++) { FrameLayout f = new FrameLayout(c); f.setBackground(Ui.round(c, 0x40FFFFFF, 3)); View v = new View(c); v.setBackground(Ui.round(c, Ui.AMBER, 3)); v.setPivotX(0); v.setScaleX(Math.max(0, Math.min(1, done - i))); f.addView(v, new FrameLayout.LayoutParams(-1, -1)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(c, 6), 1); p.rightMargin = i < n - 1 ? Ui.dp(c, 5) : 0; bar.addView(f, p); }
    }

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
        int[] q = sum(r, level); LinearLayout l = page();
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

    // ------------------------------------------------------------------ body
    private TextView big(LinearLayout l, String n, String say) { TextView t = Ui.text(c, n, 88, 0xFFFFFFFF, Ui.BOLD); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 0)); TextView s = Ui.text(c, say, 19, 0xFFFFFFFF, Ui.SEMI); s.setGravity(Gravity.CENTER); l.addView(s, Ui.fill(c, 10)); return t; }
    private void sensor(int type, java.util.function.Consumer<SensorEvent> f) {
        SensorManager sm = c.getSystemService(SensorManager.class); SensorEventListener sl = new SensorEventListener() { @Override public void onSensorChanged(SensorEvent e) { f.accept(e); } @Override public void onAccuracyChanged(Sensor s, int i) { } };
        sm.registerListener(sl, sm.getDefaultSensor(type), SensorManager.SENSOR_DELAY_GAME); Runnable old = stop; stop = () -> { old.run(); sm.unregisterListener(sl); };
    }
    private void once(boolean[] over, View v) { if (!over[0]) { over[0] = true; v.post(this::won); } }

    private void move(Motion.Kind k, String say) {
        int all = Kinds.amount(kind, level, rounds); LinearLayout l = page(); TextView n = big(l, "" + all, say); Motion m = new Motion(k); boolean[] over = {false};
        sensor(Sensor.TYPE_ACCELEROMETER, e -> { double g = Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) / SensorManager.GRAVITY_EARTH;
            if (!over[0] && m.add(g, SystemClock.elapsedRealtime())) { host.active(); n.setText("" + Math.max(0, all - m.count)); bars(1, m.count / (float) all); n.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); if (m.count >= all) once(over, n); } });
    }
    private void spin() {
        int all = Kinds.amount(kind, level, rounds); LinearLayout l = page(); TextView n = big(l, "0/" + all, "Stand up and turn around. Keep going the same way."); float[] g = {0, 0, 9.8f}; double[] turn = {0}; long[] at = {0}; int[] shown = {0}; boolean[] over = {false};
        sensor(Sensor.TYPE_ACCELEROMETER, e -> { for (int i = 0; i < 3; i++) g[i] += (e.values[i] - g[i]) * .1f; });
        sensor(Sensor.TYPE_GYROSCOPE, e -> { if (at[0] != 0) { double len = Math.sqrt(g[0] * g[0] + g[1] * g[1] + g[2] * g[2]); turn[0] += (e.values[0] * g[0] + e.values[1] * g[1] + e.values[2] * g[2]) / Math.max(1, len) * (e.timestamp - at[0]) * 1e-9; } at[0] = e.timestamp; double d = Math.abs(turn[0]) / (2 * Math.PI) + .04; bars(1, (float) (d / all)); if ((int) d > shown[0]) { shown[0] = (int) d; host.active(); n.setText(shown[0] + "/" + all); if (shown[0] >= all) once(over, n); } });
    }
    private void balance() {
        int all = Kinds.amount(kind, level, rounds) * 1000; LinearLayout l = page(); TextView n = big(l, "" + all / 1000, "Hold the phone flat, like a tray"); Bubble b = new Bubble(c); LinearLayout.LayoutParams q = Ui.lp(c, 170, 170, 22); q.gravity = Gravity.CENTER_HORIZONTAL; l.addView(b, q); long[] t = {0, 0}; boolean[] over = {false}; float[] s = {0, 0};
        sensor(Sensor.TYPE_ACCELEROMETER, e -> { s[0] += (e.values[0] - s[0]) * .2f; s[1] += (e.values[1] - s[1]) * .2f; boolean ok = Math.hypot(s[0], s[1]) < 1.5 && e.values[2] > 7; b.set(-s[0] / 5, s[1] / 5, ok); long now = SystemClock.elapsedRealtime(); if (t[1] != 0) t[0] = ok ? t[0] + now - t[1] : Math.max(0, t[0] - (now - t[1]) * 2); t[1] = now; if (ok) host.active(); n.setText("" + Math.max(0, (all - t[0] + 999) / 1000)); bars(1, t[0] / (float) all); if (t[0] >= all) once(over, n); });
    }
    private static final class Bubble extends View {
        private float x, y; private boolean ok; private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); Bubble(Context c) { super(c); }
        void set(float a, float b, boolean k) { float d = (float) Math.max(1, Math.hypot(a, b)); x = a / d; y = b / d; ok = k; invalidate(); }
        @Override protected void onDraw(android.graphics.Canvas g) { float r = getWidth() / 2f; p.setColor(0x33FFFFFF); g.drawCircle(r, r, r, p); p.setColor(ok ? 0x6627B27A : 0x33FFFFFF); g.drawCircle(r, r, r * .42f, p); p.setColor(ok ? 0xFF4ADE9B : Ui.AMBER); g.drawCircle(r + x * r * .75f, r + y * r * .75f, r * .24f, p); }
    }

    // ------------------------------------------------------------------ out of bed
    private Cam camera(String say, Cam.Seen seen) {
        FrameLayout f = new FrameLayout(c); f.setClipToOutline(true); f.setBackground(Ui.round(c, 0xFF000000, 24)); Cam cam = new Cam(c, seen, this::giveUp); f.addView(cam, new FrameLayout.LayoutParams(-1, -1)); LinearLayout l = Ui.col(c); int p = Ui.dp(c, 20); l.setPadding(p, Ui.dp(c, 16), p, Ui.dp(c, 72));
        TextView t = Ui.text(c, say, 19, 0xFFFFFFFF, Ui.BOLD); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 0)); l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1)); ((LinearLayout.LayoutParams) f.getLayoutParams()).topMargin = Ui.dp(c, 16); box.addView(l, new FrameLayout.LayoutParams(-1, -1)); stop = cam::close; return cam;
    }
    private void barcode() { Cam[] cam = {null}; boolean[] over = {false}; TextView[] t = {null}; cam[0] = camera("Scan the barcode you chose", () -> cam[0].scan(s -> { host.active(); if (s.equals(a.code)) once(over, cam[0]); else if (t[0] != null) t[0].setText("That's a different code. Find the one you chose."); })); t[0] = (TextView) ((LinearLayout) box.getChildAt(0)).getChildAt(0); }
    private void photo() {
        int[] want = Own.look(c, a.shot); if (want == null) { box.post(this::giveUp); return; } Cam[] cam = {null}; int[] good = {0}; boolean[] over = {false};
        cam[0] = camera("Take the phone to this place", () -> { int[] now = cam[0].small(24, 32); if (now == null) return; double v = Look.same(want, now, 24, 32); bars(1, (float) Math.min(1, v / .72)); if (v > .45) host.active(); good[0] = v > .72 ? good[0] + 1 : 0; if (good[0] >= 3) once(over, cam[0]); });
        android.widget.ImageView i = new android.widget.ImageView(c); i.setImageBitmap(android.graphics.BitmapFactory.decodeFile(Own.file(c, a.shot).getPath())); i.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); i.setContentDescription("The place you chose"); int b = Ui.dp(c, 3); i.setPadding(b, b, b, b); i.setBackgroundColor(0xFFFFFFFF); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.dp(c, 96), Ui.dp(c, 128), Gravity.TOP | Gravity.START); p.setMargins(Ui.dp(c, 32), Ui.dp(c, 68), 0, 0); box.addView(i, p);
    }
    private int lastColour = -1;
    private void hunt() {
        int k; do k = r.nextInt(4); while (k == lastColour); lastColour = k; int want = k; Cam[] cam = {null}; int[] good = {0}; boolean[] over = {false};
        cam[0] = camera("Find something " + Look.COLOUR[k], () -> { int[] p = cam[0].small(30, 40); if (p == null) return; int n = 0; for (int y = 14; y < 26; y++) for (int x = 10; x < 20; x++) if (Look.colour(p[y * 30 + x]) == want) n++; if (n > 40) host.active(); good[0] = n >= 66 ? good[0] + 1 : 0; if (good[0] >= 4) once(over, cam[0]); });
        View ring = new View(c); android.graphics.drawable.GradientDrawable g = Ui.round(c, 0, 80); g.setStroke(Ui.dp(c, 7), Look.INK[k]); ring.setBackground(g); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(Ui.dp(c, 130), Ui.dp(c, 130), Gravity.CENTER); box.addView(ring, q);
    }
    private void light() {
        int need = 120; LinearLayout l = page(); android.widget.ImageView i = Ui.icon(c, R.drawable.ic_bulb, 0x66FFFFFF, 150); LinearLayout.LayoutParams q = Ui.lp(c, 150, 150, 0); q.gravity = Gravity.CENTER_HORIZONTAL; l.addView(i, q); TextView t = Ui.text(c, "Switch a light on and hold the phone near it", 20, 0xFFFFFFFF, Ui.BOLD); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 16)); long[] at = {0, 0}; boolean[] over = {false};
        sensor(Sensor.TYPE_LIGHT, e -> { float v = e.values[0]; i.setColorFilter(Ui.mix(0xFF6B6796, Ui.AMBER, Math.min(1, v / need))); at[1] = v >= need ? 1 : 0; });
        Runnable tick = new Runnable() { @Override public void run() { if (at[1] == 1) { at[0]++; host.active(); } else at[0] = 0; bars(1, at[0] / 8f); if (at[0] >= 8) once(over, l); else l.postDelayed(this, 500); } }; l.postDelayed(tick, 500); Runnable old = stop; stop = () -> { old.run(); l.removeCallbacks(tick); };
    }
    private void voice() {
        host.silent(); int all = Kinds.amount(kind, level, rounds) * 1000; LinearLayout l = page(); TextView t = Ui.text(c, "\u201CI am awake!\u201D", 38, 0xFFFFFFFF, Ui.BOLD); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 0)); TextView s = Ui.text(c, "Say it loudly, again and again, until the bar is full", 17, 0xFFFFFFFF, Ui.SEMI); s.setGravity(Gravity.CENTER); l.addView(s, Ui.fill(c, 14)); boolean[] over = {false}, run = {true}, was = {false};
        Thread th = new Thread(() -> { android.media.AudioRecord rec = null; long got = 0; try { int n = 1600; rec = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC, 16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(n * 4, android.media.AudioRecord.getMinBufferSize(16000, 16, 2))); rec.startRecording(); short[] b = new short[n];
            while (run[0] && got < all) { int k = rec.read(b, 0, n); if (k <= 0) { l.post(this::giveUp); return; } double e = 0; for (int i = 0; i < k; i++) e += (double) b[i] * b[i]; double lvl = Math.sqrt(e / k); if (lvl > 1500) got += k / 16; float d = got / (float) all; boolean loud = lvl > 1500; l.post(host::silent); if (loud == was[0] && !loud) continue; was[0] = loud; l.post(() -> { if (!run[0]) return; host.silent(); if (loud) host.active(); bars(1, d); t.setScaleX(loud ? 1.08f : 1); t.setScaleY(loud ? 1.08f : 1); }); }
            if (run[0]) l.post(() -> once(over, l)); } catch (SecurityException | IllegalStateException | IllegalArgumentException e) { if (run[0]) l.post(this::giveUp); } finally { if (rec != null) rec.release(); } }); th.start(); stop = () -> run[0] = false;
    }

    // ------------------------------------------------------------------ brain
    private TextView head(LinearLayout l, String s, float sp) { TextView t = Ui.text(c, s, sp, 0xFFFFFFFF, Ui.BOLD); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 0)); return t; }
    private TextView choice(String s, Runnable tap) { TextView b = Ui.text(c, s, 21, 0xFFFFFFFF, Ui.SEMI); b.setGravity(Gravity.CENTER); b.setBackground(Ui.press(c, 0x40FFFFFF, 18)); b.setMinHeight(Ui.dp(c, 64)); Ui.asButton(b); b.setOnClickListener(v -> { host.active(); tap.run(); }); return b; }

    private void colours() {
        int n = 3 + level; int[] cs = {0xFFFFC93C, 0xFF34C98E, 0xFFFF6F61, 0xFF4FB4FF}; String[] nm = {"yellow", "green", "red", "blue"}; int want = r.nextInt(4); int[] v = new int[n * n]; int left = 0; for (int i = 0; i < v.length; i++) { v[i] = i < n ? want : r.nextInt(4); } List<Integer> mix = new ArrayList<>(); for (int x : v) mix.add(x); Collections.shuffle(mix, r); for (int x : mix) if (x == want) left++; int[] go = {left};
        LinearLayout l = page(); head(l, "Tap every " + nm[want] + " tile", 24); GridLayout g = grid(l, n); for (int x : mix) { TextView b = tile(g, n, side(n)); b.setBackground(Ui.round(c, cs[x], 14)); b.setContentDescription(nm[x]); b.setOnClickListener(q -> { host.active(); if (x != want) { wrong(b); return; } if (b.getText().length() > 0) return; b.setText("\u2713"); b.setAlpha(.55f); if (--go[0] == 0) g.postDelayed(this::won, 200); }); }
        stop = () -> g.setEnabled(false);
    }
    private void simon() {
        int len = 3 + level * 2; int[] cs = {0xFFFF6F61, 0xFF4FB4FF, 0xFFFFC93C, 0xFF34C98E}; int[] seq = new int[len]; for (int i = 0; i < len; i++) do seq[i] = r.nextInt(4); while (i > 0 && seq[i] == seq[i - 1]); LinearLayout l = page(); TextView t = head(l, "Watch", 24); GridLayout g = grid(l, 2); View[] b = new View[4]; int[] at = {-1}; boolean[] live = {true}; String[] nm = {"Red", "Blue", "Yellow", "Green"};
        Runnable show = new Runnable() { int i; @Override public void run() { if (!live[0]) return; if (i > 0 && i <= len) b[seq[i - 1]].setAlpha(.35f); if (i >= len) { i = 0; at[0] = 0; t.setText("Now repeat it"); return; } if (i == 0) { at[0] = -1; t.setText("Watch"); } View v = b[seq[i++]]; v.setAlpha(1); g.postDelayed(() -> v.setAlpha(.35f), 430); g.postDelayed(this, 620); } };
        for (int i = 0; i < 4; i++) { int k = i; TextView v = tile(g, 2, Ui.dp(c, 130)); b[i] = v; v.setBackground(Ui.round(c, cs[i], 26)); v.setAlpha(.35f); v.setContentDescription(nm[i]); v.setOnClickListener(q -> { if (at[0] < 0) return; host.active(); v.setAlpha(1); g.postDelayed(() -> v.setAlpha(.35f), 180); if (seq[at[0]] != k) { at[0] = -1; wrong(g); g.postDelayed(show, 700); } else if (++at[0] == len) { at[0] = -1; g.postDelayed(() -> { if (live[0]) won(); }, 260); } }); }
        g.postDelayed(show, 600); stop = () -> live[0] = false;
    }
    private void odd() { String[][] ps = {{"6", "9"}, {"O", "Q"}, {"E", "F"}, {"8", "B"}, {"M", "N"}, {"5", "S"}, {"b", "d"}, {"P", "R"}, {"1", "7"}, {"C", "G"}}; String[] p = ps[r.nextInt(ps.length)]; int n = 3 + level, odd = r.nextInt(n * n); LinearLayout l = page(); head(l, "Find the different one", 24); GridLayout g = grid(l, n); for (int i = 0; i < n * n; i++) { int k = i; TextView b = tile(g, n, side(n)); b.setTextColor(0xFFFFFFFF); b.setTextSize(28); b.setText(p[i == odd ? 1 : 0]); b.setOnClickListener(v -> { host.active(); if (k == odd) { b.setBackground(Ui.round(c, Ui.AMBER, 14)); g.postDelayed(this::won, 200); } else wrong(b); }); } }
    private void truth() {
        int x = 3 + r.nextInt(5 + level * 4), y = 3 + r.nextInt(6 + level * 2); boolean plus = level == 0 || r.nextBoolean(); if (plus) { x += 8 + level * 20; y += 6 + level * 15; } int ans = plus ? x + y : x * y; boolean ok = r.nextBoolean(); int show = ok ? ans : ans + new int[]{-10, -2, -1, 1, 2, 10}[r.nextInt(6)]; LinearLayout l = page(); TextView t = head(l, x + (plus ? " + " : " \u00D7 ") + y + " = " + show, 38); int[] miss = {0};
        LinearLayout q = Ui.row(c); Runnable[] no = {() -> { wrong(t); round = Math.max(0, round - 1); t.postDelayed(this::next, 350); }}; TextView a1 = choice("True", ok ? this::won : no[0]), a2 = choice("False", ok ? no[0] : this::won); LinearLayout.LayoutParams p = Ui.weight(); p.rightMargin = Ui.dp(c, 12); q.addView(a1, p); q.addView(a2, Ui.weight()); l.addView(q, Ui.fill(c, 34));
    }
    static final String[][] WORDS = {{"wake", "sun", "day", "tea", "jump", "bed"}, {"alarm", "coffee", "window", "pillow", "kitchen", "shower"}, {"sunrise", "january", "breakfast", "yoghurt", "toothbrush", "tomorrow"}};
    private void scramble() {
        String w = WORDS[level][r.nextInt(6)].toUpperCase(java.util.Locale.ROOT); List<Integer> ix = new ArrayList<>(); for (int i = 0; i < w.length(); i++) ix.add(i); StringBuilder mix; do { Collections.shuffle(ix, r); mix = new StringBuilder(); for (int i : ix) mix.append(w.charAt(i)); } while (mix.toString().equals(w));
        LinearLayout l = page(); head(l, "Make a word", 22); StringBuilder got = new StringBuilder(); StringBuilder blank = new StringBuilder(); for (int i = 0; i < w.length(); i++) blank.append("_ "); TextView out = Ui.text(c, blank, 34, Ui.AMBER, Ui.BOLD); out.setGravity(Gravity.CENTER); l.addView(out, Ui.fill(c, 20)); int n = w.length() <= 4 ? w.length() : (w.length() + 1) / 2; if (n > 5) n = 5; GridLayout g = grid(l, n);
        for (char ch : mix.toString().toCharArray()) { TextView b = tile(g, n, side(n)); b.setText("" + ch); b.setTextSize(26); b.setTextColor(0xFFFFFFFF); b.setOnClickListener(v -> { host.active(); if (b.getAlpha() < .9f) return; if (w.charAt(got.length()) != ch) { wrong(b); return; } got.append(ch); b.setAlpha(.25f); StringBuilder s = new StringBuilder(); for (int i = 0; i < w.length(); i++) s.append(i < got.length() ? got.charAt(i) : '_').append(' '); out.setText(s); if (got.length() == w.length()) g.postDelayed(this::won, 350); }); }
    }
    private void trick() {
        String[] nm = {"RED", "BLUE", "GREEN", "YELLOW"}; int[] cs = {0xFFFF6F61, 0xFF5DB8FF, 0xFF4BD69B, 0xFFFFD45C}; int word = r.nextInt(4), ink; do ink = r.nextInt(4); while (ink == word); int good = ink; LinearLayout l = page(); head(l, "What colour is the ink?", 20); TextView t = Ui.text(c, nm[word], 58, cs[ink], Ui.BOLD); t.setGravity(Gravity.CENTER); t.setBackground(Ui.round(c, 0xCC0B0930, 20)); t.setPadding(0, Ui.dp(c, 18), 0, Ui.dp(c, 18)); l.addView(t, Ui.fill(c, 18));
        List<Integer> o = new ArrayList<>(java.util.Arrays.asList(0, 1, 2, 3)); if (level > 0) Collections.shuffle(o, r); for (int i = 0; i < 4; i += 2) { LinearLayout q = Ui.row(c); for (int j = i; j < i + 2; j++) { int k = o.get(j); LinearLayout.LayoutParams p = Ui.weight(); p.rightMargin = j == i ? Ui.dp(c, 12) : 0; q.addView(choice(nm[k].charAt(0) + nm[k].substring(1).toLowerCase(java.util.Locale.ROOT), () -> { if (k == good) won(); else { wrong(t); t.postDelayed(this::next, 350); } }), p); } l.addView(q, Ui.fill(c, i == 0 ? 20 : 12)); }
    }
    private void pairs() {
        int cols = level == 0 ? 2 : level == 1 ? 3 : 4, rows = level == 2 ? 3 : level == 1 ? 4 : 3, n = cols * rows; String[] f = {"\u2600\uFE0F", "\u2B50", "\uD83C\uDF4E", "\uD83D\uDC1F", "\uD83C\uDF35", "\u26BD"}; List<String> d = new ArrayList<>(); for (int i = 0; i < n / 2; i++) { d.add(f[i]); d.add(f[i]); } Collections.shuffle(d, r);
        LinearLayout l = page(); head(l, "Match the pairs", 24); GridLayout g = grid(l, cols); int[] first = {-1}, left = {n / 2}; boolean[] wait = {false}; TextView[] ts = new TextView[n];
        for (int i = 0; i < n; i++) { int k = i; TextView b = ts[i] = tile(g, cols, side(cols)); b.setTextSize(30); b.setContentDescription("Card " + (i + 1)); b.setOnClickListener(v -> { if (wait[0] || b.getText().length() > 0) return; host.active(); b.setText(d.get(k)); b.setBackground(Ui.round(c, 0xFFFFFFFF, 14)); if (first[0] < 0) { first[0] = k; return; } TextView o = ts[first[0]]; boolean same = d.get(first[0]).equals(d.get(k)); first[0] = -1; if (same) { if (--left[0] == 0) g.postDelayed(this::won, 350); } else { wait[0] = true; g.postDelayed(() -> { for (TextView x : new TextView[]{b, o}) { x.setText(""); x.setBackground(Ui.round(c, 0x40FFFFFF, 14)); } wait[0] = false; }, 650); } }); }
    }
    private void dot() {
        int all = Kinds.amount(kind, level, rounds); FrameLayout f = new FrameLayout(c); box.addView(f, new FrameLayout.LayoutParams(-1, -1)); TextView n = Ui.text(c, "" + all, 90, 0x55FFFFFF, Ui.BOLD); n.setGravity(Gravity.CENTER); f.addView(n, new FrameLayout.LayoutParams(-1, -1)); int size = Ui.dp(c, new int[]{92, 76, 62}[level]); View d = new View(c); d.setBackground(Ui.round(c, Ui.AMBER, 60)); d.setContentDescription("Dot"); f.addView(d, new FrameLayout.LayoutParams(size, size)); int[] got = {0}; boolean[] live = {true}; long pace = new int[]{1700, 1300, 1000}[level];
        Runnable jump = new Runnable() { @Override public void run() { if (!live[0]) return; d.setTranslationX(r.nextFloat() * Math.max(1, f.getWidth() - size)); d.setTranslationY(r.nextFloat() * Math.max(1, f.getHeight() - size)); d.removeCallbacks(this); d.postDelayed(this, pace); } };
        d.setOnTouchListener((v, e) -> { if (e.getAction() == android.view.MotionEvent.ACTION_DOWN && live[0]) { host.active(); n.setText("" + (all - ++got[0])); bars(1, got[0] / (float) all); v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); if (got[0] >= all) { live[0] = false; f.post(this::won); } else jump.run(); } return true; }); f.post(jump); stop = () -> { live[0] = false; d.removeCallbacks(jump); };
    }
    private void clock() {
        int s = new int[]{30, 5, 1}[level], h = 1 + r.nextInt(12), m = r.nextInt(60 / s) * s; LinearLayout l = page(); head(l, "What time does it show?", 21); View v = new View(c) { final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); @Override protected void onDraw(android.graphics.Canvas g) { float q = getWidth() / 2f; p.setStrokeCap(android.graphics.Paint.Cap.ROUND); p.setColor(0xFFFFFFFF); g.drawCircle(q, q, q, p); p.setTextAlign(android.graphics.Paint.Align.CENTER); p.setTypeface(Ui.BOLD); p.setColor(Ui.INDIGO); p.setTextSize(q * .2f); for (int i = 1; i <= 12; i++) { double a = i * Math.PI / 6; g.drawText("" + i, q + q * .78f * (float) Math.sin(a), q - q * .78f * (float) Math.cos(a) + q * .07f, p); } if (level == 2) for (int i = 0; i < 60; i++) { double a = i * Math.PI / 30; g.drawCircle(q + q * .94f * (float) Math.sin(a), q - q * .94f * (float) Math.cos(a), q * .012f, p); } hand(g, q, (h % 12 + m / 60f) * Math.PI / 6, .44f, .075f, Ui.INDIGO); hand(g, q, m * Math.PI / 30, .64f, .045f, Ui.CORAL); g.drawCircle(q, q, q * .06f, p); } void hand(android.graphics.Canvas g, float q, double a, float len, float w, int col) { p.setColor(col); p.setStrokeWidth(q * w); g.drawLine(q, q, q + q * len * (float) Math.sin(a), q - q * len * (float) Math.cos(a), p); } };
        LinearLayout.LayoutParams vp = Ui.lp(c, 220, 220, 18); vp.gravity = Gravity.CENTER_HORIZONTAL; l.addView(v, vp); java.util.LinkedHashSet<String> o = new java.util.LinkedHashSet<>(); String good = say(h, m); o.add(good); o.add(say(m / 5 == 0 ? 12 : m / 5, h % 12 * 5)); while (o.size() < 4) o.add(say((h + r.nextInt(3) + 10) % 12 + 1, r.nextInt(60 / s) * s)); List<String> x = new ArrayList<>(o); Collections.shuffle(x, r);
        for (int i = 0; i < 4; i += 2) { LinearLayout q = Ui.row(c); for (int j = i; j < i + 2; j++) { String t = x.get(j); LinearLayout.LayoutParams p = Ui.weight(); p.rightMargin = j == i ? Ui.dp(c, 12) : 0; q.addView(choice(t, () -> { if (t.equals(good)) won(); else { wrong(v); v.postDelayed(this::next, 400); } }), p); } l.addView(q, Ui.fill(c, i == 0 ? 20 : 12)); }
    }
    private static String say(int h, int m) { return h + ":" + (m < 10 ? "0" : "") + m; }

    private static final String[] LINES = {"I am awake", "Good morning to me", "Today starts now", "Up and ready", "One alarm is enough",
            "I will get out of bed right now", "Small steps make a great year", "The best part of the day is early", "My plans need me on my feet today",
            "I set this alarm because this morning matters to me", "Nobody ever regretted getting up on time in 2027", "First I stand up, then I drink water, then I begin"};

    private void typing() {
        String want = LINES[level == 0 ? r.nextInt(5) : level == 1 ? 5 + r.nextInt(4) : 9 + r.nextInt(3)]; LinearLayout l = page(); l.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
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
        int n = 3 + level, k = 3 + level * 2; LinearLayout l = page(); TextView t = Ui.text(c, "Remember the lit tiles", 20, 0xFFFFFFFF, Ui.SEMI); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 0));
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
        int n = 3 + level, count = n * n; LinearLayout l = page(); int[] at = {1}; TextView t = Ui.text(c, "Tap 1", 24, 0xFFFFFFFF, Ui.BOLD); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(c, 0));
        GridLayout g = grid(l, n); List<Integer> all = new ArrayList<>(); for (int i = 1; i <= count; i++) all.add(i); Collections.shuffle(all, r);
        for (int v : all) { TextView b = tile(g, n, side(n)); b.setText("" + v); b.setTextColor(0xFFFFFFFF); b.setOnClickListener(x -> {
            host.active(); if (v < at[0]) return; if (v != at[0]) { wrong(b); return; }
            b.setBackground(Ui.round(c, Ui.AMBER, 14)); b.setTextColor(Ui.INDIGO); at[0]++; if (at[0] > count) won(); else t.setText("Tap " + at[0]); }); }
    }
}
