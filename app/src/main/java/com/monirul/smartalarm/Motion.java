package com.monirul.smartalarm;

/** Counts movements from the size of the phone's acceleration (1 = standing still). Pure Java, so it can be unit tested. */
final class Motion {
    enum Kind { SHAKE, STEP, SQUAT, JUMP }
    private final Kind kind; private double fast = 1, slow = 1; private boolean armed; private long last = -10_000, low = -10_000; int count;
    Motion(Kind k) { kind = k; }

    /** @return true when one more movement was counted */
    boolean add(double g, long ms) {
        fast += (g - fast) * .45; slow += (g - slow) * .12; boolean hit = false;
        switch (kind) {
            case SHAKE: hit = g > 2.1 && ms - last > 220; break;
            case STEP: if (fast < 1.0) armed = true; hit = armed && fast > 1.12 && ms - last > 300; break;
            case SQUAT: if (slow < .90) { armed = true; low = ms; } hit = armed && slow > 1.10 && ms - low < 1800 && ms - last > 1100; break;
            case JUMP: if (g < .45) { armed = true; low = ms; } hit = armed && g > 1.8 && ms - low < 900 && ms - last > 450; break;
        }
        if (hit) { count++; last = ms; armed = false; }
        return hit;
    }
}
