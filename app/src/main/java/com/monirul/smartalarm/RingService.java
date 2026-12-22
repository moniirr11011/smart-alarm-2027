package com.monirul.smartalarm;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.Log;

import org.json.JSONObject;

/** The part that actually rings. Runs in the foreground until the mission is done. */
public final class RingService extends Service {
    private static final String TAG = "SmartAlarm";
    private static final int NOTE = 1;
    private static final long GIVE_UP = 60 * 60_000L, GENTLE = 30_000L;
    private static final AudioAttributes ALARM = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();

    @SuppressLint("StaticFieldLeak") static RingService self;

    Alarm alarm;
    int snoozes;
    long since;

    private final Handler h = new Handler(Looper.getMainLooper());
    private MediaPlayer mp;
    private AudioManager am;
    private AudioFocusRequest focus;
    private PowerManager.WakeLock lock;
    private int oldVolume = -1;
    private long startedAt, quietUntil, lastGuard, lastFront, muteUntil, lastTalk, lastWake;
    private android.speech.tts.TextToSpeech tts;

    static void ring(Context c, Alarm a, int snoozes, long since) {
        if (self != null && self.alarm != null) { Log.i(TAG, "already ringing"); return; } // two alarms at once ring as one
        new Store(c).ringing(a, since, snoozes);
        resume(c);
    }

