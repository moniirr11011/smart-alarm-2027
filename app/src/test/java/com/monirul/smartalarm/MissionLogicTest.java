package com.monirul.smartalarm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;

import org.junit.Test;

import java.util.Random;

public class MissionLogicTest {
    interface G { double at(double sec); }
    private static int run(Motion.Kind k, double secs, G g) { Motion m = new Motion(k); Random r = new Random(1); for (int ms = 0; ms < secs * 1000; ms += 20) m.add(g.at(ms / 1000.0) + r.nextGaussian() * .015, ms); return m.count; }

    @Test public void walkingCountsSteps() { int n = run(Motion.Kind.STEP, 15, t -> 1 + .32 * Math.sin(2 * Math.PI * 1.9 * t)); assertTrue("" + n, Math.abs(n - 28) <= 2); }
    @Test public void lyingStillCountsNothing() { for (Motion.Kind k : Motion.Kind.values()) assertEquals(0, run(k, 60, t -> 1)); }
    @Test public void squats() { int n = run(Motion.Kind.SQUAT, 20, t -> 1 - .38 * Math.sin(2 * Math.PI * .5 * t)); assertTrue("" + n, Math.abs(n - 10) <= 1); }
    @Test public void jumps() { int n = run(Motion.Kind.JUMP, 10, t -> { double p = t % 1; return p < .3 ? .1 : p < .4 ? 2.9 : 1; }); assertTrue("" + n, Math.abs(n - 10) <= 1); }
    @Test public void shakes() { int n = run(Motion.Kind.SHAKE, 5, t -> 1 + 2.2 * Math.abs(Math.sin(2 * Math.PI * 2 * t))); assertTrue("" + n, n >= 15 && n <= 23); }

    private static int[] room(int seed, int dx, double light) { Random r = new Random(seed); int[] big = new int[40 * 40]; for (int i = 0; i < 12; i++) { int x = r.nextInt(30), y = r.nextInt(30), w = 4 + r.nextInt(16), h = 4 + r.nextInt(16), c = r.nextInt(0xFFFFFF); for (int a = y; a < Math.min(40, y + h); a++) for (int b = x; b < Math.min(40, x + w); b++) big[a * 40 + b] = c; }
        int[] o = new int[24 * 32]; Random n = new Random(seed * 31L + dx); for (int y = 0; y < 32; y++) for (int x = 0; x < 24; x++) { int c = big[(y + 4) * 40 + x + 8 + dx], v = 0; for (int s = 0; s < 24; s += 8) v |= Math.max(0, Math.min(255, (int) ((c >> s & 255) * light + n.nextGaussian() * 6))) << s; o[y * 24 + x] = v; } return o; }
    @Test public void samePlaceMatches() { for (int s = 1; s < 25; s++) { double v = Look.same(room(s, 0, 1), room(s, 2, .8), 24, 32); assertTrue(s + " " + v, v > .8); } }
    @Test public void otherPlaceDoesNot() { int wrong = 0; for (int s = 1; s < 60; s++) if (Look.same(room(s, 0, 1), room(s + 100, 0, 1), 24, 32) > .72) wrong++; assertTrue("" + wrong, wrong <= 1); }
    @Test public void colours() { assertEquals(0, Look.colour(0xC8282D)); assertEquals(1, Look.colour(0x2F6FD0)); assertEquals(2, Look.colour(0x3A9A4A)); assertEquals(3, Look.colour(0xF2C530)); assertEquals(-1, Look.colour(0x909090)); assertEquals(-1, Look.colour(0x101418)); assertEquals(-1, Look.colour(0xF0F0EA)); }

    private static int[] code(BarcodeFormat f, String s, int w, int h) throws Exception { BitMatrix m = new MultiFormatWriter().encode(s, f, w - 80, h - 80); int[] p = new int[w * h]; for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { boolean in = x >= 40 && y >= 40 && x < 40 + m.getWidth() && y < 40 + m.getHeight(); p[y * w + x] = in && m.get(x - 40, y - 40) ? 0xFF1A1A1A : 0xFFEDEDE6; } return p; }
    @Test public void readsQrAndProductCodes() throws Exception { assertEquals("smart alarm", Cam.read(code(BarcodeFormat.QR_CODE, "smart alarm", 720, 960), 720, 960)); assertEquals("4006381333931", Cam.read(code(BarcodeFormat.EAN_13, "4006381333931", 720, 500), 720, 500)); int[] blank = new int[720 * 500]; assertNull(Cam.read(blank, 720, 500)); }

    @Test public void amounts() { assertEquals(60, Kinds.amount(Kinds.SHAKE, 1, 3)); assertEquals(30, Kinds.amount(Kinds.STEPS, 1, 3)); assertEquals("1 round, easy", Kinds.sum(Kinds.MATH, 0, 1)); assertEquals("3 turns", Kinds.sum(Kinds.SPIN, 1, 3)); }
    @Test public void everyMissionIsInOneGroup() { int[] n = new int[Kinds.NAME.length]; for (int[] g : Kinds.IN) for (int k : g) n[k]++; for (int k = 1; k < n.length; k++) assertEquals(Kinds.NAME[k], 1, n[k]); assertEquals(24, n.length - 1); }
}
