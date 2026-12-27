#!/bin/bash
# Run only on a disposable Android 9 AVD with 1024x600 landscape and density 160.
set -eu
cd "$(dirname "$0")/.."
case "${ANDROID_SERIAL:-}" in emulator-[0-9]*) ;; *) echo "Set ANDROID_SERIAL to the test emulator."; exit 1;; esac
[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ]
[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 28 ]
adb shell wm size | grep '1024x600'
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
adb shell uiautomator dump /sdcard/dashboard-test.xml
adb shell cat /sdcard/dashboard-test.xml | grep -q 'Westbound'
adb shell cat /sdcard/dashboard-test.xml | grep -q 'Lake Ave'
adb shell input tap 760 428
sleep 2
adb shell uiautomator dump /sdcard/dashboard-test.xml
adb shell cat /sdcard/dashboard-test.xml | grep -q 'PAUSED'
adb shell input tap 760 428
adb shell dumpsys meminfo local.drive.dashboard | grep 'TOTAL:'
echo "Home, media and route checks passed."
