"""Drives a real Android system: sets alarms, locks, kills and restarts the phone, and checks that it rings."""
import re, subprocess, sys, time, os
APK, OUT = sys.argv[1:]; os.makedirs(OUT, exist_ok=True); PKG = "com.monirul.smartalarm.test"; res = []; n = [0]; T0 = time.time()
def adb(*a, t=60):
    try: return subprocess.run(["adb", *a], capture_output=True, text=True, timeout=t, errors="replace").stdout
    except subprocess.TimeoutExpired: return ""
sh = lambda c, t=60: adb("shell", c, t=t)
def shot(name):
    n[0] += 1
    with open(f"{OUT}/{n[0]:02d}-{name}.png", "wb") as f: subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, timeout=60)
def check(name, ok, info=""):
    res.append((bool(ok), name, info)); print("PASS" if ok else "FAIL", name, info, flush=True)
    open(f"{OUT}/progress.txt", "a").write(f"{time.time()-T0:5.0f}s {'PASS' if ok else 'FAIL'} {name} {info}\n")
    if not ok and sum(not r[0] for r in res) > 9: finish()
    if not ok: shot("FAIL-" + re.sub(r"\W+", "-", name)[:40])
def finish():
    crash = [l for l in adb("logcat", "-d", "-b", "crash").splitlines() if PKG in l or "smartalarm" in l]; res.append((not crash, "no crashes", "\n".join(crash[:8])))
    open(f"{OUT}/results.txt", "w").write(f"API {globals().get('api')}\nfull-screen granted at install: {globals().get('full')}\n" + "\n".join(("PASS " if a else "FAIL ") + b + ("  " + c if c else "") for a, b, c in res) + "\n\n" + log()[-6000:])
    sys.exit(0 if all(r[0] for r in res) else 1)
