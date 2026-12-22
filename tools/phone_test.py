"""Sets alarms, locks, kills and restarts a virtual phone, and checks that it rings."""
from phone import *
import phone
boot(); time.sleep(20); adb("root"); time.sleep(4); adb("wait-for-device"); phone.api = api = int(sh("getprop ro.build.version.sdk")); print("API", api)
print(adb("install", "-r", APK, t=180)); sh("settings put system screen_off_timeout 1800000; settings put global hide_error_dialogs 1"); [sh(f"settings put global {k} 0") for k in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale")]; clear()
sh(f"am start -W -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(4); shot("welcome")
tap("Set my first alarm"); shot("time"); tap("Next", True); shot("sound"); tap("Next", True); shot("mission"); tap("Next", True); shot("permissions-before")
for c in (f"pm grant {PKG} android.permission.POST_NOTIFICATIONS", f"dumpsys deviceidle whitelist +{PKG}"): sh(c)
sh("input keyevent HOME"); sh(f"am start -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(3); shot("permissions-partly")
tap("Finish"); time.sleep(4); shot("home"); check("first alarm handed to Android as an alarm clock", PKG in sh("dumpsys alarm") and "alarm clock" in sh("dumpsys alarm").lower())
phone.full = full = api < 34 or "granted=true" in "".join(l for l in sh(f"dumpsys package {PKG}").splitlines() if "USE_FULL_SCREEN_INTENT" in l)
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
clear(); sh("input keyevent POWER"); check("power button does not hide the alarm", wait_log("SCREEN on again", 12) or "Awake" in sh("dumpsys power | grep mWakefulness=")); time.sleep(3); check("screen is on again", "Awake" in sh("dumpsys power | grep mWakefulness="))
clear(); pid = sh(f"pidof {PKG}").strip(); sh(f"kill -9 {pid}"); check("rings again after the app is killed", wait_log("RINGING", 100))

# 3. solve the mission for real
on_ring(); check("mission opens", tap("Start mission")); shot("math"); solve(); check("solving the mission stops the alarm", wait_log("DISMISSED", 10)); time.sleep(1); shot("good-morning"); check("sound stopped", not playing()); tap("Close", True)

# 5. snooze, test button, report, settings, every other screen
sh(f"am start -W -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(3); shot("home-after"); tap("Report", True); shot("report"); check("report lists the alarm", find("Up in"))
tap("Alarms", True); tap("Go Pro"); shot("pro"); tap("Back", True); tap("Settings", True); tap("Dark", True, scroll=True); shot("dark-settings"); tap("Alarms", True); shot("dark-home"); tap("Report", True); shot("dark-report"); tap("Settings", True); tap("Light", True, scroll=True)
tap("Settings", True); shot("settings"); tap("Alarm health"); shot("health"); clear(); tap("Ring a test alarm", scroll=True); check("test alarm rings in 10 seconds", wait_log("RINGING", 30)); on_ring(); clear(); tap("Snooze"); check("snooze stops it for now", wait_log("SNOOZED", 6)); clear()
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
time.sleep(4); tap("Alarms", True); tap("Sleep", True); shot("sleep"); tap("Morning", True); shot("morning"); tap("Alarms", True); shot("home-pro"); tap("Add alarm"); tap("Wake-up mission", scroll=True); shot("missions"); check("missions are shown with previews", find("Colour tiles") and find("Light sequence")); sh("input keyevent BACK"); time.sleep(1)
sh("input swipe 540 700 540 1700 300"); tap("Sound", True, scroll=True); shot("sounds-gentle"); tap("Classical", True); shot("sounds-classical"); tap("Nature", True); sh("input swipe 900 420 200 420 300"); time.sleep(1); tap("Loud wake-up", True); tap("Loud siren", scroll=True); time.sleep(1); shot("sounds"); check("sound preview plays", playing()); sh("input keyevent BACK"); time.sleep(1); check("preview stops on leaving", not playing())
tap("Wallpaper", True, scroll=True)
shot("faces-1"); 
for i in range(6): sh("input swipe 540 1800 540 500 400"); time.sleep(1); shot(f"faces-{i+2}")
check("faces are shown in groups", find("Simple"))
check("snoozed alarm rings again", wait_log("RINGING id=-1 snoozes=1", 330)); on_ring()
# 7. switch the phone off in the middle of the alarm, with a PIN set
sh("locksettings set-pin 1234"); time.sleep(2); subprocess.run(["adb", "reboot"], timeout=60); time.sleep(20); boot(); t0 = time.time()
ok = wait_log("RINGING", 120); check("rings again after power-off, before the phone is unlocked", ok, f"{time.time()-t0:.0f}s after start"); check("alarm screen is back after the restart", on_ring(20)); time.sleep(2); shot("after-restart"); time.sleep(8); shot("after-restart-8s")
print(sh("dumpsys window | grep -iE 'mCurrentFocus|isKeyguardShowing|mOccluded|showing=|occluded'"))
open(f"{OUT}/keyguard.txt", "w").write(sh("dumpsys window policy") + sh("dumpsys activity activities | head -60"))
sh("input keyevent SLEEP"); time.sleep(3); sh("input keyevent WAKEUP"); time.sleep(4); shot("after-restart-screen-off-on")

# 8. touch works before the first unlock (the screen reader tool does not, so tap by position), then unlock and solve for real
W, H = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]); nav = 0.055 if api < 34 else 0.035
sh(f"input tap {W//2} {int(H*(0.945-nav))}"); time.sleep(2); shot("mission-before-unlock")
sh("input keyevent HOME"); sh("wm dismiss-keyguard"); time.sleep(2); sh("input text 1234"); sh("input keyevent ENTER"); time.sleep(8); print(sh("dumpsys power | grep mWakefulness=")); shot("unlocked"); sh(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow"); check("alarm is on screen again after unlocking", on_ring(15))
if not find("Start mission"): tap("Back to alarm", True, 2)
on_ring(); check("mission opens after restart", tap("Start mission")); shot("math-2"); solve(); check("solving the mission after restart stops the alarm", wait_log("DISMISSED", 10)); time.sleep(1); shot("good-morning-2"); check("sound stopped again", not playing())

finish()
