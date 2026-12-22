package com.monirul.smartalarm;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;

public final class App extends Application {
    static final String CH_RING = "ring", CH_INFO = "info";

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel r = new NotificationChannel(CH_RING, "Ringing alarms", NotificationManager.IMPORTANCE_HIGH);
        r.setDescription("Shows the alarm screen when an alarm rings");
        r.setSound(null, null); // the alarm service plays the sound itself
        r.enableVibration(false);
        r.setBypassDnd(true);
        r.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
        NotificationChannel i = new NotificationChannel(CH_INFO, "Wake-up check and bedtime", NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(r);
        nm.createNotificationChannel(i);
    }
}