def nodes():
    for _ in range(4):
        sh("rm -f /data/local/tmp/u.xml; uiautomator dump --compressed /data/local/tmp/u.xml", 30); x = sh("cat /data/local/tmp/u.xml")
        if "<node" in x: break
        time.sleep(1)
    import html
    r = []
    for m in re.finditer(r'<node [^>]*>', x):
        g = dict(re.findall(r'([\w-]+)="([^"]*)"', m[0])); b = list(map(int, re.findall(r'\d+', g.get("bounds", "[0,0][0,0]"))))
        r.append((html.unescape(g.get("text", "")), html.unescape(g.get("content-desc", "")), ((b[0]+b[2])//2, (b[1]+b[3])//2), b))
    return r
def find(s, exact=False): return next((q for q in nodes() if (s in (q[0], q[1]) if exact else s in q[0] or s in q[1])), None)
def tap(s, exact=False, tries=5, scroll=False):
    for _ in range(tries):
        q = find(s, exact)
        if q: sh(f"input tap {q[2][0]} {q[2][1]}"); time.sleep(1.2); return True
        d = find("isn't responding") or find("isn’t responding")
        if d: w = find("Wait", True); w and sh(f"input tap {w[2][0]} {w[2][1]}"); print("system dialog", d[0])
        if scroll: sh("input swipe 540 1700 540 900 300")
        time.sleep(1)
    check(f"find '{s}'", False); return False
log = lambda: adb("logcat", "-d", "-s", "SmartAlarm:*", "AndroidRuntime:E")
def wait_log(s, secs):
    e = time.time() + secs
    while time.time() < e:
        if s in log(): return True
        time.sleep(1)
    return False
clear = lambda: adb("logcat", "-c")
top = lambda: next((l.strip() for l in sh("dumpsys activity activities").splitlines() if "ResumedActivity" in l), "")
def on_ring(secs=8):
    e = time.time() + secs
    while time.time() < e:
        if "RingActivity" in top(): return True
        time.sleep(1)
    return False
def playing(): return bool(re.search(r"usage=USAGE_ALARM[^\n]*", "\n".join(l for l in sh("dumpsys audio").splitlines() if "state:started" in l)))
def boot():
    adb("wait-for-device", t=240)
    for _ in range(150):
        if sh("getprop sys.boot_completed").strip() == "1": return
        time.sleep(2)
def solve():
    for _ in range(8):
        ns = nodes(); q = next((x[0] for x in ns if re.fullmatch(r"\d+ [+×] \d+( \+ \d+)?", x[0])), None)
        if not q: return
        at = {x[0]: x[2] for x in ns}
        for k in [*str(eval(q.replace("×", "*"))), "OK"]: sh(f"input tap {at[k][0]} {at[k][1]}")
        time.sleep(.6)
boot(); time.sleep(20); adb("root"); time.sleep(4); adb("wait-for-device"); api = int(sh("getprop ro.build.version.sdk")); print("API", api)
print(adb("install", "-r", APK, t=180)); sh("settings put system screen_off_timeout 1800000; settings put global hide_error_dialogs 1"); [sh(f"settings put global {k} 0") for k in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale")]; clear()
sh(f"am start -W -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(4); shot("welcome")
tap("Set my first alarm"); shot("time"); tap("Next", True); shot("sound"); tap("Next", True); shot("mission"); tap("Next", True); shot("permissions-before")
for c in (f"pm grant {PKG} android.permission.POST_NOTIFICATIONS", f"dumpsys deviceidle whitelist +{PKG}"): sh(c)
sh("input keyevent HOME"); sh(f"am start -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(3); shot("permissions-partly")
tap("Finish"); time.sleep(4); shot("home"); check("first alarm handed to Android as an alarm clock", PKG in sh("dumpsys alarm") and "alarm clock" in sh("dumpsys alarm").lower())
full = api < 34 or "granted=true" in "".join(l for l in sh(f"dumpsys package {PKG}").splitlines() if "USE_FULL_SCREEN_INTENT" in l)
if api >= 34: sh(f"appops set {PKG} USE_FULL_SCREEN_INTENT allow")

# 1. a real alarm set through the screens, phone locked and in deep sleep
tap("Add alarm"); shot("editor"); tap("Wallpaper", scroll=True); shot("wallpapers"); tap("New Year 2027"); time.sleep(1); shot("wallpaper-2027"); tap("Use New Year 2027"); check("choosing a wallpaper returns to the editor", find("Save alarm")); tap("Back", True)
while not 1 <= int(sh("date +%S").strip() or 0) <= 25: time.sleep(1)
tap("Add alarm"); clear(); tap("Save alarm")
time.sleep(1); shot("home-two"); sh("input keyevent SLEEP"); sh("dumpsys battery unplug; dumpsys deviceidle force-idle")
check("rings by itself while locked and in deep sleep", wait_log("RINGING", 90)); check("alarm screen opens over the lock screen", on_ring()); time.sleep(3); shot("ringing-locked"); check("sound is playing as an alarm", playing())
sh("dumpsys deviceidle unforce; dumpsys battery reset")

# 2. cheating: volume, home button, killing the app
v = lambda: re.findall(r"STREAM_ALARM.*?streamVolume:(\d+)", sh("dumpsys audio"), re.S)
for _ in range(6): sh("input keyevent VOLUME_DOWN")
time.sleep(2); a = v(); check("volume buttons do not quieten it", not a or int(a[0]) >= 4, str(a[:1]))
sh(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow"); sh("input keyevent HOME"); time.sleep(1); sh("wm dismiss-keyguard"); sh("input keyevent HOME"); check("comes back after pressing Home", on_ring(12))
clear(); pid = sh(f"pidof {PKG}").strip(); sh(f"kill -9 {pid}"); check("rings again after the app is killed", wait_log("RINGING", 100))

# 3. solve the mission for real
on_ring(); check("mission opens", tap("Start mission")); shot("math"); solve(); check("solving the mission stops the alarm", wait_log("DISMISSED", 10)); time.sleep(1); shot("good-morning"); check("sound stopped", not playing()); tap("Close", True)

# 5. snooze, test button, report, settings, every other screen
sh(f"am start -W -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(3); shot("home-after"); tap("Report", True); shot("report"); check("report lists the alarm", find("Up in"))
tap("Settings", True); shot("settings"); tap("Alarm health"); shot("health"); clear(); tap("Ring a test alarm", scroll=True); check("test alarm rings in 10 seconds", wait_log("RINGING", 30)); on_ring(); clear(); tap("Snooze"); check("snooze stops it for now", wait_log("SNOOZED", 6))
sh(f"am start -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(3)
for _ in range(4):
    if find("Settings", True): break
    sh("input keyevent BACK"); time.sleep(1)
tap("Settings", True); q = None
for _ in range(4):
    q = find("Version", True)
    if q: break
    sh("input swipe 540 1700 540 600 300"); time.sleep(1)
if q:
    for _ in range(5): sh(f"input tap {q[2][0]} {q[2][1]}")
time.sleep(4); tap("Alarms", True); shot("home-pro"); tap("Add alarm"); tap("Wake-up mission", scroll=True)
for m in ("Typing", "Memory tiles", "Number order", "Shake"):
    tap(m, True); shot("choose-" + m.split()[0].lower()); tap("Try it", scroll=True); time.sleep(2 if m != "Memory tiles" else .1); shot("try-" + m.split()[0].lower())
    if m == "Number order":
        for i in range(1, 17): tap(str(i), True, 2)
        time.sleep(1); check("number order can be finished", not find("Tap 16"))
    if not find("Wake-up mission"): (sh("input keyevent BACK"), time.sleep(1)) if m == "Typing" else None; tap("Close", True, 2) if find("Close", True) else None
    sh("input swipe 540 700 540 1700 300"); time.sleep(1)
sh("input keyevent BACK"); time.sleep(1)
sh("input swipe 540 700 540 1700 300"); tap("Sound", True, scroll=True); tap("Loud siren", scroll=True); time.sleep(1); shot("sounds"); check("sound preview plays", playing()); sh("input keyevent BACK"); time.sleep(1); check("preview stops on leaving", not playing())
tap("Wallpaper", True, scroll=True)
for w in ("Northern lights", "Calm ocean", "Red alert", "Night city"):
    tap(w, scroll=True); time.sleep(1); shot("scene-" + w.split()[1]); tap("Back", True)
for _ in range(3): sh("input keyevent BACK"); time.sleep(1)
clear()
if not find("Go Pro") and find("Settings", True):
    tap("Settings", True)
    for _ in range(4):
        q = find("Version", True)
        if q: break
        sh("input swipe 540 1700 540 600 300"); time.sleep(1)
    if q:
        for _ in range(5): sh(f"input tap {q[2][0]} {q[2][1]}")
    time.sleep(4); tap("Alarms", True)
tap("Go Pro"); shot("pro"); sh("input keyevent BACK"); time.sleep(1); tap("Settings", True); tap("Light", True, scroll=True); time.sleep(1); shot("light-settings"); tap("Alarms", True); shot("light-home")
# 6. ring once more for the power-off test
def new_alarm():
    sh(f"am start -W -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(2); tap("Alarms", True)
    while not 1 <= int(sh("date +%S").strip() or 0) <= 25: time.sleep(1)
    tap("Add alarm"); clear(); tap("Save alarm")
new_alarm(); check("another alarm rings", wait_log("RINGING", 90))
# 7. switch the phone off in the middle of the alarm, with a PIN set
sh("locksettings set-pin 1234"); time.sleep(2); subprocess.run(["adb", "reboot"], timeout=60); time.sleep(20); boot(); t0 = time.time()
ok = wait_log("RINGING", 120); check("rings again after power-off, before the phone is unlocked", ok, f"{time.time()-t0:.0f}s after start"); check("alarm screen is back after the restart", on_ring(20)); time.sleep(2); shot("after-restart"); time.sleep(8); shot("after-restart-8s")
print(sh("dumpsys window | grep -iE 'mCurrentFocus|isKeyguardShowing|mOccluded|showing=|occluded'"))
open(f"{OUT}/keyguard.txt", "w").write(sh("dumpsys window policy") + sh("dumpsys activity activities | head -60"))
sh("input keyevent SLEEP"); time.sleep(3); sh("input keyevent WAKEUP"); time.sleep(4); shot("after-restart-screen-off-on")

# 8. touch works before the first unlock (the screen reader tool does not, so tap by position), then unlock and solve for real
W, H = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]); nav = 0.055 if api < 34 else 0.035
sh(f"input tap {W//2} {int(H*(0.945-nav))}"); time.sleep(2); shot("mission-before-unlock")
sh("input keyevent HOME"); sh("wm dismiss-keyguard"); time.sleep(2); sh("input text 1234"); sh("input keyevent ENTER"); time.sleep(8); shot("unlocked"); sh(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow"); check("alarm is on screen again after unlocking", on_ring(15))
if not find("Start mission"): tap("Back to alarm", True, 2)
on_ring(); check("mission opens after restart", tap("Start mission")); shot("math-2"); solve(); check("solving the mission after restart stops the alarm", wait_log("DISMISSED", 10)); time.sleep(1); shot("good-morning-2"); check("sound stopped again", not playing())

finish()
