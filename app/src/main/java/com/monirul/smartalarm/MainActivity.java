package com.monirul.smartalarm;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

public final class MainActivity extends Activity {
    private static final String PRIVACY = "https://moniirr11011.github.io/smart-alarm-2027/privacy.html", MAIL = "monir.islam.monirul@gmail.com";
    static boolean visible;
    private interface Screen { View make(); }

    private final ArrayDeque<Screen> stack = new ArrayDeque<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private FrameLayout root; private Store store; private Pro pro; private Alarm draft; private int tab, step, scrollY, soundTab; private MediaPlayer preview; private String playing = ""; private boolean backReg, trying;
    private android.window.OnBackInvokedCallback backCb;

    // ------------------------------------------------------------------ life cycle
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this); Ui.load(this, store.num("theme", 0));
        root = new FrameLayout(this); setContentView(root); bars();
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()); v.setPadding(i.left, i.top, i.right, i.bottom); }
            else v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in; });
        pro = new Pro(this, () -> { if (!isFinishing() && !stack.isEmpty() && !trying) redraw(); });
        Scheduler.all(this); Own.tidy(this);
        if (!store.flag("welcomed", false)) { draft = new Alarm(); draft.label = "Wake up"; step = 0; push(this::welcome); } else push(this::home);
    }
    private void bars() {
        getWindow().getDecorView().setBackgroundColor(Ui.bg); root.setBackgroundColor(Ui.bg); boolean light = !Ui.dark();
        if (Build.VERSION.SDK_INT >= 30) { WindowInsetsController c = getWindow().getInsetsController(); int m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS; if (c != null) c.setSystemBarsAppearance(light ? m : 0, m); }
        else getWindow().getDecorView().setSystemUiVisibility(light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
    }
    @Override protected void onResume() {
        super.onResume();
        if (RingService.self != null && RingService.self.alarm != null) { startActivity(RingActivity.intent(this)); return; }
        Ui.load(this, store.num("theme", 0)); bars(); // the alarm screen uses its own dark colours
        if (pro != null) pro.refresh();
        if (!stack.isEmpty()) redraw(); // permissions may have changed while we were away
    }
    @Override protected void onStart() { super.onStart(); visible = true; }
    @Override protected void onStop() { super.onStop(); visible = false; }
    @Override protected void onPause() { super.onPause(); hush(); }
    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); pro.close(); super.onDestroy(); }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] g) { redraw(); }

    // ------------------------------------------------------------------ moving between screens
    private void push(Screen s) { hush(); stack.push(s); scrollY = 0; draw(true); }
    private void pop() { hush(); if (stack.size() > 1) { stack.pop(); scrollY = 0; draw(true); } }
    private void home0() { hush(); draft = null; stack.clear(); push(this::home); }
    private void redraw() { ScrollView s = root.findViewWithTag("scroll"); scrollY = s == null ? 0 : s.getScrollY(); draw(false); }
    private void draw(boolean fade) {
        h.removeCallbacksAndMessages(null); View v = stack.peek().make(); root.removeAllViews(); root.addView(v, new FrameLayout.LayoutParams(-1, -1));
        if (fade) { v.setAlpha(0); v.animate().alpha(1).setDuration(140); }
        ScrollView s = root.findViewWithTag("scroll"); int y = scrollY; if (s != null && y > 0) s.post(() -> s.scrollTo(0, y));
        backHook();
    }
    private void back() { if (stack.size() > 1) pop(); else if (!store.flag("welcomed", false) && step > 0) { step--; draw(true); } else if (tab != 0) { tab = 0; draw(true); } else finish(); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { back(); }
    /** Only take over Back while there is something inside the app to go back to. */
    private void backHook() {
        if (Build.VERSION.SDK_INT < 33) return; boolean want = stack.size() > 1 || tab != 0 || (!store.flag("welcomed", false) && step > 0);
        if (backCb == null) backCb = this::back;
        if (want && !backReg) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, backCb); if (!want && backReg) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCb); backReg = want;
    }

    // ------------------------------------------------------------------ helpers
    private boolean h24() { return DateFormat.is24HourFormat(this); }
    private String clock(int m) { Calendar c = Calendar.getInstance(); c.set(Calendar.HOUR_OF_DAY, m / 60); c.set(Calendar.MINUTE, m % 60); return DateFormat.format(h24() ? "HH:mm" : "h:mm a", c).toString(); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private LinearLayout.LayoutParams sided(int top) { LinearLayout.LayoutParams p = Ui.fill(this, top); p.leftMargin = p.rightMargin = Ui.dp(this, 20); return p; }
    private ScrollView scroll(View v) { ScrollView s = new ScrollView(this); s.setTag("scroll"); s.setFillViewport(true); s.setVerticalScrollBarEnabled(false); s.addView(v); return s; }

    private LinearLayout page(String title, LinearLayout body) {
        LinearLayout l = Ui.col(this), bar = Ui.row(this); bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), 0);
        bar.addView(Ui.iconButton(this, R.drawable.ic_back, Ui.text, "Back", this::pop)); TextView t = Ui.text(this, title, 18, Ui.text, Ui.SEMI); t.setPadding(Ui.dp(this, 6), 0, 0, 0); bar.addView(t, Ui.weight());
        l.addView(bar); int p = Ui.dp(this, 20); body.setPadding(p, Ui.dp(this, 10), p, p); l.addView(scroll(body), new LinearLayout.LayoutParams(-1, 0, 1)); return l;
    }
    private View mark(int size) { ImageView i = new ImageView(this); i.setImageResource(R.mipmap.ic_launcher); i.setLayoutParams(Ui.lp(this, size, size, 0)); return i; }

    // ------------------------------------------------------------------ first run
    private View welcome() {
        LinearLayout l = Ui.col(this); LinearLayout b = Ui.col(this); int p = Ui.dp(this, 20); b.setPadding(p, p, p, p);
        String next = "Next"; Runnable go = () -> { step++; draw(true); };
        if (step == 0) {
            FrameLayout f = new FrameLayout(this); Scenes sc = new Scenes(this, Scenes.SUNRISE, true); f.addView(sc, new FrameLayout.LayoutParams(-1, -1));
            LinearLayout o = Ui.col(this); o.setGravity(Gravity.CENTER_HORIZONTAL); o.setPadding(p, Ui.dp(this, 56), p, 0); o.addView(mark(112));
            TextView a = Ui.text(this, "Smart Alarm", 32, 0xFFFFFFFF, Ui.BOLD), y = Ui.text(this, "2027", 84, Ui.AMBER, Ui.BOLD), t = Ui.text(this, "Finish a small mission and the alarm stops.\nBy then, you're awake.", 16, 0xFFFFFFFF, Ui.SEMI);
            for (TextView v : new TextView[]{a, y, t}) { v.setGravity(Gravity.CENTER); o.addView(v, Ui.fill(this, v == a ? 20 : v == y ? 2 : 14)); }
            f.addView(o, new FrameLayout.LayoutParams(-1, -1)); TextView n = Ui.button(this, "Set my first alarm", Ui.AMBER, Ui.INDIGO, go); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM); q.setMargins(p, 0, p, Ui.dp(this, 24)); f.addView(n, q); return f;
        }
        LinearLayout bar = Ui.row(this); for (int i = 1; i <= 4; i++) { View s = new View(this); s.setBackground(Ui.round(this, i <= step ? Ui.accent : Ui.card2, 3)); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, Ui.dp(this, 5), 1); q.rightMargin = i < 4 ? Ui.dp(this, 6) : 0; bar.addView(s, q); } b.addView(bar);
        String[] head = {"", "What time do you want to wake up?", "Pick your sound", "Pick your wake-up mission", "Make sure it rings"};
        b.addView(Ui.title(this, head[step]), Ui.fill(this, 28));
        if (step == 1) { b.addView(wheels(draft), Ui.fill(this, 24)); b.addView(dayPicker(draft), Ui.fill(this, 20)); }
        if (step == 2) soundList(b, draft, false);
        if (step == 3) missionList(b, draft, false);
        if (step == 4) {
            b.addView(Ui.body(this, "Android blocks alarms unless you allow these. Tap each one until it turns green."), Ui.fill(this, 10)); permList(b); next = Perms.missing(this) == 0 ? "Finish" : "Finish anyway";
            go = () -> { store.save(draft); Scheduler.set(this, draft); store.set("welcomed", true); toast("Rings in " + NextTime.in(Scheduler.next(draft) - System.currentTimeMillis())); home0(); };
        }
        l.addView(scroll(b), new LinearLayout.LayoutParams(-1, 0, 1)); l.addView(Ui.primary(this, next, go), sided(8)); l.addView(Ui.gap(this, 20)); return l;
    }

    // ------------------------------------------------------------------ tabs
    private View home() {
        LinearLayout l = Ui.col(this); LinearLayout b = Ui.col(this); int p = Ui.dp(this, 20); b.setPadding(p, Ui.dp(this, 14), p, Ui.dp(this, 96));
        if (tab == 0) alarmsTab(b); else if (tab == 1) reportTab(b); else settingsTab(b);
        FrameLayout f = new FrameLayout(this); f.addView(scroll(b), new FrameLayout.LayoutParams(-1, -1));
        if (tab == 0) {
            ImageView add = Ui.icon(this, R.drawable.ic_add, Ui.accentText, 64); int q = Ui.dp(this, 18); add.setPadding(q, q, q, q); add.setBackground(Ui.press(this, Ui.accent, 22)); add.setElevation(Ui.dp(this, 6)); add.setContentDescription("Add alarm");
            add.setOnClickListener(v -> edit(null)); FrameLayout.LayoutParams a = new FrameLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64), Gravity.BOTTOM | Gravity.END); a.setMargins(0, 0, p, p); f.addView(add, a);
        }
        l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1)); l.addView(Ui.divider(this));
        LinearLayout nav = Ui.row(this); nav.setBackgroundColor(Ui.bg); String[] n = {"Alarms", "Report", "Settings"}; int[] ic = {R.drawable.ic_alarm, R.drawable.ic_chart, R.drawable.ic_gear};
        for (int i = 0; i < 3; i++) { int k = i, col = i == tab ? Ui.accent : Ui.dim; LinearLayout t = Ui.col(this); t.setGravity(Gravity.CENTER); t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10)); t.addView(Ui.icon(this, ic[i], col, 24)); TextView x = Ui.text(this, n[i], 12, col, Ui.SEMI); t.addView(x, Ui.lp(this, -2, -2, 5)); t.setSelected(i == tab); Ui.asButton(t); t.setBackground(Ui.press(this, 0, 14)); t.setOnClickListener(v -> { tab = k; scrollY = 0; draw(true); }); nav.addView(t, Ui.weight()); }
        l.addView(nav); return l;
    }

    private void alarmsTab(LinearLayout b) {
        LinearLayout top = Ui.row(this); top.addView(mark(40)); LinearLayout nm = Ui.row(this); nm.setPadding(Ui.dp(this, 10), 0, 0, 0); nm.addView(Ui.text(this, "Smart Alarm ", 17, Ui.text, Ui.SEMI)); nm.addView(Ui.text(this, "2027", 17, Ui.dark() ? Ui.AMBER : Ui.CORAL, Ui.BOLD)); top.addView(nm, Ui.weight());
        if (!store.pro()) { TextView g = Ui.chip(this, "Go Pro", true, () -> push(this::paywall)); top.addView(g); } else top.addView(Ui.badge(this, "PRO", Ui.AMBER, Ui.INDIGO)); b.addView(top);

        List<Alarm> as = store.alarms(); long soon = Long.MAX_VALUE; for (Alarm a : as) if (a.on) soon = Math.min(soon, Scheduler.next(a));
        TextView big = Ui.text(this, soon == Long.MAX_VALUE ? "No alarm set" : "Rings in " + NextTime.in(soon - System.currentTimeMillis()), 27, Ui.text, Ui.BOLD); b.addView(big, Ui.fill(this, 26));
        b.addView(Ui.body(this, soon == Long.MAX_VALUE ? "Tap + to add one." : DateFormat.format(h24() ? "EEEE, HH:mm" : "EEEE, h:mm a", new Date(soon))), Ui.fill(this, 6));
        JSONObject z = store.pending(Scheduler.SNOOZE); if (z != null && z.optLong("at") > System.currentTimeMillis()) { LinearLayout c = Ui.card(this); c.addView(Ui.item(this, R.drawable.ic_moon, Ui.accent, "Snoozing", "Rings again at " + DateFormat.format(h24() ? "HH:mm" : "h:mm a", new Date(z.optLong("at"))), null, null)); b.addView(c, Ui.fill(this, 16)); }
        int miss = Perms.missing(this);
        if (miss > 0) { LinearLayout c = Ui.card(this); c.setBackground(Ui.round(this, Ui.dark() ? 0xFF4A1F35 : 0xFFFFE3DB, 20)); c.addView(Ui.item(this, R.drawable.ic_warn, Ui.CORAL, miss == 1 ? "1 permission is missing" : miss + " permissions are missing", "Allow it so your alarm works properly. Tap to fix.", Ui.icon(this, R.drawable.ic_next, Ui.text, 24), () -> push(this::health))); b.addView(c, Ui.fill(this, 18)); }

        for (Alarm a : as) {
            LinearLayout c = Ui.card(this); c.setBackground(Ui.press(this, Ui.card, 20)); LinearLayout r = Ui.row(this), t = Ui.col(this); int ink = a.on ? Ui.text : Ui.dim;
            LinearLayout tm = Ui.row(this); tm.setGravity(Gravity.BOTTOM); String s = clock(a.hour * 60 + a.minute); String[] q = s.split(" "); tm.addView(Ui.text(this, q[0], 38, ink, Ui.SEMI)); if (q.length > 1) { TextView ap = Ui.text(this, " " + q[1], 15, ink, Ui.SEMI); ap.setPadding(0, 0, 0, Ui.dp(this, 6)); tm.addView(ap); } t.addView(tm);
            t.addView(Ui.text(this, a.daysText() + (a.label.isEmpty() ? "" : "  ·  " + a.label), 13.5f, Ui.dim, Ui.REG), Ui.fill(this, 6)); r.addView(t, Ui.weight());
            r.addView(new Ui.Toggle(this, a.on, "Alarm " + s, on -> { a.on = on; store.save(a); Scheduler.set(this, a); if (on) toast("Rings in " + NextTime.in(Scheduler.next(a) - System.currentTimeMillis())); h.postDelayed(this::redraw, 220); return true; })); c.addView(r);
            LinearLayout m = Ui.row(this); m.addView(Ui.icon(this, Alarm.MISSION_ICON[a.mission], Ui.accent, 18)); TextView mt = Ui.text(this, Alarm.MISSION[a.mission], 13, Ui.text, Ui.REG); mt.setPadding(Ui.dp(this, 7), 0, Ui.dp(this, 16), 0); m.addView(mt); m.addView(Ui.icon(this, R.drawable.ic_music, Ui.accent, 18)); TextView st = Ui.text(this, Sounds.name(a), 13, Ui.text, Ui.REG); st.setPadding(Ui.dp(this, 7), 0, 0, 0); st.setMaxLines(1); m.addView(st, Ui.weight()); c.addView(m, Ui.fill(this, 14));
            c.setOnClickListener(v -> edit(a)); b.addView(c, Ui.fill(this, 14));
        }
        b.addView(Ui.text(this, "Quick nap", 16, Ui.text, Ui.SEMI), Ui.fill(this, 26)); LinearLayout q = Ui.row(this);
        for (int m : new int[]{10, 20, 30, 60}) { TextView k = Ui.chip(this, m + " min", false, () -> nap(m)); LinearLayout.LayoutParams w = Ui.weight(); w.rightMargin = m < 60 ? Ui.dp(this, 8) : 0; k.setPadding(0, 0, 0, 0); q.addView(k, w); } b.addView(q, Ui.fill(this, 12));
    }
    private void nap(int min) {
        Calendar c = Calendar.getInstance(); c.add(Calendar.MINUTE, min); if (c.get(Calendar.SECOND) > 29) c.add(Calendar.MINUTE, 1);
        Alarm a = new Alarm(); a.hour = c.get(Calendar.HOUR_OF_DAY); a.minute = c.get(Calendar.MINUTE); a.label = min + " min nap"; a.mission = Alarm.OFF; a.sound = "marimba"; store.save(a); Scheduler.set(this, a); toast("Nap alarm set for " + clock(a.hour * 60 + a.minute)); redraw();
    }

    private void reportTab(LinearLayout b) {
        b.addView(Ui.title(this, "Report"), Ui.fill(this, 6)); JSONArray hs = store.history(); int n = 0, miss = 0; long wake = 0, min = 0; int zz = 0;
        for (int i = Math.max(0, hs.length() - 30); i < hs.length(); i++) { JSONObject o = hs.optJSONObject(i); if (o.optBoolean("x")) { miss++; continue; } n++; wake += o.optLong("s") - o.optLong("r"); zz += o.optInt("z"); Calendar c = Calendar.getInstance(); c.setTimeInMillis(o.optLong("s")); min += c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }
        if (n + miss == 0) { LinearLayout c = Ui.card(this); c.addView(Ui.item(this, R.drawable.ic_chart, Ui.accent, "Nothing here yet", "After your first alarm you'll see when you got up and how long it took.", null, null)); b.addView(c, Ui.fill(this, 20)); return; }
        b.addView(Ui.body(this, "Your last " + (n + miss) + (n + miss == 1 ? " alarm" : " alarms")), Ui.fill(this, 8)); LinearLayout r = Ui.row(this); long av = n == 0 ? 0 : wake / n / 1000;
        r.addView(stat(n == 0 ? "None" : clock((int) (min / n)), "Average stop time"), Ui.weight()); LinearLayout.LayoutParams w = Ui.weight(); w.leftMargin = Ui.dp(this, 12); r.addView(stat(n == 0 ? "None" : av < 60 ? av + " sec" : av / 60 + " min " + av % 60 + " sec", "To finish the mission"), w); b.addView(r, Ui.fill(this, 18));
        LinearLayout r2 = Ui.row(this); r2.addView(stat("" + zz, "Snoozes"), Ui.weight()); LinearLayout.LayoutParams w2 = Ui.weight(); w2.leftMargin = Ui.dp(this, 12); r2.addView(stat("" + miss, "Missed"), w2); b.addView(r2, Ui.fill(this, 12));
        LinearLayout c = Ui.card(this); for (int i = hs.length() - 1; i >= Math.max(0, hs.length() - 14); i--) { JSONObject o = hs.optJSONObject(i); boolean x = o.optBoolean("x"); long s = (o.optLong("s") - o.optLong("r")) / 1000; if (i < hs.length() - 1) c.addView(Ui.divider(this));
            c.addView(Ui.item(this, x ? R.drawable.ic_warn : R.drawable.ic_check, x ? Ui.CORAL : Ui.GREEN, DateFormat.format(h24() ? "EEE d MMM, HH:mm" : "EEE d MMM, h:mm a", new Date(o.optLong("r"))).toString(), x ? "Missed" : "Up in " + (s < 60 ? s + " sec" : s / 60 + " min") + " with " + Alarm.MISSION[o.optInt("m")] + (o.optInt("z") > 0 ? ", " + o.optInt("z") + " snoozed" : ""), null, null)); } b.addView(c, Ui.fill(this, 12));
    }
    private View stat(String v, String k) { LinearLayout c = Ui.card(this); c.addView(Ui.text(this, v, 20, Ui.text, Ui.BOLD)); c.addView(Ui.text(this, k, 12.5f, Ui.dim, Ui.REG), Ui.fill(this, 8)); return c; }

    private void settingsTab(LinearLayout b) {
        b.addView(Ui.title(this, "Settings"), Ui.fill(this, 6)); View n = Ui.icon(this, R.drawable.ic_next, Ui.dim, 24); int miss = Perms.missing(this); LinearLayout c = Ui.card(this);
        c.addView(Ui.item(this, R.drawable.ic_star, Ui.dark() ? Ui.AMBER : Ui.CORAL, "Smart Alarm Pro", store.pro() ? "Active" : "All missions, sounds and wallpapers", n, () -> push(this::paywall))); c.addView(Ui.divider(this));
        c.addView(Ui.item(this, R.drawable.ic_bell, miss == 0 ? Ui.GREEN : Ui.CORAL, "Alarm health", miss == 0 ? "Everything your alarm needs is allowed" : miss + " still to allow", Ui.icon(this, R.drawable.ic_next, Ui.dim, 24), () -> push(this::health))); b.addView(c, Ui.fill(this, 20));

        LinearLayout g = Ui.card(this); g.addView(Ui.text(this, "No cheating", 16, Ui.text, Ui.SEMI));
        g.addView(Ui.item(this, R.drawable.ic_layers, Ui.accent, "Stay on the alarm screen", Perms.ok(this, Perms.OVERLAY) ? "If you leave the alarm, it opens again" : "Needs Display over other apps", new Ui.Toggle(this, store.flag("stay", true) && Perms.ok(this, Perms.OVERLAY), "Stay on the alarm screen", on -> { if (on && !Perms.ok(this, Perms.OVERLAY)) { store.set("stay", true); Perms.ask(this, Perms.OVERLAY); return false; } store.set("stay", on); return true; }), null));
        g.addView(Ui.item(this, R.drawable.ic_shield, Ui.accent, "Power-off comeback", "Switch the phone off mid-alarm and it rings again as soon as the phone is back on. Always active.", null, null));
        g.addView(Ui.item(this, R.drawable.ic_volume, Ui.accent, "Volume lock", "The volume buttons can't quieten a ringing alarm. Always active.", null, null)); b.addView(g, Ui.fill(this, 14));

        LinearLayout e = Ui.card(this); int bed = store.num("bed", -1);
        e.addView(Ui.item(this, R.drawable.ic_moon, Ui.accent, "Bedtime reminder", bed < 0 ? "Off" : "Every day at " + clock(bed), Ui.icon(this, R.drawable.ic_next, Ui.dim, 24), () -> push(this::bedtime))); e.addView(Ui.divider(this));
        e.addView(Ui.text(this, "Theme", 15, Ui.text, Ui.SEMI), Ui.fill(this, 14)); LinearLayout t = Ui.row(this); String[] nm = {"Phone", "Dark", "Light"}; for (int i = 0; i < 3; i++) { int k = i; LinearLayout.LayoutParams w = Ui.weight(); w.rightMargin = i < 2 ? Ui.dp(this, 8) : 0; t.addView(Ui.chip(this, nm[i], store.num("theme", 0) == i, () -> { store.set("theme", k); Ui.load(this, k); bars(); redraw(); }), w); } e.addView(t, Ui.fill(this, 12)); b.addView(e, Ui.fill(this, 14));

        LinearLayout i = Ui.card(this); i.addView(Ui.item(this, 0, 0, "Send feedback", MAIL, null, () -> open(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + MAIL + "?subject=Smart%20Alarm%20" + BuildConfig.VERSION_NAME))))); i.addView(Ui.divider(this)); i.addView(Ui.item(this, 0, 0, "Privacy policy", "Your alarms stay on this phone", null, () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY))))); i.addView(Ui.divider(this));
        int[] taps = {0}; i.addView(Ui.item(this, 0, 0, "Version", BuildConfig.VERSION_NAME, null, BuildConfig.DEBUG ? () -> { if (++taps[0] == 5) { boolean on = !store.flag("preview", false); store.set("preview", on); toast(on ? "Pro preview on (test build only)" : "Pro preview off"); redraw(); } } : null)); b.addView(i, Ui.fill(this, 14));
    }
    private void open(Intent i) { try { startActivity(i); } catch (android.content.ActivityNotFoundException e) { toast("No app on this phone can open that"); } }

    private View bedtime() {
        LinearLayout b = Ui.col(this); Alarm t = new Alarm(); int bed = store.num("bed", 22 * 60 + 30); if (bed < 0) bed = 22 * 60 + 30; t.hour = bed / 60; t.minute = bed % 60; b.addView(Ui.body(this, "A quiet notification when it's time to get ready for bed.")); b.addView(wheels(t), Ui.fill(this, 24));
        b.addView(Ui.primary(this, "Save reminder", () -> { store.set("bed", t.hour * 60 + t.minute); Scheduler.bedtime(this); pop(); }), Ui.fill(this, 28)); if (store.num("bed", -1) >= 0) b.addView(Ui.button(this, "Turn off", Ui.card2, Ui.text, () -> { store.set("bed", -1); Scheduler.bedtime(this); pop(); }), Ui.fill(this, 10)); return page("Bedtime reminder", b);
    }

    // ------------------------------------------------------------------ alarm health
    private void permList(LinearLayout b) {
        LinearLayout c = Ui.card(this); for (int i = 0; i < Perms.COUNT; i++) { int k = i; boolean ok = Perms.ok(this, i); if (i > 0) c.addView(Ui.divider(this));
            View end = ok ? Ui.icon(this, R.drawable.ic_check, Ui.GREEN, 26) : Ui.chip(this, "Allow", i < Perms.NEEDED, () -> Perms.ask(this, k)); if (ok) end.setContentDescription("Allowed"); c.addView(Ui.item(this, Perms.ICON[i], ok ? Ui.GREEN : i < Perms.NEEDED ? Ui.CORAL : Ui.dim, Perms.NAME[i], Perms.WHY[i], end, null)); } b.addView(c, Ui.fill(this, 18));
        String tip = Perms.makerTip(); if (!tip.isEmpty()) b.addView(Ui.body(this, tip), Ui.fill(this, 16));
    }
    private View health() {
        LinearLayout b = Ui.col(this); int m = Perms.missing(this); b.addView(Ui.title(this, m == 0 ? "Your alarm is ready" : m == 1 ? "1 thing left to allow" : m + " things left to allow")); permList(b);
        b.addView(Ui.primary(this, "Ring a test alarm in 10 seconds", () -> { Scheduler.test(this); toast("Lock your phone now. It rings in 10 seconds."); }), Ui.fill(this, 24)); return page("Alarm health", b);
    }

    // ------------------------------------------------------------------ alarm editor
    private void edit(Alarm a) { if (a == null) { draft = new Alarm(); Calendar c = Calendar.getInstance(); c.add(Calendar.MINUTE, 1); draft.hour = c.get(Calendar.HOUR_OF_DAY); draft.minute = c.get(Calendar.MINUTE); } else draft = a.copy(); push(this::editor); }

    private View wheels(Alarm a) {
        LinearLayout r = Ui.row(this); r.setGravity(Gravity.CENTER); r.setBackground(Ui.round(this, Ui.card, 24)); boolean h24 = h24(); String[] hh = new String[h24 ? 24 : 12], mm = new String[60]; for (int i = 0; i < hh.length; i++) hh[i] = h24 ? String.format(java.util.Locale.US, "%02d", i) : "" + (i == 0 ? 12 : i); for (int i = 0; i < 60; i++) mm[i] = String.format(java.util.Locale.US, "%02d", i);
        int ht = Ui.dp(this, 190); r.addView(new Wheel(this, hh, h24 ? a.hour : a.hour % 12, true, "Hour", i -> a.hour = h24 ? i : a.hour / 12 * 12 + i), new LinearLayout.LayoutParams(Ui.dp(this, 96), ht)); r.addView(Ui.text(this, ":", 40, Ui.text, Ui.SEMI)); r.addView(new Wheel(this, mm, a.minute, true, "Minute", i -> a.minute = i), new LinearLayout.LayoutParams(Ui.dp(this, 96), ht));
        if (!h24) r.addView(new Wheel(this, new String[]{"AM", "PM"}, a.hour / 12, false, "AM or PM", i -> a.hour = a.hour % 12 + i * 12), new LinearLayout.LayoutParams(Ui.dp(this, 80), ht)); return r;
    }
    private View dayPicker(Alarm a) {
        LinearLayout r = Ui.row(this); String[] n = {"S", "M", "T", "W", "T", "F", "S"}, full = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
        for (int i = 0; i < 7; i++) { int k = i; TextView t = Ui.text(this, n[i], 15, Ui.text, Ui.SEMI); t.setGravity(Gravity.CENTER); t.setMinHeight(Ui.dp(this, 46)); t.setContentDescription(full[i]); Runnable paint = () -> { boolean on = (a.days & 1 << k) != 0; t.setBackground(Ui.press(this, on ? Ui.accent : Ui.card2, 14)); t.setTextColor(on ? Ui.accentText : Ui.text); t.setSelected(on); }; paint.run(); Ui.asButton(t); t.setOnClickListener(v -> { a.days ^= 1 << k; paint.run(); }); LinearLayout.LayoutParams w = Ui.weight(); w.rightMargin = i < 6 ? Ui.dp(this, 6) : 0; r.addView(t, w); } return r;
    }
    private void chips(LinearLayout to, String title, String[] names, int sel, java.util.function.IntConsumer set) {
        to.addView(Ui.text(this, title, 14, Ui.text, Ui.SEMI), Ui.fill(this, 16)); LinearLayout r = Ui.row(this); for (int i = 0; i < names.length; i++) { int k = i; LinearLayout.LayoutParams w = Ui.weight(); w.rightMargin = i < names.length - 1 ? Ui.dp(this, 8) : 0; TextView t = Ui.chip(this, names[i], i == sel, () -> { set.accept(k); redraw(); }); t.setPadding(0, 0, 0, 0); r.addView(t, w); } to.addView(r, Ui.fill(this, 10));
    }
    private static int find(int[] a, int v) { for (int i = 0; i < a.length; i++) if (a[i] == v) return i; return -1; }
    private View next() { return Ui.icon(this, R.drawable.ic_next, Ui.dim, 24); }

    private View editor() {
        Alarm a = draft; LinearLayout b = Ui.col(this); b.addView(wheels(a)); b.addView(dayPicker(a), Ui.fill(this, 14));
        LinearLayout c = Ui.card(this); String d = a.mission == Alarm.OFF ? "One tap stops the alarm" : Alarm.MISSION[a.mission] + ", " + new String[]{"easy", "medium", "hard"}[a.level] + ", " + a.rounds + (a.rounds == 1 ? " round" : " rounds");
        c.addView(Ui.item(this, Alarm.MISSION_ICON[a.mission], Ui.accent, "Wake-up mission", d, next(), () -> push(() -> { LinearLayout x = Ui.col(this); missionList(x, draft, true); return page("Wake-up mission", x); }))); c.addView(Ui.divider(this));
        c.addView(Ui.item(this, R.drawable.ic_music, Ui.accent, "Sound", Sounds.name(a) + ", " + a.volume + "%" + (a.gentle ? ", gentle start" : ""), next(), () -> push(() -> { LinearLayout x = Ui.col(this); soundList(x, draft, true); return page("Sound", x); }))); c.addView(Ui.divider(this));
        c.addView(Ui.item(this, R.drawable.ic_sun, Ui.accent, "Wallpaper", Scenes.name(a.scene), next(), () -> push(this::wallpapers))); c.addView(Ui.divider(this));
        c.addView(Ui.item(this, R.drawable.ic_type, Ui.accent, "Name", a.label.isEmpty() ? "Add a name" : a.label, next(), this::rename)); b.addView(c, Ui.fill(this, 14));
        LinearLayout z = Ui.card(this); int[] mins = {0, 5, 10, 15}, max = {1, 3, 5, 99}; z.addView(Ui.item(this, R.drawable.ic_moon, Ui.accent, "Snooze", a.snoozeMin == 0 ? "Off. Get up the first time" : "Rings again after " + a.snoozeMin + " min", null, null)); chips(z, "How long", new String[]{"Off", "5 min", "10 min", "15 min"}, find(mins, a.snoozeMin), i -> a.snoozeMin = mins[i]); if (a.snoozeMin > 0) chips(z, "How many times", new String[]{"1", "3", "5", "No limit"}, find(max, a.snoozeMax), i -> a.snoozeMax = max[i]); b.addView(z, Ui.fill(this, 14));
        LinearLayout w = Ui.card(this); w.addView(Ui.item(this, R.drawable.ic_shield, Ui.accent, "Wake-up check" + (store.pro() ? "" : "  (Pro)"), "5 minutes later it asks if you're up. No answer, and it rings again.", new Ui.Toggle(this, a.wakeCheck && store.pro(), "Wake-up check", on -> { if (on && !store.pro()) { push(this::paywall); return false; } a.wakeCheck = on; return true; }), null)); b.addView(w, Ui.fill(this, 14));
        if (a.id != 0) b.addView(Ui.button(this, "Delete alarm", 0, Ui.dark() ? 0xFFFF9C86 : 0xFFC4391B, () -> { Scheduler.cancel(this, a.id, Scheduler.FIRE); store.delete(a.id); home0(); }), Ui.fill(this, 14));
        LinearLayout l = page(a.id == 0 ? "New alarm" : "Edit alarm", b); l.addView(Ui.primary(this, "Save alarm", () -> { a.on = true; store.save(a); Scheduler.set(this, a); toast("Rings in " + NextTime.in(Scheduler.next(a) - System.currentTimeMillis())); home0(); }), sided(8)); l.addView(Ui.gap(this, 16)); return l;
    }
    private void rename() {
        EditText e = new EditText(this); e.setText(draft.label); e.setHint("Wake up"); e.setSingleLine(); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)}); FrameLayout f = new FrameLayout(this); int p = Ui.dp(this, 22); f.setPadding(p, Ui.dp(this, 8), p, 0); f.addView(e);
        new AlertDialog.Builder(this, Ui.dark() ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Alarm name").setView(f).setPositiveButton("Save", (d, w) -> { draft.label = e.getText().toString().trim(); redraw(); }).setNegativeButton("Cancel", null).show();
    }

    private View radio(boolean on, boolean locked) { if (locked) return Ui.badge(this, "PRO", Ui.AMBER, Ui.INDIGO); if (!on) return null; ImageView i = Ui.icon(this, R.drawable.ic_check, Ui.accent, 26); i.setContentDescription("Selected"); return i; }

    private void missionList(LinearLayout b, Alarm a, boolean full) {
        LinearLayout c = Ui.card(this); int[] show = {Alarm.MATH, Alarm.SHAKE, Alarm.TYPING, Alarm.MEMORY, Alarm.ORDER, Alarm.OFF}; for (int i = 0; i < show.length; i++) { int k = show[i]; boolean lock = Alarm.MISSION_PRO[k] && !store.pro(); if (i > 0) c.addView(Ui.divider(this));
            c.addView(Ui.item(this, Alarm.MISSION_ICON[k], a.mission == k ? Ui.accent : Ui.dim, Alarm.MISSION[k], k == Alarm.OFF ? "One tap stops the alarm" : Alarm.MISSION_INFO[k], radio(a.mission == k, lock), () -> { if (lock) push(this::paywall); else { a.mission = k; redraw(); } })); } b.addView(c, Ui.fill(this, full ? 0 : 20));
        if (a.mission != Alarm.OFF) { LinearLayout o = Ui.card(this); chips(o, "How hard", new String[]{"Easy", "Medium", "Hard"}, a.level, i -> a.level = i); int[] rs = {1, 3, 5, 10}; chips(o, a.mission == Alarm.SHAKE ? "How much shaking" : "How many rounds", a.mission == Alarm.SHAKE ? shakes(a.level, rs) : new String[]{"1", "3", "5", "10"}, find(rs, a.rounds), i -> a.rounds = rs[i]);
            o.addView(Ui.button(this, "Try it", Ui.card2, Ui.text, () -> push(this::tryMission)), Ui.fill(this, 18)); b.addView(o, Ui.fill(this, 14)); }
    }
    private static String[] shakes(int level, int[] r) { String[] s = new String[r.length]; for (int i = 0; i < r.length; i++) s[i] = "" + r[i] * new int[]{10, 20, 40}[level]; return s; }
    private View tryMission() {
        Alarm t = draft.copy(); t.rounds = 1; trying = true; LinearLayout l = Ui.col(this); l.setBackgroundColor(Ui.INDIGO); l.addView(Ui.iconButton(this, R.drawable.ic_close, 0xFFFFFFFF, "Close", this::pop), Ui.lp(this, 48, 48, 6)); Missions[] m = new Missions[1]; m[0] = new Missions(this, t, new Missions.Host() { @Override public void active() { } @Override public void done() { h.post(() -> { toast("Done! That's how you stop the alarm."); pop(); }); } });
        l.addView(m[0].view, new LinearLayout.LayoutParams(-1, 0, 1)); l.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() { @Override public void onViewAttachedToWindow(View v) { } @Override public void onViewDetachedFromWindow(View v) { trying = false; m[0].close(); } }); return l;
    }

    private void soundList(LinearLayout b, Alarm a, boolean full) {
        LinearLayout ch = Ui.row(this); for (int g = 0; g < Sounds.GROUP.length; g++) { int k = g; TextView t = Ui.chip(this, Sounds.GROUP[g], g == soundTab, () -> { soundTab = k; redraw(); }); LinearLayout.LayoutParams p = Ui.lp(this, -2, -2, 0); p.rightMargin = Ui.dp(this, 8); ch.addView(t, p); }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false); hs.addView(ch); int st = soundTab; hs.post(() -> hs.scrollTo(Math.max(0, ch.getChildAt(st).getLeft() - Ui.dp(this, 60)), 0)); b.addView(hs, Ui.fill(this, full ? 0 : 20));
        LinearLayout c = Ui.card(this); boolean first = true; for (int i : Sounds.IN[soundTab]) { String key = Sounds.KEY[i]; boolean lock = Sounds.PRO[i] && !store.pro(), on = a.sound.equals(key); if (!first) c.addView(Ui.divider(this)); first = false; boolean live = playing.equals(key);
            c.addView(Ui.item(this, live ? R.drawable.ic_stop : R.drawable.ic_play, on || live ? Ui.accent : Ui.dim, Sounds.NAME[i], live ? "Playing" : null, radio(on, lock), () -> { if (!lock) a.sound = key; if (playing.equals(key)) hush(); else listen(key, a.volume); redraw(); if (lock && !playing.equals(key)) push(this::paywall); })); } b.addView(c, Ui.fill(this, 14));
        LinearLayout o = Ui.card(this); boolean mine = a.sound.startsWith("content:"); o.addView(Ui.item(this, R.drawable.ic_bell, mine ? Ui.accent : Ui.dim, "A ringtone from my phone", mine ? Sounds.name(a) : "Choose from your phone's own sounds", radio(mine, false), () -> { try { startActivityForResult(new Intent(RingtoneManager.ACTION_RINGTONE_PICKER).putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM | RingtoneManager.TYPE_RINGTONE).putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false), 5); } catch (android.content.ActivityNotFoundException e) { toast("This phone has no ringtone picker"); } })); o.addView(Ui.divider(this));
        boolean song = a.sound.startsWith("music_"); o.addView(Ui.item(this, R.drawable.ic_music, song ? Ui.accent : Ui.dim, "My own music", song ? Sounds.name(a) : "Use any song or recording on your phone", radio(song, false), () -> pick(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 7))); o.addView(Ui.divider(this));
        boolean none = a.sound.equals("none"); o.addView(Ui.item(this, R.drawable.ic_shake, none ? Ui.accent : Ui.dim, "Vibration only", null, radio(none, false), () -> { a.sound = "none"; a.vibrate = true; hush(); redraw(); })); b.addView(o, Ui.fill(this, 14));
        LinearLayout v = Ui.card(this); LinearLayout r = Ui.row(this); r.addView(Ui.text(this, "Volume", 15, Ui.text, Ui.SEMI), Ui.weight()); TextView pc = Ui.text(this, a.volume + "%", 15, Ui.text, Ui.SEMI); r.addView(pc); v.addView(r); SeekBar s = new SeekBar(this); s.setContentDescription("Volume"); s.setMax(90); s.setProgress(a.volume - 10); s.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.accent)); s.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.accent));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { @Override public void onProgressChanged(SeekBar x, int i, boolean u) { a.volume = i + 10; pc.setText(a.volume + "%"); } @Override public void onStartTrackingTouch(SeekBar x) { } @Override public void onStopTrackingTouch(SeekBar x) { } }); s.setMinimumHeight(Ui.dp(this, 48)); v.addView(s, Ui.fill(this, 6));
        v.addView(Ui.item(this, 0, 0, "Gentle start", "Starts soft, full volume after 30 seconds", new Ui.Toggle(this, a.gentle, "Gentle start", on -> { a.gentle = on; return true; }), null)); v.addView(Ui.item(this, 0, 0, "Vibrate", null, new Ui.Toggle(this, a.vibrate, "Vibrate", on -> { a.vibrate = on; return true; }), null)); b.addView(v, Ui.fill(this, 14));
    }
    private void listen(String key, int vol) {
        hush(); try { preview = new MediaPlayer(); preview.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()); try (android.content.res.AssetFileDescriptor f = getResources().openRawResourceFd(Sounds.res(key))) { preview.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); } float g = Math.min(1, vol / 100f); preview.setVolume(g, g); preview.setLooping(true); preview.prepare(); preview.start(); playing = key; } catch (Exception e) { hush(); }
    }
    private void hush() { if (preview != null) { preview.release(); preview = null; } playing = ""; }
    @Override protected void onActivityResult(int q, int res, Intent i) {
        if ((q == 6 || q == 7) && res == RESULT_OK && i != null && i.getData() != null && draft != null) {
            Uri f = i.getData(); try { if (q == 6) { draft.photo = Own.photo(this, f); draft.scene = Scenes.PHOTO; toast("Your photo is set"); if (stack.size() > 1) stack.pop(); } else { draft.sound = Own.music(this, f); draft.soundName = Own.title(this, f); toast(draft.soundName + " is set"); } }
            catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { toast(q == 6 ? "That picture can't be opened. Try another one." : "That file can't be used. It must be music under 25 MB."); }
            return;
        }
        if (q != 5 || res != RESULT_OK || i == null || draft == null) return; @SuppressWarnings("deprecation") Uri u = i.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI); if (u == null) return;
        draft.sound = u.toString(); try { draft.soundName = String.valueOf(RingtoneManager.getRingtone(this, u).getTitle(this)); } catch (RuntimeException e) { draft.soundName = "Phone ringtone"; } if (!u.toString().startsWith("content:")) draft.sound = "beep";
    }

    private View card(View face, String name, boolean lock, boolean on, Runnable r) {
        LinearLayout c = Ui.col(this); FrameLayout f = new FrameLayout(this); f.setClipToOutline(true); f.setBackground(Ui.round(this, Ui.card2, 18)); f.addView(face, new FrameLayout.LayoutParams(-1, -1));
        if (lock) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); int m = Ui.dp(this, 8); p.setMargins(m, m, m, m); f.addView(Ui.badge(this, "PRO", Ui.AMBER, Ui.INDIGO), p); }
        if (on) { android.graphics.drawable.GradientDrawable g = Ui.round(this, 0, 18); g.setStroke(Ui.dp(this, 4), Ui.accent); f.setForeground(g); }
        c.addView(f, new LinearLayout.LayoutParams(-1, Ui.dp(this, 196))); TextView t = Ui.text(this, name, 13, Ui.text, Ui.SEMI); t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END); c.addView(t, Ui.fill(this, 8));
        Ui.asButton(c); c.setContentDescription(name); c.setSelected(on); c.setOnClickListener(v -> r.run()); LinearLayout.LayoutParams w = Ui.lp(this, 116, -2, 0); w.rightMargin = Ui.dp(this, 12); c.setLayoutParams(w); return c;
    }
    private View wallpapers() {
        LinearLayout b = Ui.col(this); LinearLayout own = Ui.card(this); boolean mine = draft.scene == Scenes.PHOTO;
        own.addView(Ui.item(this, R.drawable.ic_add, Ui.accent, "Use my own photo", mine ? "Your photo is on this alarm. Tap to change it." : "Pick any picture from your phone", radio(mine, false), () -> pick(Build.VERSION.SDK_INT >= 33 ? new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES) : new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 6))); b.addView(own);
        for (int i = 0; i < Scenes.GROUP.length; i++) {
            b.addView(Ui.text(this, Scenes.GROUP[i], 17, Ui.text, Ui.SEMI), Ui.fill(this, 24)); android.widget.HorizontalScrollView h = new android.widget.HorizontalScrollView(this); h.setHorizontalScrollBarEnabled(false); h.setClipToPadding(false); LinearLayout r = Ui.row(this);
            for (int k : Scenes.IN[i]) r.addView(card(new Scenes(this, k, false), Scenes.NAME[k], Scenes.pro(k) && !store.pro(), draft.scene == k, () -> push(() -> scene(k)))); h.addView(r); b.addView(h, Ui.fill(this, 12));
        } return page("Wallpaper", b);
    }
    private void pick(Intent i, int code) { try { startActivityForResult(i, code); } catch (android.content.ActivityNotFoundException e) { toast("No app on this phone can pick that"); } }
    private View scene(int k) {
        FrameLayout f = new FrameLayout(this); f.addView(new Scenes(this, k, true), new FrameLayout.LayoutParams(-1, -1)); f.addView(Scenes.shade(this), new FrameLayout.LayoutParams(-1, -1)); boolean lock = Scenes.pro(k) && !store.pro(); LinearLayout l = Ui.col(this); l.addView(Ui.iconButton(this, R.drawable.ic_back, 0xFFFFFFFF, "Back", this::pop), Ui.lp(this, 48, 48, 4)); TextView t = Ui.text(this, clock(draft.hour * 60 + draft.minute), 50, 0xFFFFFFFF, Ui.BOLD); t.setShadowLayer(14, 0, 2, 0x80000000); t.setGravity(Gravity.CENTER); l.addView(t, Ui.fill(this, 16)); l.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1)); l.addView(Ui.button(this, lock ? "Unlock with Pro" : "Use " + Scenes.NAME[k], Ui.AMBER, Ui.INDIGO, () -> { if (lock) push(this::paywall); else { draft.scene = k; stack.pop(); pop(); } }), sided(0)); l.addView(Ui.gap(this, 24)); f.addView(l, new FrameLayout.LayoutParams(-1, -1)); return f;
    }

    // ------------------------------------------------------------------ Pro
    private String plan = Pro.YEARLY;
    private View paywall() {
        LinearLayout l = Ui.col(this), b = Ui.col(this); if (store.pro()) { b.addView(Ui.title(this, "You have Pro")); b.addView(Ui.body(this, "Thank you. Every mission, sound and wallpaper is unlocked."), Ui.fill(this, 10)); b.addView(Ui.button(this, "Manage in Google Play", Ui.card2, Ui.text, this::manage), Ui.fill(this, 24)); return page("Smart Alarm Pro", b); }
        FrameLayout f = new FrameLayout(this); Scenes s = new Scenes(this, Scenes.NEWYEAR, true); s.rounded(24); f.addView(s, new FrameLayout.LayoutParams(-1, -1)); b.addView(f, new LinearLayout.LayoutParams(-1, Ui.dp(this, 170))); b.addView(Ui.title(this, "Wake up on time, all year"), Ui.fill(this, 20));
        int[] ic = {R.drawable.ic_grid, R.drawable.ic_shield, R.drawable.ic_music, R.drawable.ic_sun}; String[] tx = {"3 more missions: typing, memory tiles, number order", "Wake-up check, so you don't fall back asleep", Sounds.proCount() + " more ringtones, including the loud siren", Scenes.proCount() + " more moving wallpapers"}; for (int i = 0; i < 4; i++) { LinearLayout r = Ui.row(this); r.addView(Ui.icon(this, ic[i], Ui.accent, 22)); TextView t = Ui.text(this, tx[i], 14.5f, Ui.text, Ui.REG); t.setPadding(Ui.dp(this, 12), 0, 0, 0); r.addView(t, Ui.weight()); b.addView(r, Ui.fill(this, 13)); } b.addView(Ui.gap(this, 10));
        option(b, Pro.YEARLY, "Yearly", " a year", "BDT 2,250"); option(b, Pro.MONTHLY, "Monthly", " a month", "BDT 275"); option(b, Pro.LIFETIME, "Lifetime", " once", "BDT 5,400");
        String pr = pro.price(plan); boolean tr = pro.trial(plan); String small = pr == null ? "Prices come from Google Play and appear when the plans are available." : plan.equals(Pro.LIFETIME) ? "One payment of " + pr + ". No renewal." : (tr ? "Free for 7 days, then " : "") + pr + (plan.equals(Pro.YEARLY) ? " every year" : " every month") + " until you cancel. Cancel any time in Google Play.";
        LinearLayout p = page("Smart Alarm Pro", b); p.addView(Ui.primary(this, pr != null && tr ? "Start 7 days free" : "Continue", () -> { if (!pro.buy(this, plan)) toast("Google Play isn't showing this plan yet. Please try again later."); }), sided(8)); TextView n = Ui.text(this, small, 12, Ui.dim, Ui.REG); n.setGravity(Gravity.CENTER); p.addView(n, sided(10));
        LinearLayout r = Ui.row(this); r.setGravity(Gravity.CENTER); r.addView(link("Restore purchase", () -> { pro.refresh(); toast("Checking Google Play"); })); r.addView(link("Manage plan", this::manage)); p.addView(r); p.addView(Ui.gap(this, 6)); return p;
    }
    private TextView link(String s, Runnable r) { TextView t = Ui.text(this, s, 12.5f, Ui.accent, Ui.SEMI); t.setGravity(Gravity.CENTER); t.setMinHeight(Ui.dp(this, 46)); t.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0); Ui.asButton(t); t.setOnClickListener(v -> r.run()); return t; }
    private void manage() { open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/account/subscriptions?package=" + getPackageName()))); }
    private void option(LinearLayout b, String id, String name, String per, String planned) {
        boolean on = plan.equals(id); String pr = pro.price(id); LinearLayout r = Ui.row(this); android.graphics.drawable.GradientDrawable g = Ui.round(this, Ui.card, 16); g.setStroke(Ui.dp(this, on ? 2.5f : 1), on ? Ui.accent : Ui.line); r.setBackground(g); int p = Ui.dp(this, 16); r.setPadding(p, p, p, p); LinearLayout t = Ui.col(this); t.addView(Ui.text(this, name, 15.5f, Ui.text, Ui.SEMI)); String sub = id.equals(Pro.LIFETIME) ? "Pay once, keep forever" : pro.trial(id) ? "7 days free first" : id.equals(Pro.YEARLY) ? "Best value" : "Cancel any time"; t.addView(Ui.text(this, sub, 12.5f, Ui.dim, Ui.REG), Ui.fill(this, 5)); r.addView(t, Ui.weight());
        r.addView(Ui.text(this, pr != null ? pr + per : BuildConfig.DEBUG ? planned + per : "", 14.5f, Ui.text, Ui.SEMI)); r.setSelected(on); Ui.asButton(r); r.setOnClickListener(v -> { plan = id; redraw(); }); b.addView(r, Ui.fill(this, 10));
    }
}
