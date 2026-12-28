"""Loopback ELM327 simulator + end-to-end fallback checks on the disposable API 28 AVD.

Run after emulator.sh with no saved OBD adapter. Supply an empty screenshot directory.
The simulator accepts only loopback connections. No vehicle or external network required.
"""
import os
from pathlib import Path
import re
import socketserver
import subprocess
import sys
import threading
import time
import xml.etree.ElementTree as ET


def shell(cmd):
    return subprocess.check_output(["adb", "shell", cmd], text=True).strip()


def choose(prefix):
    for _ in range(3):
        data = shell("uiautomator dump /sdcard/elm.xml >/dev/null && cat /sdcard/elm.xml")
        if not data.startswith("<"):
            continue
        for node in ET.fromstring(data).iter("node"):
            if node.get("text", "").startswith(prefix):
                x, y, r, b = map(int, re.findall(r"\d+", node.get("bounds")))
                shell(f"input tap {(x+r)//2} {(y+b)//2}; sleep .6")
                return
    raise RuntimeError(f"Missing control {prefix}")


class Adapter(socketserver.StreamRequestHandler):
    def handle(self):
        command = bytearray()
        self.connection.settimeout(12)
        try:
            while True:
                value = self.rfile.read(1)
                if not value:
                    return
                if value != b"\r":
                    command.extend(value)
                    if len(command) > 16:
                        raise ValueError(command)
                    continue
                cmd = command.decode("ascii")
                command.clear()
                if cmd == "010C":
                    reply = "41 0C 26 48"
                elif cmd == "010D":
                    reply = self.server.speed
                elif cmd in ("ATE0", "ATL0", "ATH0", "ATSP0"):
                    reply = "OK"
                else:
                    raise ValueError(cmd)
                self.server.seen.add(reply)
                self.wfile.write(reply[:2].encode())
                time.sleep(.02)
                self.wfile.write((reply[2:] + "\r>").encode())
        except OSError:
            return


class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True
    speed = "41 0D 50"
    seen = set()


def shot(name):
    data = subprocess.check_output(["adb", "exec-out", "screencap", "-p"])
    (out / (name + ".png")).write_bytes(data)
    # Compare only the dial, excluding the clock, navigation and media.
    raw = subprocess.check_output(["adb", "exec-out", "screencap"])
    assert len(raw) in (1024*600*4+12, 1024*600*4+16)
    pixels = raw[-1024*600*4:]
    return b"".join(pixels[(y*1024+112)*4:(y*1024+403)*4] for y in range(130, 375))


if not (os.getenv("ANDROID_SERIAL", "").startswith("emulator-")
        and shell("getprop ro.kernel.qemu") == "1"
        and shell("getprop ro.build.version.sdk") == "28"
        and "1024x600" in shell("wm size")):
    raise SystemExit("Use the disposable API 28 emulator")
out = Path(sys.argv[1])
out.mkdir(exist_ok=False)
with Server(("127.0.0.1", 35000), Adapter) as server:
    threading.Thread(target=server.serve_forever, daemon=True).start()
    shell("input keyevent 3; sleep 1")
    subprocess.check_call(["adb", "emu", "geo", "fix", "-122.1", "37.4", "30", "8", "27.7"])
    shell("sleep 2")
    gps = shot("gps")
    shell("input swipe 320 250 190 250 300; sleep .5; input tap 250 250; sleep .5")
    choose("Wi-Fi ·")
    shell("input tap 450 313; sleep .5; input keyevent 123; input keyevent " +
          " ".join(["67"]*24) + "; input text 10.0.2.2:35000")
    choose("CONNECT")
    shell("sleep 2")
    rpm = shot("rpm")
    shell("input swipe 190 250 320 250 300; sleep 1")
    speed = shot("speed")
    server.speed = "41 0D 00"
    shell("sleep 1")
    stopped = shot("stopped")
    server.speed = "NO DATA"
    shell("sleep 1.5")
    fallback = shot("fallback")
    server.speed = "41 0D 50"
    shell("sleep 2")
    recovered = shot("recovered")
    assert len({gps, rpm, speed, stopped}) == 4
    assert gps == fallback and speed == recovered
    assert {"41 0C 26 48", "41 0D 00", "41 0D 50", "NO DATA"} <= server.seen
    print("RPM, speed, stopped, GPS fallback and recovery passed")
    shell("input swipe 320 250 190 250 300; sleep .5; input tap 250 250; sleep .5")
    choose("Forget adapter")
    server.shutdown()
