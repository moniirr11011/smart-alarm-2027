package com.monirul.smartalarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONObject;

import java.util.TimeZone;

/** Hands alarm times to Android. setAlarmClock is the strongest kind: it rings through battery saving and Doze. */
final class Scheduler {
    static final String FIRE = "fire", SNOOZE = "snooze", CHECK = "check", CHECK_FAIL = "checkfail", GUARD = "guard", BED = "bed", TEST = "test";
    static final int CODE_SNOOZE = 900_001, CODE_CHECK = 900_002, CODE_GUARD = 900_003, CODE_BED = 900_004, CODE_TEST = 900_005;

    private Scheduler() {}

    static PendingIntent pi(Context c, int code, String action, int id) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(action).putExtra("id", id);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static boolean canExact(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private static void clock(Context c, long at, PendingIntent op) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        if (canExact(c)) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), op);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op);
    }

    private static void quiet(Context c, long at, PendingIntent op) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op);
    }

    static long next(Alarm a) {
        long n = NextTime.after(System.currentTimeMillis(), a.hour, a.minute, a.days, TimeZone.getDefault());
        return a.days != 0 && a.skip == n ? NextTime.after(n, a.hour, a.minute, a.days, TimeZone.getDefault()) : n; // skipped once by the person
    }

    static void set(Context c, Alarm a) {
        if (a.on) clock(c, next(a), pi(c, a.id, FIRE, a.id)); else cancel(c, a.id, FIRE);
    }
    static void cancel(Context c, int code, String action) { c.getSystemService(AlarmManager.class).cancel(pi(c, code, action, code)); }

    static void snooze(Context c, Alarm a, int used, long at) {
        new Store(c).pending(SNOOZE, at, a, used);
        clock(c, at, pi(c, CODE_SNOOZE, SNOOZE, a.id));
    }
    static void cancelSnooze(Context c) { cancel(c, CODE_SNOOZE, SNOOZE); new Store(c).clearPending(SNOOZE); }

    static void check(Context c, Alarm a, String kind, long at) {
        new Store(c).pending(CHECK, at, a, 0);
        quiet(c, at, pi(c, CODE_CHECK, kind, a.id));
    }
    static void cancelCheck(Context c) {
        cancel(c, CODE_CHECK, CHECK); cancel(c, CODE_CHECK, CHECK_FAIL); new Store(c).clearPending(CHECK);
    }

    /** While ringing: if the app is killed, Android starts it again within a minute. */
    static void guard(Context c) { quiet(c, System.currentTimeMillis() + 60_000, pi(c, CODE_GUARD, GUARD, 0)); }
    static void cancelGuard(Context c) { cancel(c, CODE_GUARD, GUARD); }

    static void test(Context c) { clock(c, System.currentTimeMillis() + 10_000, pi(c, CODE_TEST, TEST, 0)); }

    static void bedtime(Context c) {
        Store s = new Store(c);
        int m = s.num("bed", -1);
        if (m < 0) cancel(c, CODE_BED, BED);
        else quiet(c, NextTime.after(System.currentTimeMillis(), m / 60, m % 60, 127, TimeZone.getDefault()), pi(c, CODE_BED, BED, 0));
    }

    /** After a restart, an update, or a clock or time zone change. */
    static void all(Context c) {
        Store s = new Store(c);
        for (Alarm a : s.alarms()) set(c, a);
        bedtime(c);
        long now = System.currentTimeMillis();
        JSONObject z = s.pending(SNOOZE);
        if (z != null) snooze(c, Alarm.from(z.optJSONObject("a")), z.optInt("z"), Math.max(now + 3000, z.optLong("at")));
        JSONObject k = s.pending(CHECK);
        if (k != null) check(c, Alarm.from(k.optJSONObject("a")), CHECK, Math.max(now + 3000, k.optLong("at")));
    }
}
