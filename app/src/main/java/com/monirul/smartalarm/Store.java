package com.monirul.smartalarm;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Saved in device-protected storage, so alarms can be read before the phone is unlocked after a restart.
 * commit() is deliberate: an alarm must be on disk before anything else happens.
 */
@SuppressLint("ApplySharedPref")
final class Store {
    private final SharedPreferences p;

    Store(Context c) { p = c.createDeviceProtectedStorageContext().getSharedPreferences("smartalarm", Context.MODE_PRIVATE); }

    List<Alarm> alarms() {
        List<Alarm> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("alarms", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(Alarm.from(a.getJSONObject(i)));
        } catch (JSONException ignored) { }
        out.sort((x, y) -> (x.hour * 60 + x.minute) - (y.hour * 60 + y.minute));
        return out;
    }

    Alarm alarm(int id) { for (Alarm a : alarms()) if (a.id == id) return a; return null; }

    void save(Alarm n) {
        List<Alarm> l = alarms();
        if (n.id == 0) { n.id = p.getInt("nextId", 1); p.edit().putInt("nextId", n.id + 1).commit(); }
        l.removeIf(a -> a.id == n.id);
        l.add(n);
        write(l);
    }

    void delete(int id) { List<Alarm> l = alarms(); l.removeIf(a -> a.id == id); write(l); }

    private void write(List<Alarm> l) {
        JSONArray a = new JSONArray();
        for (Alarm x : l) a.put(x.json());
        p.edit().putString("alarms", a.toString()).commit();
    }

    // ---- the alarm that is ringing right now; survives the app being killed or the phone being switched off
    void ringing(Alarm a, long since, int snoozes) {
        try {
            p.edit().putString("ring", new JSONObject().put("a", a.json()).put("t", since).put("z", snoozes).toString()).commit();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    JSONObject ringing() {
        try { String s = p.getString("ring", null); return s == null ? null : new JSONObject(s); } catch (JSONException e) { return null; }
    }
    void clearRinging() { p.edit().remove("ring").commit(); }

    // ---- times of pending snooze / wake-up check, so they are set again after a restart
    void pending(String kind, long at, Alarm a, int snoozes) {
        try {
            p.edit().putString("pend_" + kind, new JSONObject().put("at", at).put("a", a.json()).put("z", snoozes).toString()).commit();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    JSONObject pending(String kind) {
        try { String s = p.getString("pend_" + kind, null); return s == null ? null : new JSONObject(s); } catch (JSONException e) { return null; }
    }
    void clearPending(String kind) { p.edit().remove("pend_" + kind).commit(); }

    // ---- history for the report
    void log(long rang, long stopped, int snoozes, int mission, boolean missed) {
        try {
            JSONArray h = history(), n = new JSONArray();
            for (int i = Math.max(0, h.length() - 119); i < h.length(); i++) n.put(h.get(i));
            n.put(new JSONObject().put("r", rang).put("s", stopped).put("z", snoozes).put("m", mission).put("x", missed));
            p.edit().putString("history", n.toString()).commit();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    JSONArray history() { try { return new JSONArray(p.getString("history", "[]")); } catch (JSONException e) { return new JSONArray(); } }

    // ---- nights, newest last; only the last 14 are kept, with their clips
    void sleep(JSONObject n, Context c) {
        JSONArray h = nights(), o = new JSONArray(); for (int i = 0; i < h.length(); i++) if (i >= h.length() - 13) o.put(h.opt(i)); else { JSONArray l = h.optJSONObject(i).optJSONArray("l"); for (int k = 0; l != null && k < l.length(); k++) { String f = l.optJSONObject(k).optString("f"); if (!f.isEmpty() && !Own.file(c, f).delete()) android.util.Log.i("SmartAlarm", "clip already gone"); } }
        o.put(n); p.edit().putString("nights", o.toString()).commit();
    }
    JSONArray nights() { try { return new JSONArray(p.getString("nights", "[]")); } catch (JSONException e) { return new JSONArray(); } }

    boolean flag(String k, boolean def) { return p.getBoolean(k, def); }
    void set(String k, boolean v) { p.edit().putBoolean(k, v).commit(); }
    int num(String k, int def) { return p.getInt(k, def); }
    void set(String k, int v) { p.edit().putInt(k, v).commit(); }
    boolean pro() { return p.getBoolean("pro", false) || (BuildConfig.DEBUG && p.getBoolean("preview", false)) || demoOn(); }
    static final long DEMO = 24L * 60 * 60 * 1000;
    static boolean demoLive(long start, long now) { return start > 0 && now >= start && now < start + DEMO; }
    boolean demoOn() { return demoLive(p.getLong("demo_start", 0), System.currentTimeMillis()); }
    /** False if this install has already had its demo. */
    boolean startDemo() { if (p.getLong("demo_start", 0) != 0) return false; return p.edit().putLong("demo_start", System.currentTimeMillis()).commit(); }
}
