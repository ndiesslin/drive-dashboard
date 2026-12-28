"""App grid memory and warm Home latency on the disposable API 28 benchmark emulator."""
import argparse
import json
import re
import time
from visible_start import matches, pkg, regions, sample, shell


def ui():
    return shell("uiautomator dump /sdcard/return.xml >/dev/null && cat /sdcard/return.xml")


def memory():
    report = shell("dumpsys meminfo " + pkg)
    return dict(total_pss_kib=int(re.search(r"TOTAL:\s+(\d+)", report)[1]),
                apk_mapping_pss_kib=int(re.search(r"\.apk mmap\s+(\d+)", report)[1]))


parser = argparse.ArgumentParser()
parser.add_argument("--drawer-only", action="store_true",
                    help="Repeat drawer samples with an extra ten-second settling interval")
args = parser.parse_args()
shell(f"am force-stop {sample}; am start -W -a android.settings.SETTINGS >/dev/null; "
      f"am force-stop {pkg}; am start -W -n {pkg}/.Home; sleep 2")
screen = ui()
assert all(label in screen for label in ("Maps", "Play Music", "Apps"))
pid = shell("pidof " + pkg)
reference = regions()
points = {"before": memory()}
for i in range(1, 11):
    shell("input tap 905 539; sleep .65")
    assert "GridView" in ui()
    if i == 1:
        points["open"] = memory()
    shell("input keyevent 4; sleep .65")
    assert matches(regions(), reference)
    if i in (1, 5, 10):
        points["closed_" + str(i)] = memory()
assert shell("pidof " + pkg) == pid, "Home process restarted"
if args.drawer_only:
    shell("sleep 10")
    points["settled"] = memory()
    print(json.dumps(points), flush=True)
    raise SystemExit(0)
print(json.dumps(points), flush=True)
# Use actual dock shortcuts and Android's Home key, without starting routes or tracks.
warm = {"maps": [], "music": []}
for i in range(6):
    for name, x, package in (("maps", 115, "com.google.android.apps.maps"),
                             ("music", 315, "com.google.android.music")):
        shell(f"input tap {x} 540; sleep {4 if i == 0 else 1.5}")
        focus = shell("dumpsys window | grep mCurrentFocus")
        assert package in focus, focus
        start = time.monotonic()
        shell("input keyevent 3")
        while not matches(regions(), reference):
            if time.monotonic() - start > 5:
                raise RuntimeError("Home did not return to the populated reference from " + name)
        elapsed = round((time.monotonic() - start) * 1000)
        assert shell("pidof " + pkg) == pid, "Home process restarted"
        if i:
            warm[name].append(elapsed)
        shell("sleep .65")
print(json.dumps(warm), flush=True)
print(json.dumps({"after_returns": memory()}), flush=True)
