package com.monirul.smartalarm;

/** Built-in sounds, all made for this app by tools/make_sounds.py. */
final class Sounds {
    static final String[] KEY = {"chimes", "marimba", "birds", "beep", "bell", "siren", "arcade", "pulse"};
    static final String[] NAME = {"Sunrise chimes", "Marimba walk", "Morning birds", "Classic beep", "Bell tower", "Loud siren", "Retro arcade", "Deep pulse"};
    static final boolean[] PRO = {false, false, false, false, true, true, true, true};
    private static final int[] RES = {R.raw.s_chimes, R.raw.s_marimba, R.raw.s_birds, R.raw.s_beep, R.raw.s_bell, R.raw.s_siren, R.raw.s_arcade, R.raw.s_pulse};

    private Sounds() {}

    static int res(String key) { for (int i = 0; i < KEY.length; i++) if (KEY[i].equals(key)) return RES[i]; return RES[3]; }

    static String name(Alarm a) {
        if ("none".equals(a.sound)) return "No sound (vibration only)";
        if (a.sound.startsWith("content:")) return a.soundName.isEmpty() ? "Phone ringtone" : a.soundName;
        for (int i = 0; i < KEY.length; i++) if (KEY[i].equals(a.sound)) return NAME[i];
        return NAME[3];
    }
}
