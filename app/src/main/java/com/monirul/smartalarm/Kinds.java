package com.monirul.smartalarm;

/** Names, wording and amounts for every wake-up mission. The number of each mission is saved in alarms, so never reorder. */
final class Kinds {
    static final int OFF = 0, MATH = 1, SHAKE = 2, TYPING = 3, MEMORY = 4, ORDER = 5, COLOUR = 6, STEPS = 7, SQUATS = 8, BARCODE = 9, SIMON = 10, ODD = 11, TRUTH = 12, SCRAMBLE = 13, TRICK = 14, PAIRS = 15, CATCH = 16, CLOCK = 17, JUMPS = 18, SPIN = 19, BALANCE = 20, PHOTO = 21, HUNT = 22, LIGHT = 23, VOICE = 24;
    static final String[] NAME = {"No mission", "Math", "Shake", "Typing", "Memory tiles", "Number order", "Colour tiles", "Steps", "Squats", "Barcode", "Light sequence", "Odd one out", "True or false", "Word scramble", "Colour trick", "Card pairs", "Catch the dot", "Read the clock", "Jumps", "Spin around", "Balance", "Photo match", "Colour hunt", "Turn on the light", "Speak up"};
    static final String[] INFO = {"One tap stops the alarm", "Solve sums", "Shake the phone hard", "Copy a sentence with no mistakes", "Remember which tiles lit up", "Tap scattered numbers in order", "Tap every tile of one colour", "Walk until the count is done", "Do squats with the phone in your hand", "Scan something you keep away from bed", "Repeat the order the lights came on", "Find the one that is different", "Decide if each sum is right", "Put the letters back in order", "Tap the ink colour, not the word", "Match every pair of cards", "Tap the dot before it moves", "Pick the time the clock shows", "Jump with the phone in your hand", "Stand up and turn full circles", "Hold the phone flat and steady", "Take the phone to a place you chose", "Find something in that colour at home", "Get up and switch a light on", "Say it loudly until the bar is full"};
    static final String[] HEAD = {"Just stop it", "Numbers first, coffee second", "Shake the sleep off", "Get your fingers moving", "Switch your memory on", "Find them all, one by one", "Open your eyes properly", "Your bed is behind you now", "Wake your legs up", "Go and find it", "Watch, then repeat", "Look closely", "Trust it or spot the mistake", "Unscramble your brain", "Do not believe the word", "Two of a kind", "Chase it awake", "What time is it, really?", "Both feet off the floor", "Turn your morning around", "Steady hands, clear head", "Be somewhere that is not bed", "Go on a small treasure hunt", "Let there be light", "Tell the whole house"};
    static final int[] ICON = {R.drawable.ic_off, R.drawable.ic_calc, R.drawable.ic_shake, R.drawable.ic_type, R.drawable.ic_grid, R.drawable.ic_order, R.drawable.ic_palette, R.drawable.ic_walk, R.drawable.ic_fitness, R.drawable.ic_scan, R.drawable.ic_simon, R.drawable.ic_odd, R.drawable.ic_yesno, R.drawable.ic_letters, R.drawable.ic_trick, R.drawable.ic_pairs, R.drawable.ic_catchdot, R.drawable.ic_clock, R.drawable.ic_jump, R.drawable.ic_spin, R.drawable.ic_balance, R.drawable.ic_camera, R.drawable.ic_hunt, R.drawable.ic_bulb, R.drawable.ic_mic};
    static final boolean[] PRO = {false, false, false, true, true, true, false, false, true, true, false, false, false, true, true, true, false, false, true, true, false, true, true, false, true};
    static final String[] GROUP = {"Wake your brain", "Move your body", "Get out of bed"};
    static final int[][] IN = {{1, 6, 10, 3, 4, 5, 11, 12, 13, 14, 15, 16, 17}, {2, 7, 8, 18, 19, 20}, {9, 21, 22, 23, 24}};
    static final int[] ROUNDS = {1, 3, 5, 10};

    private Kinds() {}

    /** Missions counted as one long effort (30 steps) and not as separate rounds. */
    static boolean effort(int k) { return k == SHAKE || k == STEPS || k == SQUATS || k == JUMPS || k == SPIN || k == BALANCE || k == VOICE || k == CATCH; }
    static boolean single(int k) { return k == BARCODE || k == PHOTO || k == LIGHT || k == OFF; }
    static boolean levels(int k) { return !single(k) && k != HUNT && k != SPIN; }
    static int amount(int k, int level, int rounds) {
        int[] u; switch (k) { case SHAKE: u = new int[]{10, 20, 40}; break; case STEPS: u = new int[]{5, 10, 15}; break; case SQUATS: u = new int[]{2, 3, 5}; break; case JUMPS: case BALANCE: u = new int[]{3, 5, 8}; break; case VOICE: u = new int[]{1, 2, 3}; break; case CATCH: u = new int[]{4, 6, 8}; break; default: u = new int[]{1, 1, 1}; }
        return rounds * u[level];
    }
    static String unit(int k) { switch (k) { case SHAKE: return "shakes"; case STEPS: return "steps"; case SQUATS: return "squats"; case JUMPS: return "jumps"; case SPIN: return "turns"; case BALANCE: case VOICE: return "seconds"; case CATCH: return "dots"; case HUNT: return "colours"; default: return "rounds"; } }
    static String sum(int k, int level, int rounds) {
        if (single(k)) return k == OFF ? "One tap stops the alarm" : INFO[k]; int n = amount(k, level, rounds); String u = unit(k); if (n == 1) u = u.substring(0, u.length() - 1);
        return n + " " + u + (levels(k) ? ", " + new String[]{"easy", "medium", "hard"}[level] : "");
    }
    static int proCount() { int n = 0; for (boolean b : PRO) if (b) n++; return n; }
}
