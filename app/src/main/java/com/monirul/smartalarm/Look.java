package com.monirul.smartalarm;

/** Compares small pictures and names colours. Pure Java, so it can be unit tested. */
final class Look {
    static final String[] COLOUR = {"red", "blue", "green", "yellow"};
    static final int[] INK = {0xFFE5383B, 0xFF2F7DF6, 0xFF2BA84A, 0xFFFFC52E};
    private Look() {}

    /** 0 = nothing alike, 1 = the same place. Small shifts of the phone are allowed. */
    static double same(int[] a, int[] b, int w, int h) {
        double best = 0; for (int dy = -3; dy <= 3; dy++) for (int dx = -3; dx <= 3; dx++) best = Math.max(best, at(a, b, w, h, dx, dy)); return best;
    }
    private static double at(int[] a, int[] b, int w, int h, int dx, int dy) {
        double tot = 0; for (int ch = 0; ch < 3; ch++) { double sa = 0, sb = 0, aa = 0, bb = 0, ab = 0; int n = 0;
            for (int y = Math.max(0, -dy); y < Math.min(h, h - dy); y++) for (int x = Math.max(0, -dx); x < Math.min(w, w - dx); x++) { double p = val(a[y * w + x], ch), q = val(b[(y + dy) * w + x + dx], ch); sa += p; sb += q; aa += p * p; bb += q * q; ab += p * q; n++; }
            double va = aa / n - sa / n * sa / n, vb = bb / n - sb / n * sb / n, cov = ab / n - sa / n * sb / n; tot += va < 6 || vb < 6 ? (ch == 0 ? 0 : .5 * tot) : cov / Math.sqrt(va * vb) * (ch == 0 ? .7 : .15); }
        return Math.max(0, tot);
    }
    private static double val(int c, int ch) { int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255; return ch == 0 ? .3 * r + .59 * g + .11 * b : ch == 1 ? r - g : b - g; }

    /** Index into COLOUR, or -1 for grey, black, white or a colour in between. */
    static int colour(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)); if (mx < 60 || mx - mn < mx * .35) return -1;
        double d = mx - mn, h = mx == r ? 60 * ((g - b) / d) : mx == g ? 60 * ((b - r) / d + 2) : 60 * ((r - g) / d + 4); if (h < 0) h += 360;
        return h < 16 || h > 335 ? 0 : h > 40 && h < 68 ? 3 : h > 78 && h < 170 ? 2 : h > 190 && h < 255 ? 1 : -1;
    }
}
