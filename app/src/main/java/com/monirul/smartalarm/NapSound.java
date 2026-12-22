package com.monirul.smartalarm;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

/** Plays one calm sound for 30 minutes, fading out at the end. */
final class NapSound {
    private static final long LONG = 30 * 60_000L, FADE = 60_000L; private static MediaPlayer mp; private static String key = ""; private static long end; private static final Handler H = new Handler(Looper.getMainLooper());
    private NapSound() {}
    static boolean playing(String k) { return mp != null && k.equals(key); }
    static void fresh() { if (mp != null && SystemClock.elapsedRealtime() > end) stop(); }
    static void play(Context c, String k) {
        stop(); Context a = c.getApplicationContext();
        try (android.content.res.AssetFileDescriptor f = a.getResources().openRawResourceFd(Sounds.res(k))) { mp = new MediaPlayer(); mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()); mp.setWakeMode(a, PowerManager.PARTIAL_WAKE_LOCK); mp.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); mp.setLooping(true); mp.setVolume(.6f, .6f); mp.prepare(); mp.start(); key = k; end = SystemClock.elapsedRealtime() + LONG; H.post(TICK); }
        catch (java.io.IOException | IllegalStateException e) { stop(); }
    }
    private static final Runnable TICK = new Runnable() { @Override public void run() { if (mp == null) return; long left = end - SystemClock.elapsedRealtime(); if (left <= 0 || RingService.self != null) { stop(); return; } float v = .6f * Math.min(1, left / (float) FADE); mp.setVolume(v, v); H.postDelayed(this, 1000); } };
    static void stop() { H.removeCallbacks(TICK); if (mp != null) { mp.release(); mp = null; } key = ""; }
}
