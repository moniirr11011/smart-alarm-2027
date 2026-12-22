package com.monirul.smartalarm;

import org.json.JSONException;
import org.json.JSONObject;

/** One alarm and everything the person chose for it. */
final class Alarm {
    static final int OFF = Kinds.OFF, MATH = Kinds.MATH;

    int id, hour = 7, minute = 0, days = 0;
    boolean on = true, gentle = true, vibrate = true, wakeCheck = false;
    String label = "", sound = "chimes", soundName = "", photo = "", code = "", shot = "", more = "";
    boolean speak = false;
    long skip = 0;
    int mission = MATH, level = 1, rounds = 3, volume = 85, snoozeMin = 5, snoozeMax = 3, scene = 0;

    JSONObject json() {
        try {
            return new JSONObject().put("id", id).put("h", hour).put("m", minute).put("d", days).put("on", on)
                    .put("g", gentle).put("v", vibrate).put("wc", wakeCheck).put("l", label).put("s", sound).put("sn", soundName)
                    .put("mi", mission).put("lv", level).put("r", rounds).put("vol", volume).put("zm", snoozeMin).put("zx", snoozeMax).put("sc", scene).put("ph", photo).put("cd", code).put("st", shot).put("mo", more).put("sp", speak).put("sk", skip);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    static Alarm from(JSONObject o) {
        Alarm a = new Alarm();
        a.id = o.optInt("id"); a.hour = o.optInt("h", 7); a.minute = o.optInt("m"); a.days = o.optInt("d"); a.on = o.optBoolean("on");
        a.gentle = o.optBoolean("g", true); a.vibrate = o.optBoolean("v", true); a.wakeCheck = o.optBoolean("wc");
        a.label = o.optString("l"); a.sound = o.optString("s", "chimes"); a.soundName = o.optString("sn");
        a.mission = o.optInt("mi", MATH); a.level = o.optInt("lv", 1); a.rounds = o.optInt("r", 3); a.volume = o.optInt("vol", 85);
        a.snoozeMin = o.optInt("zm", 5); a.snoozeMax = o.optInt("zx", 3); a.scene = o.optInt("sc"); a.photo = o.optString("ph"); a.code = o.optString("cd"); a.shot = o.optString("st"); a.more = o.optString("mo"); a.speak = o.optBoolean("sp"); a.skip = o.optLong("sk");
        return a;
    }

    /** All missions in order, each {kind, level, rounds}. Extra ones are kept as "kind,level,rounds;". */
    java.util.List<int[]> plan() {
        java.util.List<int[]> l = new java.util.ArrayList<>(); l.add(new int[]{mission, level, rounds});
        for (String x : more.split(";")) { String[] p = x.split(","); if (p.length == 3) l.add(new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])}); }
        return l;
    }
    void plan(java.util.List<int[]> l) {
        if (l.isEmpty()) l.add(new int[]{OFF, 1, 1}); int[] f = l.get(0); mission = f[0]; level = f[1]; rounds = f[2]; StringBuilder b = new StringBuilder(); for (int i = 1; i < l.size(); i++) b.append(l.get(i)[0]).append(',').append(l.get(i)[1]).append(',').append(l.get(i)[2]).append(';'); more = b.toString();
    }
    String missions() { StringBuilder b = new StringBuilder(); for (int[] m : plan()) b.append(b.length() > 0 ? " + " : "").append(Kinds.NAME[m[0]]); return b.toString(); }

    Alarm copy() { return from(json()); }

    String daysText() {
        if (days == 0) return "Once";
        if (days == 127) return "Every day";
        if (days == 0b0111110) return "Mon to Fri";
        String[] n = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((days & 1 << i) != 0) b.append(b.length() > 0 ? ", " : "").append(n[i]);
        return b.toString();
    }
}
