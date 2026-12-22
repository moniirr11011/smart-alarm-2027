package com.monirul.smartalarm;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

/** Everything Android can hold back from an alarm app: is it allowed, and which screen allows it. */
final class Perms {
    static final int NOTIFY = 0, EXACT = 1, FULL = 2, BATTERY = 3, OVERLAY = 4, DND = 5, COUNT = 6, NEEDED = 5;
    static final String[] NAME = {"Notifications", "Exact alarm time", "Show on lock screen", "No battery limits", "Display over other apps", "Do Not Disturb access"};
    static final String[] WHY = {
            "Android shows the ringing alarm as a notification. Without this there is no alarm screen.",
            "Lets the alarm ring at the exact minute, even in battery saver.",
            "Opens the alarm screen when the phone is locked.",
            "Stops the phone from putting the app to sleep before your alarm.",
            "Brings you back to the alarm if you leave it, and opens it when you are using the phone.",
            "Optional. Lets the alarm screen appear while Do Not Disturb is on."};
    static final int[] ICON = {R.drawable.ic_bell, R.drawable.ic_clock, R.drawable.ic_screen, R.drawable.ic_battery, R.drawable.ic_layers, R.drawable.ic_dnd};

    private Perms() {}

    static boolean ok(Context c, int p) {
        switch (p) {
            case NOTIFY: return c.getSystemService(NotificationManager.class).areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED);
            case EXACT: return Scheduler.canExact(c);
            case FULL: return Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager.class).canUseFullScreenIntent();
            case BATTERY: return c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName());
            case OVERLAY: return Settings.canDrawOverlays(c);
            default: return c.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
        }
    }
    static int missing(Context c) { int n = 0; for (int i = 0; i < NEEDED; i++) if (!ok(c, i)) n++; return n; }

    @SuppressLint("BatteryLife")
    static void ask(Activity a, int p) {
        Uri me = Uri.parse("package:" + a.getPackageName());
        switch (p) {
            case NOTIFY:
                Store s = new Store(a);
                if (Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        && (!s.flag("askedNote", false) || a.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
                    s.set("askedNote", true); a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                } else open(a, new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName()));
                break;
            case EXACT: if (Build.VERSION.SDK_INT >= 31) open(a, new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, me)); break;
            case FULL: if (Build.VERSION.SDK_INT >= 34) open(a, new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, me)); break;
            case BATTERY: open(a, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, me)); break;
            case OVERLAY: open(a, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me)); break;
            default: open(a, new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        }
    }
    private static void open(Activity a, Intent i) {
        try { a.startActivity(i); }
        catch (ActivityNotFoundException | SecurityException e) { a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName()))); }
    }
    static String makerTip() {
        String m = Build.MANUFACTURER.toLowerCase(java.util.Locale.ROOT);
        if (m.contains("samsung")) return "Samsung: open Settings > Battery > Background usage limits > Never sleeping apps, and add Smart Alarm.";
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) return "Xiaomi: open App info > Autostart and switch it on. Then Other permissions > Show on Lock screen.";
        if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus")) return "OPPO, realme, OnePlus: open App info > Battery usage and allow background activity and auto launch.";
        if (m.contains("vivo")) return "vivo: open Settings > Battery > Background power consumption and allow Smart Alarm.";
        if (m.contains("huawei") || m.contains("honor")) return "Huawei, Honor: open Settings > Battery > App launch, choose Manage manually and switch all three on.";
        return "";
    }
}
