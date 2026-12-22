package com.monirul.smartalarm;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.os.Handler;
import android.os.Looper;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Live back camera. Nothing is recorded; the picture is only looked at on the phone. */
final class Cam extends TextureView implements TextureView.SurfaceTextureListener {
    interface Seen { void frame(); }
    private final Handler h = new Handler(Looper.getMainLooper()); private final Seen seen; private final Runnable failed; private CameraDevice dev; private boolean open, closed, busy; private final ExecutorService bg = Executors.newSingleThreadExecutor();

    Cam(Context c, Seen seen, Runnable failed) { super(c); this.seen = seen; this.failed = failed; setSurfaceTextureListener(this); }
    static boolean allowed(Context c) { return c.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED; }
    static boolean exists(Context c) { return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY); }

    @SuppressLint("MissingPermission")
    @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int hh) {
        if (!allowed(getContext())) { h.post(failed); return; }
        try {
            CameraManager m = getContext().getSystemService(CameraManager.class); String id = null; for (String s : m.getCameraIdList()) { Integer f = m.getCameraCharacteristics(s).get(CameraCharacteristics.LENS_FACING); if (id == null || (f != null && f == CameraCharacteristics.LENS_FACING_BACK)) { id = s; if (f != null && f == CameraCharacteristics.LENS_FACING_BACK) break; } }
            if (id == null) { h.post(failed); return; }
            Size best = new Size(640, 480); android.hardware.camera2.params.StreamConfigurationMap map = m.getCameraCharacteristics(id).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP); if (map != null) for (Size s : map.getOutputSizes(SurfaceTexture.class)) if (s.getWidth() * 3 == s.getHeight() * 4 && s.getWidth() <= 1440 && s.getWidth() > best.getWidth()) best = s;
            st.setDefaultBufferSize(best.getWidth(), best.getHeight()); fit(w, hh); Surface out = new Surface(st);
            m.openCamera(id, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) { dev = d; if (closed) { d.close(); return; } start(d, out); }
                @Override public void onDisconnected(CameraDevice d) { d.close(); if (!closed) failed.run(); }
                @Override public void onError(CameraDevice d, int e) { d.close(); if (!closed) failed.run(); }
            }, h);
        } catch (CameraAccessException | RuntimeException e) { h.post(failed); }
    }
    @SuppressWarnings("deprecation") private void start(CameraDevice d, Surface out) {
        try { CaptureRequest.Builder b = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW); b.addTarget(out); b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            d.createCaptureSession(Collections.singletonList(out), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) { if (closed) return; try { s.setRepeatingRequest(b.build(), null, h); open = true; h.postDelayed(poll, 400); } catch (CameraAccessException | IllegalStateException e) { failed.run(); } }
                @Override public void onConfigureFailed(CameraCaptureSession s) { if (!closed) failed.run(); } }, h);
        } catch (CameraAccessException | RuntimeException e) { failed.run(); }
    }
    private final Runnable poll = new Runnable() { @Override public void run() { if (closed || !open) return; if (!busy) seen.frame(); h.postDelayed(this, 220); } };
    private void fit(int w, int hh) { float s = Math.max(w / 3f, hh / 4f); Matrix m = new Matrix(); m.setScale(3 * s / w, 4 * s / hh, w / 2f, hh / 2f); setTransform(m); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int hh) { fit(w, hh); }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { close(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
    void close() { if (closed) return; closed = true; h.removeCallbacksAndMessages(null); if (dev != null) dev.close(); bg.shutdown(); }

    int[] small(int w, int hh) { Bitmap b = getBitmap(w, hh); if (b == null) return null; int[] p = new int[w * hh]; b.getPixels(p, 0, w, 0, 0, w, hh); b.recycle(); return p; }

    /** Looks for a barcode or QR code in the current picture, away from the screen thread. */
    void scan(java.util.function.Consumer<String> found) {
        int w = 720, hh = Math.max(1, 720 * getHeight() / Math.max(1, getWidth())); int[] p = small(w, hh); if (p == null || closed) return; busy = true;
        bg.execute(() -> { String s = read(p, w, hh); h.post(() -> { busy = false; if (s != null && !closed) found.accept(s); }); });
    }
    static String read(int[] p, int w, int hh) {
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class); hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE); hints.put(DecodeHintType.POSSIBLE_FORMATS, Arrays.asList(BarcodeFormat.QR_CODE, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A, BarcodeFormat.UPC_E, BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.DATA_MATRIX, BarcodeFormat.ITF));
        LuminanceSource src = new RGBLuminanceSource(w, hh, p); try { return new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(src)), hints).getText(); } catch (NotFoundException e) { return null; }
    }
}
