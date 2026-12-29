"""Verify the GPS-only dashboard on the disposable Android 9 AVD after emulator.sh."""
import re
import xml.etree.ElementTree as ET
from visible_start import adb, pkg, shell
from ui_dump import hierarchy


def ui():
    root = ET.fromstring(hierarchy())
    for node in root.iter("node"):
        assert node.get("text") not in (
            "Weather", "OBD-II", "RPM", "Trip", "Device diagnostics", "Restore suggested pins",
            "Back up settings", "Restore settings", "Volume control",
        )
        assert not node.get("text", "").startswith("Volume control ·")
    return root


def service_active():
    return ".GpsService" in shell(f"dumpsys activity services {pkg}")


def tap(label):
    for node in ui().iter("node"):
        if node.get("text", "").casefold().startswith(label.casefold()):
            x, y, r, b = map(int, re.findall(r"\d+", node.get("bounds")))
            shell(f"input tap {(x+r)//2} {(y+b)//2}; sleep .65")
            return
    raise AssertionError("Missing " + label)


def dial():
    raw = adb("exec-out", "screencap")[-1024*600*4:]
    return b"".join(raw[(y*1024+112)*4:(y*1024+403)*4] for y in range(130, 375))


def drive(speed):
    adb("emu", "geo", "fix", "-122.1", "37.4", "30", "8", speed)
    shell("sleep 2")
    return dial()


package = shell("dumpsys package " + pkg)
for permission in ("BLUETOOTH", "INTERNET", "ACCESS_NETWORK_STATE"):
    assert "android.permission." + permission not in package, permission
shell("input keyevent 3; sleep .6")
assert ui().find(".//node[@content-desc='Speed. Tap for GPS.']") is not None
moving = drive("27.7")
for gesture in ("320 250 190 250", "190 250 320 250"):
    shell(f"input swipe {gesture} 300; sleep .6")
    assert dial() == moving, "Speed changed on center swipe"
stopped = drive("0")
assert stopped != moving
# Android 9 can keep the provider running even when location_mode reads zero.
providers = shell("settings get secure location_providers_allowed")
assert "gps" in providers.split(","), "Use the test AVD configured by emulator.sh"
try:
    shell("settings put secure location_providers_allowed -gps; sleep 2")
    assert dial() not in (stopped, moving), "Lost GPS should clear the speed"
finally:
    shell("settings put secure location_providers_allowed +gps; sleep 1")
assert drive("27.7") == moving
print("GPS speed, center swipes, zero, signal loss and recovery passed", flush=True)
shell("input tap 630 35; sleep .6")
tap("Preferences")
tap("Startup app")
assert ui().find(".//node[@text='Open after boot']") is not None
shell("input keyevent 4; sleep .6; input keyevent 3; sleep .6")
assert not service_active(), "GPS must be opt-in"
shell("input tap 760 35; sleep .6")
tap("Preferences")
tap("Background GPS")
tap("Start")
assert service_active()
# Put another app in front, change speed, then return to the dial.
shell("am start -W -a android.settings.SETTINGS >/dev/null; sleep 1")
assert "com.android.settings" in shell("dumpsys window | grep mCurrentFocus")
assert service_active()
assert pkg in shell("dumpsys location | grep 'gps.*local.drive.dashboard'")
adb("emu", "geo", "fix", "-122.1", "37.4", "30", "8", "0")
shell("sleep 2; input keyevent 3; sleep 1.5")
assert dial() == stopped, "Speed failed to update after returning Home"
assert drive("27.7") == moving
shell("input tap 760 35; sleep .6")
tap("Preferences")
tap("Stop background GPS")
assert not service_active()
shell("input keyevent 3; sleep 1")
assert drive("0") == stopped, "Foreground speed should continue after stopping background GPS"
print("Preferences, optional GPS session, return to Home and stop passed")
