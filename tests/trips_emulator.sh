#!/bin/bash
# Run the trip persistence code against counting preferences on Android without touching app data.
set -eu
cd "$(dirname "$0")/.."
case "${ANDROID_SERIAL:-}" in emulator-[0-9]*) ;; *) exit 1;; esac
[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ]
[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 28 ]
export PATH="$JAVA_HOME/bin:$PATH"
J="$ANDROID_HOME/platforms/android-28/android.jar"
D=$(mktemp -d)
remote=/data/local/tmp/drive-trips-$$.jar
trap 'rm -rf -- "$D"; adb shell rm -f "$remote"' EXIT
mkdir "$D/classes"
javac --release 8 -classpath "$J" -d "$D/classes" src/{Trips,Trip,FixPolicy}.java tests/android/TripsMigration.java
jar cf "$D/code.jar" -C "$D/classes" .
"$ANDROID_HOME/build-tools/35.0.1/d8" --min-api 28 --lib "$J" --output "$D/test.jar" "$D/code.jar"
adb push "$D/test.jar" "$remote"
adb shell "CLASSPATH=$remote app_process / local.drive.dashboard.TripsMigration"
