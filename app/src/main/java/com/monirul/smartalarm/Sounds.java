package com.monirul.smartalarm;

/** Built-in sounds, all made for this app by tools/make_sounds.py. The classical tunes are in the public domain. */
final class Sounds {
    static final String[] GROUP = {"Gentle", "Classical", "Nature", "Energetic", "Loud wake-up", "Fun"};
    static final int[][] IN = {{0, 1, 2, 3, 4, 5, 6, 7}, {8, 9, 10, 11, 12, 13}, {14, 15, 16, 17, 18, 19}, {20, 21, 22, 23, 24}, {25, 26, 27, 28, 29, 30, 31}, {32, 33, 34, 35, 36}};
    static final String[] KEY = {"chimes", "musicbox", "kalimba", "guitar", "harp", "crystal", "warmpad", "marimba", "elise", "ode", "morningmood", "spring", "canon", "jingle", "birds", "rooster", "ocean", "rain", "cuckoo", "stream", "dance", "funk", "dhol", "march", "pulse", "twinbell", "beep", "siren", "buzzer", "airhorn", "firealarm", "bell", "arcade", "phonering", "robot", "levelup", "spaceship"};
    static final String[] NAME = {"Sunrise chimes", "Music box", "Kalimba morning", "Soft guitar", "Harp", "Crystal bells", "Slow sunrise", "Marimba walk", "Für Elise (Beethoven)", "Ode to Joy (Beethoven)", "Morning Mood (Grieg)", "Spring (Vivaldi)", "Canon (Pachelbel)", "Jingle Bells", "Morning birds", "Rooster", "Ocean waves", "Rain", "Cuckoo", "Forest stream", "Dance beat", "Funky morning", "Dhol beat", "Victory march", "Deep pulse", "Twin bell clock", "Classic beep", "Loud siren", "Buzzer", "Air horn", "Fire alarm", "Bell tower", "Retro arcade", "Old telephone", "Robot chat", "Level up", "Spaceship"};
    static final boolean[] PRO = {false, false, false, false, true, true, true, false, false, false, true, true, true, false, false, false, true, true, false, true, false, true, false, true, true, false, false, true, false, true, true, true, true, false, true, false, true};
    private static final int[] RES = {R.raw.s_chimes, R.raw.s_musicbox, R.raw.s_kalimba, R.raw.s_guitar, R.raw.s_harp, R.raw.s_crystal, R.raw.s_warmpad, R.raw.s_marimba, R.raw.s_elise, R.raw.s_ode, R.raw.s_morningmood, R.raw.s_spring, R.raw.s_canon, R.raw.s_jingle, R.raw.s_birds, R.raw.s_rooster, R.raw.s_ocean, R.raw.s_rain, R.raw.s_cuckoo, R.raw.s_stream, R.raw.s_dance, R.raw.s_funk, R.raw.s_dhol, R.raw.s_march, R.raw.s_pulse, R.raw.s_twinbell, R.raw.s_beep, R.raw.s_siren, R.raw.s_buzzer, R.raw.s_airhorn, R.raw.s_firealarm, R.raw.s_bell, R.raw.s_arcade, R.raw.s_phonering, R.raw.s_robot, R.raw.s_levelup, R.raw.s_spaceship};

    private Sounds() {}

    private static int at(String key) { for (int i = 0; i < KEY.length; i++) if (KEY[i].equals(key)) return i; return at("beep"); }
    static int res(String key) { return RES[at(key)]; }
    static int proCount() { int n = 0; for (boolean b : PRO) if (b) n++; return n; }

    static String name(Alarm a) {
        if ("none".equals(a.sound)) return "No sound (vibration only)";
        if (a.sound.startsWith("content:")) return a.soundName.isEmpty() ? "Phone ringtone" : a.soundName;
        if (a.sound.startsWith("music_")) return a.soundName.isEmpty() ? "My music" : a.soundName;
        return NAME[at(a.sound)];
    }
}
