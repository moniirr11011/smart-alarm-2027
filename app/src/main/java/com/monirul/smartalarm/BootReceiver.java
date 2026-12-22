package com.monirul.smartalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

/** Phone restarted, app updated, or clock changed: set everything again and finish an alarm that was cut off. */
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String act = String.valueOf(i.getAction());
        switch (act) {
            case Intent.ACTION_LOCKED_BOOT_COMPLETED: case Intent.ACTION_BOOT_COMPLETED: case Intent.ACTION_MY_PACKAGE_REPLACED:
            case Intent.ACTION_TIME_CHANGED: case Intent.ACTION_TIMEZONE_CHANGED: break;
            default: return;
        }
        Scheduler.all(c);
        JSONObject r = new Store(c).ringing();
        if (r != null && RingService.self == null) RingService.resume(c);
    }
}
