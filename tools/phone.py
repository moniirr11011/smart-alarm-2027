"""Shared tools for driving a virtual phone."""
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
