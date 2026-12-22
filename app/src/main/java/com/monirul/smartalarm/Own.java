package com.monirul.smartalarm;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** The person's own photo and music. Copied into the app, so they work before unlocking and need no storage permission. */
final class Own {
    private static final long MAX = 25L * 1024 * 1024;
    private Own() {}

    static File file(Context c, String name) { return new File(c.createDeviceProtectedStorageContext().getFilesDir(), new File("x/" + name).getName()); }

    static String photo(Context c, Uri u) throws IOException {
        Bitmap b;
        if (Build.VERSION.SDK_INT >= 28) b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), u), (d, i, s) -> {
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); int big = Math.max(i.getSize().getWidth(), i.getSize().getHeight()); d.setTargetSampleSize(Math.max(1, big / 2000)); });
        else {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options(); o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(u)) { android.graphics.BitmapFactory.decodeStream(in, null, o); }
            o.inJustDecodeBounds = false; o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(o.outWidth, o.outHeight) / 2000));
            try (InputStream in = c.getContentResolver().openInputStream(u)) { b = android.graphics.BitmapFactory.decodeStream(in, null, o); }
        }
        if (b == null) throw new IOException("not a picture");
        String n = "photo_" + System.currentTimeMillis() + ".jpg";
        try (OutputStream out = new FileOutputStream(file(c, n))) { b.compress(Bitmap.CompressFormat.JPEG, 88, out); }
        return n;
    }

    static String music(Context c, Uri u) throws IOException {
        String n = "music_" + System.currentTimeMillis(); File f = file(c, n); long got = 0;
        try (InputStream in = c.getContentResolver().openInputStream(u); OutputStream out = new FileOutputStream(f)) {
            if (in == null) throw new IOException("no file"); byte[] b = new byte[65536]; int k;
            while ((k = in.read(b)) > 0) { got += k; if (got > MAX) throw new IOException("too big"); out.write(b, 0, k); }
        } catch (IOException e) { if (!f.delete()) f.deleteOnExit(); throw e; }
        return n;
    }

    /** The chosen place as a tiny picture for comparing. */
    static int[] look(Context c, String n) {
        Bitmap b = android.graphics.BitmapFactory.decodeFile(file(c, n).getPath()); if (b == null) return null; Bitmap s = Bitmap.createScaledBitmap(b, 24, 32, true); int[] p = new int[24 * 32]; s.getPixels(p, 0, 24, 0, 0, 24, 32); return p;
    }
    static String shot(Context c, Bitmap b) throws IOException { String n = "photo_s" + System.currentTimeMillis() + ".jpg"; try (OutputStream out = new FileOutputStream(file(c, n))) { b.compress(Bitmap.CompressFormat.JPEG, 90, out); } return n; }

    static String title(Context c, Uri u) {
        try (Cursor q = c.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) { if (q != null && q.moveToFirst()) return q.getString(0).replaceAll("\\.[A-Za-z0-9]{2,4}$", ""); } catch (RuntimeException ignored) { }
        return "My music";
    }

    /** Remove copies that no saved alarm uses any more. */
    static void tidy(Context c) {
        Store s = new Store(c); StringBuilder used = new StringBuilder(); for (Alarm a : s.alarms()) used.append(a.sound).append(' ').append(a.photo).append(' ').append(a.shot).append(' ');
        used.append(s.ringing()).append(s.pending(Scheduler.SNOOZE)).append(s.pending(Scheduler.CHECK));
        File[] l = c.createDeviceProtectedStorageContext().getFilesDir().listFiles(); if (l == null) return;
        for (File f : l) if ((f.getName().startsWith("photo_") || f.getName().startsWith("music_")) && used.indexOf(f.getName()) < 0) { boolean gone = f.delete(); if (!gone) f.deleteOnExit(); }
    }
}
