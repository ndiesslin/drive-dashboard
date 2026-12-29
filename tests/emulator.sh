#!/bin/bash
# Run only on a disposable Android 9 AVD with 1024x600 landscape and density 160.
set -eu
cd "$(dirname "$0")/.."
case "${ANDROID_SERIAL:-}" in emulator-[0-9]*) ;; *) echo "Set ANDROID_SERIAL to the test emulator."; exit 1;; esac
[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ]
[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 28 ]
adb shell wm size | grep '1024x600'
# UIAutomator can return success with no root while a window is changing.
dump_dashboard() {
  for attempt in 1 2 3; do
    if adb shell 'file=/sdcard/dashboard-test.xml; : > "$file"; uiautomator dump "$file" && grep -q "</hierarchy>" "$file"'; then
      return 0
    fi
    sleep .5
  done
  return 1
}

DIR=$(mktemp -d)
trap 'rm -rf -- "$DIR"' EXIT
cp -R tests/fixture "$DIR/sample"
# Reuse the packaging steps without shipping mock inputs in the launcher.
sed '/^bash test.sh/d' build.sh >"$DIR/sample/build.sh"
bash "$DIR/sample/build.sh"
adb install --no-streaming -r Dashboard.apk
adb install --no-streaming -r "$DIR/sample/Dashboard.apk"
adb shell pm grant local.drive.dashboard android.permission.ACCESS_FINE_LOCATION
adb shell settings put secure location_mode 1
adb shell cmd notification allow_listener local.drive.dashboard/.Listener
adb shell cmd package set-home-activity local.drive.dashboard/.Home
adb shell input keyevent 82
adb shell am start -W -n local.sample.drive/.Sample
adb shell input keyevent 3
adb emu geo fix -122.1 37.4 30 8 27.7
sleep 4
adb shell dumpsys window | grep 'mCurrentFocus.*local.drive.dashboard'
dump_dashboard
adb shell cat /sdcard/dashboard-test.xml | grep -q 'Westbound'
adb shell cat /sdcard/dashboard-test.xml | grep -q 'Lake Ave'
adb shell input tap 760 428
sleep 2
dump_dashboard
adb shell cat /sdcard/dashboard-test.xml | grep -q 'PAUSED'
adb shell input tap 760 428
adb shell dumpsys meminfo local.drive.dashboard | grep 'TOTAL:'
echo "Home, media and route checks passed."

# Run only on this disposable AVD with the silent test player active.
media_level() {
  adb shell media volume --stream 3 --get | awk '/volume is/{print $4}'
}
initial=$(media_level)
trap 'adb shell media volume --stream 3 --set "$initial" >/dev/null; adb shell am force-stop local.sample.drive; rm -rf -- "$DIR"' EXIT
adb shell media volume --stream 3 --set 6
sleep 1
adb shell input tap 141 437
sleep 1
minus=$(media_level)
adb shell input tap 372 437
sleep 1
plus=$(media_level)
adb shell input swipe 91 251 211 106 480
sleep 1
cw=$(media_level)
adb shell input swipe 211 106 91 251 480
sleep 1
ccw=$(media_level)
echo "Media volume: 6, minus $minus, plus $plus, clockwise $cw, counterclockwise $ccw"
[ "$minus" -eq 5 ] && [ "$plus" -eq 6 ] && [ "$cw" -gt 6 ] && [ "$ccw" -lt "$cw" ] || exit 1

# This player ignores transport.pause() and only responds to the pause key.
adb shell am force-stop local.sample.drive
adb shell am start -W -n local.sample.drive/.Sample --ez podcast true
adb shell input keyevent 3
sleep 2
adb shell input tap 760 428
sleep 2
dump_dashboard
for label in PAUSED '−15s' '+30s'; do
    adb shell cat /sdcard/dashboard-test.xml | grep -q "$label"
done
adb shell input tap 602 433
sleep 1
adb shell input tap 900 433
sleep 1
pid=$(adb shell pidof local.sample.drive | tr -d '\r')
seeks=$(adb logcat -d --pid="$pid" -s DashboardFixture:I | grep 'seek=' | tail -2)
echo "$seeks"
echo "$seeks" | head -1 | grep -q 'seek=45000'
echo "$seeks" | tail -1 | grep -q 'seek=75000'
echo "Dedicated pause fallback and podcast skips passed."