    static void resume(Context c) { c.startForegroundService(new Intent(c, RingService.class)); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        JSONObject r = new Store(this).ringing();
        Alarm a = r == null ? new Alarm() : Alarm.from(r.optJSONObject("a"));
        // Android requires the notification straight away, even if there turns out to be nothing to ring.
        Notification n = note(a, true);
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED);
        else startForeground(NOTE, n);
        if (r == null) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY; }
        if (alarm != null) return START_STICKY;

        self = this;
        alarm = a;
        since = r.optLong("t");
        snoozes = r.optInt("z");
        startedAt = SystemClock.elapsedRealtime();
        lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "smartalarm:ring");
        lock.acquire(GIVE_UP + 60_000);
        am = getSystemService(AudioManager.class);
        oldVolume = am.getStreamVolume(AudioManager.STREAM_ALARM);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(ALARM).build();
        am.requestAudioFocus(focus);
        SleepService.finish(this);
        play();
        if (a.speak) talk();
        if (a.vibrate) {
            Vibrator v = getSystemService(Vibrator.class);
            if (v != null && v.hasVibrator()) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 600, 500, 600, 1300}, 0), ALARM);
        }
        Log.i(TAG, "RINGING id=" + a.id + " snoozes=" + snoozes);
        show();
        h.post(tick);
        return START_STICKY;
    }

    private void play() {
        if ("none".equals(alarm.sound)) return;
        if (alarm.sound.startsWith("content:")) {
            try { start(p -> p.setDataSource(this, Uri.parse(alarm.sound))); return; }
            catch (Exception e) { Log.w(TAG, "phone ringtone unavailable, using a built-in sound", e); }
        }
        if (alarm.sound.startsWith("music_")) {
            try { start(p -> p.setDataSource(Own.file(this, alarm.sound).getPath())); return; }
            catch (Exception e) { Log.w(TAG, "own music unavailable, using a built-in sound", e); }
        }
        try {
            start(p -> { try (AssetFileDescriptor f = getResources().openRawResourceFd(Sounds.res(alarm.sound))) {
                p.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); } });
        } catch (Exception e) { Log.e(TAG, "sound failed", e); }
    }

    private interface Source { void set(MediaPlayer p) throws Exception; }

    private void start(Source s) throws Exception {
        if (mp != null) mp.release();
        mp = new MediaPlayer();
        try {
            mp.setAudioAttributes(ALARM);
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            s.set(mp);
            mp.setLooping(true);
            mp.setVolume(alarm.gentle ? .05f : 1f, alarm.gentle ? .05f : 1f);
            mp.setOnErrorListener((p, w, x) -> { if (!alarm.sound.equals("beep")) { alarm.sound = "beep"; h.post(this::play); } return true; });
            if (Build.VERSION.SDK_INT >= 28 && new Store(this).num("out", 0) == 0) for (android.media.AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (d.getType() == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) mp.setPreferredDevice(d);
            mp.prepare();
            mp.start();
        } catch (Exception e) { mp.release(); mp = null; throw e; }
    }

    /** Twice a second: volume ramp, volume lock, stay-on-screen, kill guard, give-up timer. */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (alarm == null) return;
            long now = SystemClock.elapsedRealtime(), ran = now - startedAt;
            int mode = am.getMode();
            boolean call = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION || mode == AudioManager.MODE_RINGTONE;

            float v = call ? 0f : alarm.gentle ? Math.max(.05f, Math.min(1f, ran / (float) GENTLE)) : 1f;
            if (now < quietUntil) v *= .12f; if (now < muteUntil) v = 0;
            if (tts != null && !call && now > muteUntil && ran > 32_000 && now - lastTalk > 40_000) { lastTalk = now; quietUntil = Math.max(quietUntil, now + 5000); String t = android.text.format.DateFormat.format(android.text.format.DateFormat.is24HourFormat(RingService.this) ? "H:mm" : "h:mm a", new java.util.Date()).toString(); tts.speak("It's " + t + ". " + (alarm.label.isEmpty() ? "Time to wake up." : alarm.label + "."), android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "t"); }
            if (mp != null) try { mp.setVolume(v * v, v * v); } catch (IllegalStateException ignored) { }
            if (!call && !"none".equals(alarm.sound)) {
                int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM), want = Math.max(1, Math.round(max * alarm.volume / 100f));
                if (am.getStreamVolume(AudioManager.STREAM_ALARM) != want)
                    try { am.setStreamVolume(AudioManager.STREAM_ALARM, want, 0); } catch (SecurityException ignored) { }
            }
            if (!call && ran > 3000 && now - lastWake > 4000 && !getSystemService(PowerManager.class).isInteractive()) { lastWake = now; wake(); }
            if (now - lastGuard > 25_000) { lastGuard = now; Scheduler.guard(RingService.this); }
            if (!call && !RingActivity.visible && now - lastFront > 1500 && ran > 2500 && Settings.canDrawOverlays(RingService.this)
                    && new Store(RingService.this).flag("stay", true)) { lastFront = now; show(); }
            if (System.currentTimeMillis() - since > GIVE_UP || ran > GIVE_UP) { finish(true); return; }
            h.postDelayed(this, 500);
        }
    };

    /** Lowers the sound for a few seconds while the person works on the mission. */
    void hush() { quietUntil = SystemClock.elapsedRealtime() + 12_000; }

    /** Switching the screen off doesn't hide a ringing alarm. */
    @SuppressWarnings("deprecation") private void wake() {
        try { getSystemService(PowerManager.class).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "smartalarm:screen").acquire(3000); Log.i(TAG, "SCREEN on again"); } catch (RuntimeException e) { Log.w(TAG, "screen", e); }
    }

    /** Silent while the microphone is listening for the Speak up mission. */
    void mute() { muteUntil = SystemClock.elapsedRealtime() + 1500; }

    private void talk() {
        android.speech.tts.TextToSpeech[] t = {null};
        t[0] = new android.speech.tts.TextToSpeech(this, ok -> { if (ok == android.speech.tts.TextToSpeech.SUCCESS && alarm != null) { t[0].setAudioAttributes(ALARM); tts = t[0]; } });
    }

    /** With "Display over other apps" Android lets us open the screen directly; otherwise the notification opens it. */
    private void show() {
        if (Settings.canDrawOverlays(this) || RingActivity.visible || MainActivity.visible)
            try { startActivity(RingActivity.intent(this)); } catch (RuntimeException e) { Log.w(TAG, "screen", e); }
    }

    /** No banner over the alarm screen while it is open; the full alert comes back if the person leaves. */
    void screen(boolean open) { if (alarm != null) getSystemService(NotificationManager.class).notify(NOTE, note(alarm, !open)); }

    private Notification note(Alarm a, boolean loud) {
        PendingIntent open = PendingIntent.getActivity(this, 7, RingActivity.intent(this), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(this, loud ? App.CH_RING : App.CH_CALM).setSmallIcon(R.drawable.ic_alarm).setColor(0xFFFF6B4A)
                .setContentTitle(a.label.isEmpty() ? "Alarm" : a.label).setContentText("Tap to open and stop the alarm")
                .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true).setContentIntent(open);
        if (loud) b.setFullScreenIntent(open, true);
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    boolean canSnooze() { return alarm != null && alarm.snoozeMin > 0 && snoozes < alarm.snoozeMax; }

    void snooze() {
        if (!canSnooze()) return;
        Scheduler.snooze(this, alarm, snoozes + 1, System.currentTimeMillis() + alarm.snoozeMin * 60_000L);
        Log.i(TAG, "SNOOZED");
        end();
    }

    /** Mission finished (missed = false) or nobody came for an hour (missed = true). */
    void finish(boolean missed) {
        if (alarm == null) return;
        if (alarm.id > 0) new Store(this).log(since, System.currentTimeMillis(), snoozes, alarm.mission, missed);
        if (!missed && alarm.wakeCheck && new Store(this).pro()) Scheduler.check(this, alarm, Scheduler.CHECK, System.currentTimeMillis() + 5 * 60_000L);
        if (missed) getSystemService(NotificationManager.class).notify(4, new Notification.Builder(this, App.CH_INFO)
                .setSmallIcon(R.drawable.ic_alarm).setContentTitle("Missed alarm").setContentText("It rang for an hour and nobody stopped it").setAutoCancel(true).build());
        Log.i(TAG, missed ? "MISSED" : "DISMISSED");
        end();
    }

    private void end() {
        new Store(this).clearRinging();
        Scheduler.cancelGuard(this);
        alarm = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        RingActivity.serviceEnded();
    }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        if (tts != null) { tts.shutdown(); tts = null; }
        if (mp != null) { mp.release(); mp = null; }
        Vibrator v = getSystemService(Vibrator.class);
        if (v != null) v.cancel();
        if (am != null) {
            am.abandonAudioFocusRequest(focus);
            if (oldVolume >= 0) try { am.setStreamVolume(AudioManager.STREAM_ALARM, oldVolume, 0); } catch (SecurityException ignored) { }
        }
        if (lock != null && lock.isHeld()) lock.release();
        if (self == this) self = null;
        super.onDestroy();
    }
}
