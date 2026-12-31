"""Run after emulator.sh on the disposable API 28 AVD, with its silent player installed."""
import re
import xml.etree.ElementTree as ET
from ui_dump import hierarchy
from visible_start import sample, shell


def screen():
    return ET.fromstring(hierarchy())


def tap(prefix):
    for node in screen().iter("node"):
        if node.get("text", "").startswith(prefix):
            l, t, r, b = map(int, re.findall(r"\d+", node.get("bounds")))
            shell(f"input tap {(l+r)//2} {(t+b)//2}; sleep .55")
            return
    raise AssertionError("Missing " + prefix)


def options():
    shell("input swipe 605 429 605 429 800; sleep .6")


def start(initial):
    shell(f"am force-stop {sample}; am start -W -n {sample}/.Sample --ez bridge true "
          f"--ei initial {initial} >/dev/null; input keyevent 3; sleep 2")


def report(state=None):
    extra = "" if state is None else f"--ei state {state}"
    shell(f"am broadcast -a local.sample.drive.REPORT -p {sample} {extra}; sleep .6")


def expect(heading, icon, description):
    nodes = list(screen().iter("node"))
    labels = [n.get("text") for n in nodes]
    assert all(s in labels for s in (heading, "−15s", "+30s")), labels
    buttons = [(n.get("text"), n.get("content-desc")) for n in nodes
               if n.get("content-desc") in ("Pause", "Play", "Play or pause")]
    assert buttons == [(icon, description)], buttons
    print(heading, description, flush=True)


def commands():
    pid = shell("pidof " + sample)
    lines = shell(f"logcat -d --pid={pid} -s DashboardFixture:I")
    return re.findall(r"DashboardFixture: (key=\d+|previous|next)", lines)


start(3)
options()
tap("Phone / Zlink")
tap("15 seconds")
tap("30 seconds")
try:
    expect("NOW PLAYING", "Ⅱ", "Pause")
    shell("input tap 760 429; sleep .4")
    expect("PAUSED · EST.", "▶", "Play")
    report()  # Metadata changed, playback state still stuck on PLAYING.
    expect("PAUSED · EST.", "▶", "Play")
    shell("am start -W -a android.settings.SETTINGS >/dev/null; input keyevent 3; sleep 1")
    expect("PAUSED · EST.", "▶", "Play")
    report(2)
    expect("PAUSED", "▶", "Play")
    shell("input tap 760 429; sleep .5")
    expect("NOW PLAYING · EST.", "Ⅱ", "Pause")
    report(3)
    expect("NOW PLAYING", "Ⅱ", "Pause")
    report(2)  # An external pause without a dashboard tap.
    expect("PAUSED", "▶", "Play")
    shell("input tap 603 429; sleep .4; input tap 909 429; sleep .6")
    assert commands() == ["key=127", "key=126", "previous", "next"], commands()
    shell("input swipe 760 429 760 429 800; sleep 1")
    assert commands()[-1] == "key=85", commands()
    # A different token for the same package retains labels but loses the estimate.
    start(0)
    expect("PHONE", "▶Ⅱ", "Play or pause")
    shell("input tap 760 429; sleep 1")
    expect("PAUSED · EST.", "▶", "Play")
    assert commands() == ["key=85"], commands()
    report(3)
    expect("NOW PLAYING", "Ⅱ", "Pause")
    print("Phone mode, missing metadata, stale state, external changes and key counts passed")
finally:
    options()
    tap("Automatic")
    shell("am force-stop " + sample)
