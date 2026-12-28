"""Time to the first observed populated dashboard. Use the benchmark AVD after benchmark.py."""
import os
import statistics
import subprocess
import time


def adb(*args):
    return subprocess.check_output(["adb", *args])


def shell(cmd):
    return adb("shell", cmd).decode().strip()


def regions():
    # Ignore the clock and GPS speed. Match the idle dashboard, including the controls and the four dock labels.
    raw = adb("exec-out", "screencap")
    size = 1024 * 600 * 4
    assert len(raw) in (size + 12, size + 16)
    pixels = memoryview(raw)[-size:]
    def crop(x1, y1, x2, y2):
        return b"".join(bytes(pixels[(1024*y+x1)*4:(1024*y+x2)*4])[::12]
                        for y in range(y1, y2, 2))

    return [crop(530, 85, 960, 222), crop(90, 100, 427, 182),
            crop(530, 397, 960, 458), crop(24, 500, 1000, 580)]


def matches(frame, reference):
    # Ignore font antialiasing and require each region to agree separately.
    return all(sum(abs(a-b) > 48 for a, b in zip(x, y)) < len(y) * .015
               for x, y in zip(frame, reference))


if not (os.getenv("ANDROID_SERIAL", "").startswith("emulator-")
        and shell("getprop ro.kernel.qemu") == "1"
        and shell("getprop ro.build.version.sdk") == "28"
        and "1024x600" in shell("wm size")):
    raise SystemExit("Use the disposable API 28 emulator")

pkg = "local.drive.dashboard"
sample = "local.sample.drive"

if __name__ == "__main__":
    shell(f"am force-stop {sample}; "
          "input keyevent 3; sleep 2")
    ui = shell("uiautomator dump /sdcard/visible.xml >/dev/null && cat /sdcard/visible.xml")
    assert all(label in ui for label in ("Maps", "Play Music", "Open navigation", "Apps"))
    reference = regions()
    timings = []
    for i in range(10):
        shell(f"am start -W -a android.settings.SETTINGS >/dev/null; sleep .45; am force-stop {pkg}; sleep .35")
        before = time.monotonic()
        result = shell(f"am start -W -n {pkg}/.Home")
        assert "Status: ok" in result
        while not matches(regions(), reference):
            if time.monotonic() - before > 4:
                raise RuntimeError("Dashboard never matched the populated dock and media reference")
        duration = round(1000 * (time.monotonic() - before))
        if i:
            timings.append(duration)
    print("Observed populated screen (ms)", timings, "median", statistics.median(timings), flush=True)
    shell(f"am force-stop {sample}")
