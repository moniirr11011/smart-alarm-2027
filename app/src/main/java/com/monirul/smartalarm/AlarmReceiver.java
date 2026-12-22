package com.monirul.smartalarm;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

/** Android calls this at the exact time of an alarm. */
public final class AlarmReceiver extends BroadcastReceiver {
    static final int NOTE_CHECK = 2, NOTE_BED = 3;
    static final String AWAKE = "awake";

    @Override public void onReceive(Context c, Intent i) {
        Store s = new Store(c);
        String act = String.valueOf(i.getAction());
        switch (act) {
            case Scheduler.FIRE: {
                Alarm a = s.alarm(i.getIntExtra("id", 0));
                if (a == null || !a.on) return;
                if (a.days == 0) { a.on = false; s.save(a); } else Scheduler.set(c, a);
                Scheduler.cancelSnooze(c); Scheduler.cancelCheck(c);
                RingService.ring(c, a, 0, System.currentTimeMillis());
                break;
            }
            case Scheduler.SNOOZE: {
                JSONObject p = s.pending(Scheduler.SNOOZE);
                s.clearPending(Scheduler.SNOOZE);
                if (p != null) RingService.ring(c, Alarm.from(p.optJSONObject("a")), p.optInt("z"), System.currentTimeMillis());
                break;
            }
            case Scheduler.TEST: {
                Alarm a = new Alarm();
                a.label = "Test alarm"; a.volume = 60; a.rounds = 1; a.scene = Scenes.NEWYEAR; a.id = -1;
                RingService.ring(c, a, 0, System.currentTimeMillis());
                break;
            }
            case Scheduler.GUARD:
                if (s.ringing() != null) { if (RingService.self == null) RingService.resume(c); else Scheduler.guard(c); }
                break;
            case Scheduler.CHECK: {
                JSONObject p = s.pending(Scheduler.CHECK);
                if (p == null) return;
                Alarm a = Alarm.from(p.optJSONObject("a"));
                PendingIntent ok = Scheduler.pi(c, 900_010, AWAKE, 0);
                Notification n = new Notification.Builder(c, App.CH_INFO).setSmallIcon(R.drawable.ic_sun).setColor(0xFFFF6B4A)
                        .setContentTitle("Are you still awake?").setContentText("Tap within 2 minutes or the alarm rings again")
                        .setContentIntent(ok).setAutoCancel(true).setOngoing(true).setCategory(Notification.CATEGORY_ALARM)
                        .addAction(new Notification.Action.Builder(null, "Yes, I'm awake", ok).build()).build();
                c.getSystemService(NotificationManager.class).notify(NOTE_CHECK, n);
                Scheduler.check(c, a, Scheduler.CHECK_FAIL, System.currentTimeMillis() + 120_000);
                break;
            }
            case Scheduler.CHECK_FAIL: {
                JSONObject p = s.pending(Scheduler.CHECK);
                s.clearPending(Scheduler.CHECK);
                c.getSystemService(NotificationManager.class).cancel(NOTE_CHECK);
                if (p != null) RingService.ring(c, Alarm.from(p.optJSONObject("a")), 0, System.currentTimeMillis());
                break;
            }
            case AWAKE:
                Scheduler.cancelCheck(c);
                c.getSystemService(NotificationManager.class).cancel(NOTE_CHECK);
                break;
            case Scheduler.BED: {
                Scheduler.bedtime(c);
                Notification n = new Notification.Builder(c, App.CH_INFO).setSmallIcon(R.drawable.ic_moon).setColor(0xFF5B2A9D)
                        .setContentTitle("Time to wind down").setContentText("Put the phone away soon for a good night's sleep").setAutoCancel(true)
                        .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build();
                c.getSystemService(NotificationManager.class).notify(NOTE_BED, n);
                break;
            }
            default:
        }
    }
}
