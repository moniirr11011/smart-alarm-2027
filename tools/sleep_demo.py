"""Records a short, real demo of sleep tracking (microphone in the background) for Google's reviewers."""
from phone import *
boot(); time.sleep(25); phone_ok = adb("install", "-r", APK, t=180); print(phone_ok)
sh("settings put system screen_off_timeout 1800000; settings put global hide_error_dialogs 1"); sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS; dumpsys deviceidle whitelist +{PKG}")
sh(f"am start -W -n {PKG}/com.monirul.smartalarm.MainActivity"); time.sleep(4); tap("Set my first alarm"); [tap("Next", True) for _ in range(3)]; tap("Finish"); time.sleep(3); find("Settings", True)
rec = subprocess.Popen(["adb", "shell", "screenrecord --size 720x1600 --bit-rate 4000000 --time-limit 170 /sdcard/demo.mp4"]); time.sleep(3)
tap("Sleep", True); time.sleep(3); tap("Track my sleep"); time.sleep(3); shot("after-track"); print([x[:2] for x in nodes()])
w = find("While using"); w and (sh(f"input tap {w[2][0]} {w[2][1]}"), time.sleep(4))
if not find("Stop and see my report"): tap("Track my sleep"); time.sleep(4)
shot("tracking"); check("tracking screen", find("Stop and see my report"))
sh("input keyevent HOME"); time.sleep(4); shot("home"); sh("cmd statusbar expand-notifications"); time.sleep(5); shot("notification"); q = find("Sleep tracking is on"); check("notification shows", q)
check("microphone service", "SleepService" in sh("dumpsys activity services " + PKG)); q and sh(f"input tap {q[2][0]} {q[2][1]}"); time.sleep(4)
tap("Stop and see my report"); time.sleep(6); shot("report"); check("report", find("min in bed"))
sh("pkill -INT screenrecord"); time.sleep(4); adb("pull", "/sdcard/demo.mp4", f"{OUT}/demo.mp4"); finish()
