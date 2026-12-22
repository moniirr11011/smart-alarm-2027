package com.monirul.smartalarm;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Listens to how loud the night is and keeps short clips of loud moments. Everything stays on the phone. */
public final class SleepService extends Service {
    static volatile SleepService self;
    static final int RATE = 8000, CLIPS = 15; private static final int SEC = RATE;
    volatile boolean run; volatile float level; long from; private PowerManager.WakeLock lock; private Thread th;

    static void start(Context c) { c.startForegroundService(new Intent(c, SleepService.class)); }
    static void finish(Context c) { if (self != null) { self.run = false; c.stopService(new Intent(c, SleepService.class)); } }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (self != null) return START_NOT_STICKY;
        PendingIntent open = PendingIntent.getActivity(this, 8, new Intent(this, MainActivity.class).putExtra("tab", 1), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, App.CH_CALM).setSmallIcon(R.drawable.ic_moon).setColor(0xFF5B2A9D).setContentTitle("Sleep tracking is on").setContentText("The microphone is listening. Tap to stop.").setOngoing(true).setContentIntent(open).build();
        try { if (Build.VERSION.SDK_INT >= 30) startForeground(9, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); else startForeground(9, n); }
        catch (RuntimeException e) { Log.w("SmartAlarm", "sleep", e); stopSelf(); return START_NOT_STICKY; }
        self = this; run = true; from = System.currentTimeMillis(); lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "smartalarm:sleep"); lock.acquire(12 * 3600_000L); th = new Thread(this::listen, "sleep"); th.start(); return START_NOT_STICKY;
    }

    private void listen() {
        AudioRecord rec = null; JSONArray mins = new JSONArray(), loud = new JSONArray(); short[] ring = new short[SEC * 8]; int at = 0, tail = -1; double base = 30, sum = 0, peak = 0; int count = 0, clips = 0; long lastLoud = 0; String file = "";
        try {
            rec = new AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(SEC * 2, AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT))); rec.startRecording(); short[] b = new short[SEC / 2]; boolean first = true;
            while (run && System.currentTimeMillis() - from < 12 * 3600_000L) {
                int k = rec.read(b, 0, b.length); if (k <= 0) break; double e = 0; for (int i = 0; i < k; i++) { e += (double) b[i] * b[i]; ring[at] = b[i]; at = (at + 1) % ring.length; }
                double db = 20 * Math.log10(Math.sqrt(e / k) + 1); if (first) { base = db; first = false; } base += (db - base) * (db < base ? .05 : .002); level = (float) Math.min(1, Math.max(0, (db - 10) / 70)); sum += db; count++; peak = Math.max(peak, db);
                if (count == 120) { mins.put(Math.round(sum / count)); sum = 0; count = 0; }
                long now = System.currentTimeMillis();
                if (tail < 0 && db > base + 15 && db > 38 && now - lastLoud > 60_000 && now - from > 5_000) { lastLoud = now; tail = 8; peak = db; }
                if (tail >= 0 && tail-- == 0) { file = ""; if (clips < CLIPS) { file = "sleep_" + now + ".wav"; wav(ring, at, file); clips++; } loud.put(new JSONObject().put("t", lastLoud).put("d", Math.round(peak)).put("f", file)); tail = -1; }
            }
            if (count > 0) mins.put(Math.round(sum / count));
        } catch (SecurityException | IllegalStateException | IllegalArgumentException | JSONException | IOException e) { Log.w("SmartAlarm", "sleep stopped", e); }
        finally { if (rec != null) rec.release(); }
        try { long to = System.currentTimeMillis(); if (BuildConfig.DEBUG || to - from > 20 * 60_000L) new Store(this).sleep(new JSONObject().put("a", from).put("b", to).put("m", mins).put("l", loud), this); Log.i("SmartAlarm", "SLEEP saved " + mins.length()); } catch (JSONException ignored) { }
        self = null; stopSelf();
    }
    private void wav(short[] ring, int at, String name) throws IOException {
        ByteBuffer o = ByteBuffer.allocate(44 + ring.length * 2).order(ByteOrder.LITTLE_ENDIAN); o.put("RIFF".getBytes()).putInt(36 + ring.length * 2).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(ring.length * 2);
        int mx = 1; for (short s : ring) mx = Math.max(mx, Math.abs(s)); double g = Math.min(12, 26000.0 / mx); for (int i = 0; i < ring.length; i++) o.putShort((short) (ring[(at + i) % ring.length] * g)); try (FileOutputStream f = new FileOutputStream(Own.file(this, name))) { f.write(o.array()); }
    }
    @Override public void onDestroy() { run = false; if (lock != null && lock.isHeld()) lock.release(); super.onDestroy(); }
}
