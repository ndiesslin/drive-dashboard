"""Check drawer lifecycle and live retinting on a disposable API 28 emulator with default pins."""
import re
import xml.etree.ElementTree as ET
from visible_start import adb, pkg, shell


def screen():
    return ET.fromstring(shell("uiautomator dump /sdcard/drawer.xml >/dev/null && cat /sdcard/drawer.xml"))


def bounds(node):
    return list(map(int, re.findall(r"\d+", node.get("bounds"))))


def tap(prefix):
    for node in screen().iter("node"):
        if node.get("text", "").startswith(prefix):
            l, t, r, b = bounds(node)
            shell(f"input tap {(l+r)//2} {(t+b)//2}; sleep .5")
            return
    raise AssertionError("Missing " + prefix)


def theme(choice):
    shell("input keyevent 3; sleep .5; input tap 630 35; sleep .5")
    tap("Preferences")
    tap("Display mode")
    tap(choice)
    shell("input keyevent 3; sleep 1")


def check_grid(day):
    grid = screen().find(".//node[@class='android.widget.GridView']")
    assert grid is not None and len(grid) >= 4
    raw = adb("exec-out", "screencap")[-1024*600*4:]
    for tile in grid[:4]:
        l, t, r, b = bounds(tile)
        # Both the upper icon and lower label must contrast with the grid in each mode.
        for top, bottom in ((t, (t+b)//2), ((t+b)//2, b)):
            values = b"".join(raw[(1024*y+l)*4:(1024*y+r)*4:4] for y in range(top, bottom))
            assert (sum(values)/len(values) > 128) == day, (day, bounds(tile))
            assert min(values) < 40 and max(values) > 215, bounds(tile)


original = shell("cmd uimode night").split()[-1]
assert original in ("yes", "no", "auto")
shell("input keyevent 3; sleep 1")
pid = shell("pidof " + pkg)
assert pid
try:
    shell("cmd uimode night no")
    theme("Follow Android")
    # Two taps issued together should still produce a single dialog.
    shell("input tap 905 539 & input tap 905 539; wait; sleep 1")
    check_grid(True)
    for night in ("yes", "no"):
        shell(f"cmd uimode night {night}; sleep 1")
        check_grid(night == "no")
    shell("input keyevent 4; sleep .6")
    assert screen().find(".//node[@class='android.widget.GridView']") is None
    print("Single drawer and day/night/day grid checks passed", flush=True)
    for night in ("yes", "no"):
        shell("input tap 905 539; am start -W -a android.settings.SETTINGS >/dev/null; "
              f"cmd uimode night {night}; sleep .6; input keyevent 3; sleep 1")
        root = screen()
        assert root.find(".//node[@class='android.widget.GridView']") is None
        assert root.find(".//node[@text='Open navigation']") is not None
        pixels = adb("exec-out", "screencap")[-1024*600*4:]
        assert (pixels[4*(1024*50+2)] > 128) == (night == "no")
        assert shell("pidof " + pkg) == pid
    print("Drawer interruption and warm theme returns passed")
finally:
    shell(f"cmd uimode night {original}; input keyevent 3; sleep 1")
    theme("Dark")
