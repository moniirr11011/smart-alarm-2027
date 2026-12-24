"""Opens and plays every wake-up mission, plus sleep tracking and several missions on one alarm."""
from phone import *
import phone, itertools, collections
boot(); time.sleep(20); adb("root"); time.sleep(4); adb("wait-for-device"); phone.api = int(sh("getprop ro.build.version.sdk"))
adb("install", "-r", APK, t=180); sh("settings put system screen_off_timeout 1800000; settings put global hide_error_dialogs 1"); [sh(f"settings put global {k} 0") for k in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale")]
for p in ("POST_NOTIFICATIONS", "CAMERA", "RECORD_AUDIO"): sh(f"pm grant {PKG} android.permission.{p}")
sh(f"dumpsys deviceidle whitelist +{PKG}; appops set {PKG} SYSTEM_ALERT_WINDOW allow; appops set {PKG} USE_FULL_SCREEN_INTENT allow"); clear()
START = f"am start -W -n {PKG}/com.monirul.smartalarm.MainActivity"
def sens(kind, *v): adb("emu", "sensor", "set", kind, ":".join(str(x) for x in v))
def rest(): sens("acceleration", 0, 9.6, 1.6); sens("gyroscope", 0, 0, 0)
def pat(x, y): sh(f"input tap {x} {y}")
rest(); sh(START); time.sleep(4); tap("Set my first alarm")
for _ in range(2): tap("Next", True)
shot("onboarding-missions"); sh("cmd uimode night yes"); time.sleep(3); check("setup keeps its step when dark mode turns on", find("Pick your wake-up mission")); sh("cmd uimode night no"); time.sleep(3); tap("Next", True); tap("Finish"); time.sleep(3); tap("Settings", True)
for _ in range(6):
    q = find("Version", True)
    if q: break
    sh("input swipe 540 1700 540 600 300"); time.sleep(1)
for _ in range(5): pat(*q[2])
time.sleep(4); tap("Alarms", True); tap("Add alarm"); tap("Wake-up mission", scroll=True)

def goto(name):
    for _ in range(3): sh("input swipe 540 700 540 1900 150")
    time.sleep(1)
    for _ in range(12):
        c = [x for x in nodes() if x[1] == name and x[3][3] - x[3][1] > 150 and 300 < x[2][1] < 2150]
        if c: pat(*c[-1][2]); time.sleep(1.3); return bool(find("Try it"))
        sh("input swipe 540 1700 540 1150 350"); time.sleep(.8)
    return False
def moves(hi, lo, a, b, n):
    for _ in range(n): sens("acceleration", 0, hi, 0); time.sleep(a); sens("acceleration", 0, lo, 0); time.sleep(b)
    rest()
WORDS = "wake sun day tea jump bed alarm coffee window pillow kitchen shower sunrise january breakfast yoghurt toothbrush tomorrow".split()
def play(k):
    ns = nodes(); at = {}; [at.setdefault(x[0] or x[1], x[2]) for x in ns if x[0] or x[1]]; ts = [x for x in ns if x[0]]
    if k == "Math": solve()
    elif k == "Typing":
        q = max((x[0] for x in ts if "Close" not in x[0] and "Type it" not in x[0] and x[0] != "Typing"), key=len); sh("input text '" + q.replace(" ", "%s") + "'")
    elif k == "Colour tiles":
        c = next(x[0] for x in ts if x[0].startswith("Tap every")).split()[2]; [pat(*x[2]) for x in ns if x[1] == c]
    elif k == "Number order": [pat(*at[str(i)]) for i in range(1, 17)]
    elif k == "Odd one out":
        t = [x for x in ts if len(x[0]) == 1]; c = collections.Counter(x[0] for x in t); o = min(c, key=c.get); pat(*next(x for x in t if x[0] == o)[2])
    elif k == "True or false":
        for _ in range(4):
            e = next((x[0] for x in nodes() if "=" in x[0]), None)
            if not e: break
            l, r = e.replace("×", "*").split("="); pat(*at["True" if eval(l) == int(r) else "False"]); time.sleep(1)
    elif k == "Word scramble":
        t = [x for x in ts if len(x[0]) == 1 and x[0].isupper()]; w = next(w for w in WORDS if sorted(w.upper()) == sorted(x[0] for x in t))
        for ch in w.upper(): x = next(x for x in t if x[0] == ch); t.remove(x); pat(*x[2]); time.sleep(.15)
    elif k == "Card pairs":
        cards = {x[1]: x for x in ns if x[1].startswith("Card ")}; names = list(cards); seen = {}; done = set()
        def face(c): y = [q[0] for q in nodes() if q[3] == cards[c][3] and q[0]]; return y[0] if y else None
        for _ in range(26):
            left = [c for c in names if c not in done]
            if not left: break
            known = next(((a, b) for a, b in itertools.combinations([c for c in left if c in seen], 2) if seen[a] == seen[b]), None)
            if known: pat(*cards[known[0]][2]); pat(*cards[known[1]][2]); done |= set(known); time.sleep(.5); continue
            new = [c for c in left if c not in seen]; a = new[0]; pat(*cards[a][2]); time.sleep(.3); seen[a] = face(a)
            b = next((c for c in left if c != a and seen.get(c) == seen[a]), None) or next(c for c in left if c != a); pat(*cards[b][2])
            if seen.get(b) == seen[a]: done |= {a, b}
            time.sleep(1)
    elif k == "Read the clock":
        for _ in range(12):
            t = [x for x in nodes() if re.fullmatch(r"\d+:\d\d", x[0])]
            if len(t) < 4: break
            pat(*t[0][2]); time.sleep(1)
    elif k == "Colour trick":
        for _ in range(14):
            q = find("Green", True)
            if not q: break
            pat(*q[2]); time.sleep(.8)
    elif k == "Catch the dot":
        import io; from PIL import Image
        for i in range(60):
            im = Image.open(io.BytesIO(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)).convert("RGB").resize((108, 240)); p = [(x, y) for x in range(108) for y in range(35, 225) if im.getpixel((x, y))[0] > 240 and 165 < im.getpixel((x, y))[1] < 195 and im.getpixel((x, y))[2] < 90]
            if len(p) < 20: break
            pat(sum(x for x, _ in p) * 10 // len(p), sum(y for _, y in p) * 10 // len(p))
    elif k == "Shake": moves(28, 9.8, .15, .15, 26)
    elif k == "Steps": moves(12.6, 7.4, .28, .28, 14)
    elif k == "Squats": moves(6.2, 13.4, .7, .7, 5)
    elif k == "Jumps": moves(1, 27, .3, .3, 8)
    elif k == "Spin around": sens("gyroscope", 0, 3, 0); time.sleep(4); rest()
    elif k == "Balance": sens("acceleration", 0, 0, 9.81); time.sleep(8); rest()
    elif k == "Turn on the light": sens("light", 5); time.sleep(1); sens("light", 600); time.sleep(6)
PLAY = ["Math", "Colour tiles", "Typing", "Number order", "Odd one out", "True or false", "Word scramble", "Colour trick", "Card pairs", "Catch the dot", "Read the clock", "Shake", "Steps", "Squats", "Jumps", "Spin around", "Balance", "Turn on the light"]
LOOK = ["Light sequence", "Memory tiles", "Colour hunt", "Speak up"]
for k in PLAY + LOOK:
    if not goto(k): check(f"{k}: page opens", False); sh("input keyevent BACK"); continue
    shot("page-" + k.replace(" ", "-").lower()); k == "Catch the dot" and tap("Easy", True); tap("Try it", True); time.sleep(1.2); shot("play-" + k.replace(" ", "-").lower())
    if k in PLAY:
        try: play(k)
        except Exception as e: print("robot trouble", k, repr(e))
        time.sleep(1.5); ok = find("Use mission"); check(f"{k}: can be finished", ok)
    else: time.sleep(3); shot("play2-" + k.replace(" ", "-").lower()); check(f"{k}: opens", find("Close", True))
    if not find("Use mission"): tap("Close", True, 2)
    sh("input keyevent BACK"); time.sleep(1)
for k, txt in (("Photo match", "Take the photo"), ("Barcode", "Point at a barcode")):
    if goto(k):
        shot("page-" + k.split()[0].lower()); tap("Choose your"); time.sleep(4); shot("camera-" + k.split()[0].lower()); check(f"{k}: camera opens", find(txt))
        if k == "Photo match": tap(txt); time.sleep(2); shot("photo-saved"); tap("Try it", True); time.sleep(7); shot("photo-play"); check("Photo match: finds the same place", find("Use mission")); tap("Close", True, 1) if not find("Use mission") else None
        else: tap("Close", True)
        sh("input keyevent BACK"); time.sleep(1)
# clean slate, then several missions on one alarm, really ringing
goto("Math"); tap("Easy", True); tap("1", True); tap("Use mission"); time.sleep(1)
for _ in range(3): sh("input swipe 540 700 540 1900 150")
tap("Add another mission"); time.sleep(1); goto("Shake"); tap("Easy", True); tap("10", True); tap("Use mission"); time.sleep(1); shot("two-missions"); check("two missions on one alarm", find("On this alarm, in this order"))
sh("input keyevent BACK"); time.sleep(1); tap("Save alarm"); time.sleep(2); shot("home"); q = [x for x in nodes() if x[1].startswith("More for")]; pat(*q[-1][2]); time.sleep(1); shot("menu"); clear(); tap("Preview it now"); check("preview rings", wait_log("RINGING", 8)); on_ring(); tap("Start 2 missions"); solve(); time.sleep(1); shot("second-mission"); moves(28, 9.8, .15, .15, 14); check("both missions stop the alarm", wait_log("DISMISSED", 8)); tap("Close", True)
# sleep
sh(START); time.sleep(2); tap("Sleep", True); shot("sleep"); tap("Track my sleep"); time.sleep(9); shot("sleep-on"); check("sleep tracking runs", find("Stop and see my report")); tap("Stop and see my report"); time.sleep(4); shot("sleep-report"); check("sleep report appears", find("min in bed")); tap("Morning", True); shot("morning"); check("morning tab", find("How do you feel?")); sh("input swipe 540 1700 540 600 300"); time.sleep(1); shot("morning-2")
finish()
