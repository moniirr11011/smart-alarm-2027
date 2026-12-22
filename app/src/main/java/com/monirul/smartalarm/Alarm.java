package com.monirul.smartalarm;

import org.json.JSONException;
import org.json.JSONObject;

/** One alarm and everything the person chose for it. */
final class Alarm {
    static final int OFF = 0, MATH = 1, SHAKE = 2, TYPING = 3, MEMORY = 4, ORDER = 5;
    static final String[] MISSION = {"No mission", "Math", "Shake", "Typing", "Memory tiles", "Number order"};
    static final String[] MISSION_INFO = {
            "One tap stops the alarm", "Solve sums to stop the alarm", "Shake the phone hard to stop the alarm",
            "Type a sentence with no mistakes", "Remember which tiles lit up", "Tap scattered numbers in order"};
    static final int[] MISSION_ICON = {R.drawable.ic_off, R.drawable.ic_calc, R.drawable.ic_shake, R.drawable.ic_type, R.drawable.ic_grid, R.drawable.ic_order};
    static final boolean[] MISSION_PRO = {false, false, false, true, true, true};

    int id, hour = 7, minute = 0, days = 0;
    boolean on = true, gentle = true, vibrate = true, wakeCheck = false;
    String label = "", sound = "chimes", soundName = "", photo = "";
    int mission = MATH, level = 1, rounds = 3, volume = 85, snoozeMin = 5, snoozeMax = 3, scene = 0;

    JSONObject json() {
        try {
            return new JSONObject().put("id", id).put("h", hour).put("m", minute).put("d", days).put("on", on)
                    .put("g", gentle).put("v", vibrate).put("wc", wakeCheck).put("l", label).put("s", sound).put("sn", soundName)
                    .put("mi", mission).put("lv", level).put("r", rounds).put("vol", volume).put("zm", snoozeMin).put("zx", snoozeMax).put("sc", scene).put("ph", photo);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    static Alarm from(JSONObject o) {
        Alarm a = new Alarm();
        a.id = o.optInt("id"); a.hour = o.optInt("h", 7); a.minute = o.optInt("m"); a.days = o.optInt("d"); a.on = o.optBoolean("on");
        a.gentle = o.optBoolean("g", true); a.vibrate = o.optBoolean("v", true); a.wakeCheck = o.optBoolean("wc");
        a.label = o.optString("l"); a.sound = o.optString("s", "chimes"); a.soundName = o.optString("sn");
        a.mission = o.optInt("mi", MATH); a.level = o.optInt("lv", 1); a.rounds = o.optInt("r", 3); a.volume = o.optInt("vol", 85);
        a.snoozeMin = o.optInt("zm", 5); a.snoozeMax = o.optInt("zx", 3); a.scene = o.optInt("sc"); a.photo = o.optString("ph");
        return a;
    }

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
