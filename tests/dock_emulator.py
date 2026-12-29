"""Exercise dock updates and cache invalidation on the disposable 1024 x 600 API 28 emulator."""
import os
import re
import subprocess
import xml.etree.ElementTree as ET
from ui_dump import hierarchy


def shell(cmd):
    return subprocess.check_output(["adb", "shell", cmd], text=True).strip()


def find(label):
    xml = hierarchy()
    for node in ET.fromstring(xml).iter("node"):
        if node.get("text", "").lower() == label.lower():
            l, t, r, b = map(int, re.findall(r"\d+", node.get("bounds")))
            return (l + r)//2, (t + b)//2
    raise AssertionError("Missing " + label)


def tap(label):
    x, y = find(label)
    shell(f"input tap {x} {y}; sleep .7")


def replace(label):
    shell("input swipe 120 540 120 540 900; sleep .75")
    tap(label)


def check(label):
    x, y = find(label)
    assert x < 218 and y > 493, f"Expected {label} in first slot, got {x}, {y}"
    print("Dock displays", label, flush=True)


def restart():
    shell("am start -W -a android.settings.SETTINGS >/dev/null; "
          "am force-stop local.drive.dashboard; am start -W -n local.drive.dashboard/.Home; sleep 1")


if not (os.getenv("ANDROID_SERIAL", "").startswith("emulator-")
        and shell("getprop ro.kernel.qemu") == "1"
        and shell("getprop ro.build.version.sdk") == "28"
        and "1024x600" in shell("wm size")):
    raise SystemExit("Use the disposable API 28 emulator")

shell("input keyevent 3; sleep 1")
# Fresh RC11 has four unassigned slots. An upgrade can retain the RC10 dock.
if hierarchy().count('text="Pin"') == 4:
    tap("Pin")
    tap("Maps")
check("Maps")
replace("Clock")
check("Clock")
restart()
check("Clock")
tap("Clock")
assert "deskclock" in shell("dumpsys window | grep mCurrentFocus")
shell("input keyevent 3; sleep .6")
replace("Clear slot")
check("Pin")
restart()
check("Pin")
tap("Pin")
tap("Maps")
check("Maps")
restart()
check("Maps")
print("Changed, launched, cleared and restored a pin across process restarts")
