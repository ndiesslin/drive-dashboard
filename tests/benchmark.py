"""Repeatable API 28 comparison. Run after tests/emulator.sh on the same disposable AVD."""
import argparse
import json
import os
import re
import statistics
import subprocess


def shell(cmd):
    return subprocess.check_output(["adb", "shell", cmd], text=True).strip()


def capture(pattern, data):
    return int(re.search(pattern, data).group(1))


if not (os.getenv("ANDROID_SERIAL", "").startswith("emulator-")
        and shell("getprop ro.kernel.qemu") == "1"
        and shell("getprop ro.build.version.sdk") == "28"
        and "1024x600" in shell("wm size")):
    raise SystemExit("Use the disposable Android 9 test AVD")

parser = argparse.ArgumentParser()
parser.add_argument("--launch-only", action="store_true",
                    help="Repeat the launch trials, skipping the 20-second CPU windows")
args = parser.parse_args()
pkg = "local.drive.dashboard"
sample = "local.sample.drive"
values = {}
print(shell(f"dumpsys package {pkg} | grep versionName"), flush=True)
# Keep the fixture visible between launches so Android doesn't restart Home itself.
shell(f"am force-stop {sample}; am start -W -n {sample}/.Sample --ez podcast true")
subprocess.check_call(["adb", "emu", "geo", "fix", "-122.1", "37.4", "30", "8", "27.7"])
if "Success" not in shell(f"cmd package compile -f -m speed {pkg}"):
    raise RuntimeError("Could not precompile the launcher")
times = []
for i in range(10):
    result = shell(f"am start -W -n {sample}/.Sample >/dev/null; sleep .45; "
                   f"am force-stop {pkg}; sleep .35; am start -W -n {pkg}/.Home")
    elapsed = capture(r"TotalTime: (\d+)", result)
    assert elapsed and "Status: ok" in result, result
    if i:
        times.append(elapsed)
values["launch_ms"] = times
print(times, flush=True)
if args.launch_only:
    shell("sleep 4")
    print(shell("dumpsys meminfo " + pkg + " | grep -E 'TOTAL:|apk mmap'"), flush=True)
    shell("am force-stop " + sample)
    raise SystemExit(0)
shell("sleep 4; uiautomator dump /sdcard/bench.xml")
ui = shell("cat /sdcard/bench.xml")
assert all(label in ui for label in ("The Morning Drive", "Lake Ave", "NOW PLAYING")), ui[:300]
pid = int(shell("pidof " + pkg))


def measure():
    raw = shell(f"cat /proc/{pid}/schedstat /proc/{pid}/stat /proc/uptime").splitlines()
    stat = raw[1].split()
    return int(raw[0].split()[0]), int(stat[13]) + int(stat[14]), float(raw[2].split()[0])


for i in range(3):
    shell("sleep 2")
    a, b, start = measure()
    shell("sleep 20")
    c, d, finish = measure()
    report = shell("dumpsys meminfo " + pkg)
    point = dict(elapsed_s=round(finish-start, 2), main_thread_ms=round((c-a)/1e6, 2),
                 process_cpu_ticks=d-b, total_pss_kib=capture(r"TOTAL:\s+(\d+)", report))
    # The TOTAL row lists PSS, private dirty, private clean and swap PSS.
    totals = re.search(r"^\s*TOTAL\s+(\d+)\s+(\d+)\s+(\d+)", report, re.MULTILINE)
    point["private_dirty_kib"] = int(totals.group(2))
    point["private_clean_kib"] = int(totals.group(3))
    point["apk_mapping_pss_kib"] = capture(r"\.apk mmap\s+(\d+)", report)
    for key, number in point.items():
        values.setdefault(key, []).append(number)
    print(point, flush=True)

assert str(pid) == shell("pidof " + pkg)
print(json.dumps({k: statistics.median(v) for k, v in values.items()}))
shell("am force-stop " + sample)
