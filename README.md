# Drive Dashboard

![Drive Dashboard emulator preview](docs/rc10/dashboard.png)

A landscape Android 9 home launcher built with Java, Android views and a canvas dial. GPS speed, a volume ring, four shortcuts, navigation notifications, playback controls and trip counters share one monochrome screen. There are no third-party app libraries, analytics or ads.

See [installation and rollback](Install-and-test.txt) before replacing the factory Home app. This project targets Android 9 aftermarket head units. Android Auto projection and Android Automotive OS are outside its scope.

## RC10

The dial uses GPS only. The clock occupies the space above the dial. OBD-II connections, the RPM page and weather have been removed. The launcher clears its old adapter and forecast preferences on upgrade. Pins, trip totals and Android pairing settings are preserved. The Wi-Fi and Bluetooth shortcuts still open system settings.

The 16 in-app vector icons share one level-list resource. The launcher icon stays separate. See [RC10 verification](docs/rc10/checks.md) for the size comparison and emulator checks.

## RC9

The Apps grid accepts one open request at a time. It closes when Home pauses and refreshes its icons, labels and background together if the display mode changes. Home refreshes playback once when it resumes. Cached dock labels are checked after an 800 ms delay on launch, and a theme switch alone skips routine verification. New pins and taps still trigger immediate checks.

Initial trip migration avoids a second save when the day changes. See the [RC8 and RC9 comparison](docs/rc9/performance.md) for startup, warm returns and memory after opening Apps.

## RC8

The launcher remembers four dock titles locally, tagged with the pinned component, locale and app update time. A worker validates them with Android after the layout is built. Only a changed tile needs to be redrawn. Opening a pin still checks the app's availability. Cached labels are excluded from exported settings.

RC8 skips the opening transition for the launcher window and leaves global animation settings unchanged. Foreground subscriptions start once the dashboard has usable window dimensions. Trip objects are initialized on first use. See the [Android 9 performance comparison](docs/rc8/performance.md) for startup, memory and display checks.

## RC7

The dashboard now listens for changes to media sessions, navigation, volume, brightness and Android night mode while visible. A fallback check runs every 15 seconds, or every 30 seconds in low memory mode. GPS fixes immediately update the speed display. The trip panel has its own update timer. See the [API 28 comparison](docs/rc7/performance.md).

Speed and trip calculations require a GPS fix accurate to within 60 meters and no older than five seconds. Aggregate trip counters migrate from the main preferences to a separate local file with double precision. Periodic saves move from 15 to 30 seconds to reduce writes. An abrupt power loss can lose recent changes.

## Build

Install JDK 17, Android SDK Platform 28, Build Tools 35.0.1, Bash and zip. Set JAVA_HOME and ANDROID_HOME. Use a local, single-key keystore with matching key and store passwords. Keep the signing key outside the checkout. Create it once for local builds if needed.

```bash
export KEYSTORE=/absolute/path/outside/repo/dashboard.p12
"$JAVA_HOME/bin/keytool" -genkeypair -alias drive -keystore "$KEYSTORE" -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Local Dashboard"
read -rs -p "Keystore password " STOREPASS
export STOREPASS
bash build.sh
unset STOREPASS
```

The script runs tests, generates resource IDs, optimizes with R8 and the manifest keep rules in keep.pro, builds Dashboard.apk and verifies its signature against API 28. You must keep the same signer for in-place updates. A new key cannot update an APK signed with another key. The original signing material is excluded from Git. No developer credentials are needed to run the installed app.

Keep build/mapping.txt alongside the corresponding APK for crash reports. It is overwritten on the next optimized build. Use `SHRINK=0 bash build.sh` to compare a D8 release build. The test player is always built with D8.

## Tests

Run `bash test.sh` with JDK 17 for local trip, schedule and navigation rules. For the optional integration test use a disposable Android 9 Google APIs emulator, ARM64, 160 dpi, landscape 1024 × 600, 2048 MB RAM, 2 cores, with no existing preferences. Set ANDROID_SERIAL to its emulator ID. With the build environment above and platform-tools on PATH run `bash tests/emulator.sh`. This intentionally changes the emulator's Home and GPS settings, grants location and notification access, and installs a test-only sample app. Discard the test emulator afterward. The sample sends a navigation notification and a silent media session and is never packaged with the launcher.

Run `python3 tests/gps_emulator.py` after the integration test for GPS loss, recovery, swipes, permissions and menu checks. Run `bash tests/trips_emulator.sh` to check migration and the number of saves. With default pins and the fixture installed, `python3 tests/drawer_emulator.py` tests rapid taps, theme changes and leaving the grid. This test changes Android night mode temporarily and resets the launcher to manual dark mode. The [performance notes](docs/rc9/performance.md) describe the order of the benchmarks.

## Data handling

* Android location permission powers the speed and trip views. Aggregate distance, elapsed and stopped time and peak speed are kept locally. The app does not store a route. Explicit background recording runs as a foreground service with an ongoing notification.
* The launcher requests no internet, network status or Bluetooth permissions. Navigation and media apps may require their own connections.
* The optional notification listener has broad OS access. It reads active session metadata and navigation-category notifications locally. No message bodies, locations, app names or track titles go in diagnostic reports.
* Backups include pinned component identifiers, units, layout, theme, schedule, clock format and low-memory preference. They never grant permissions or automatically enable tracking or startup. Store the backup where other people cannot read it.

## RC4 suggested pins
[Fresh Android 9 emulator dock](docs/rc4/rc4-dock.png) with simulated media, GPS and navigation. The image has no radio, so the fourth shortcut opens Settings. Existing pins survive upgrades. Hold a tile to customize it, or use Settings → Preferences → Restore suggested pins to scan again and replace all four. No apps are installed or made system defaults. RC3 and earlier cleared pins by deleting the preference, so formerly cleared slots can be filled once on upgrade.

## RC5 volume test
Wheel steps and the two volume buttons default to AudioManager.adjustVolume(direction, 0). This intentionally omits FLAG_SHOW_UI. The Android 9 emulator logged commands without consistently changing levels when that flag was set. The other two modes are under Settings → Preferences → Volume control. Mute and the readout still use the media stream. The emulator test fixture plays silent PCM and checks Android's reported media index after each gesture. No amplifier hardware is simulated.

## Display and media controls

* Use Display mode → Headlights to compare Android night mode and system brightness with the lights off and on. The brightness fallback uses hysteresis. It cannot detect proprietary dimming hidden from Android.
* Hold a media arrow to select per-player controls. Phone / Zlink sends discrete Play and Pause keys and keeps the original skip commands with user-specified labels. The launcher cannot read the iPhone settings or guarantee that the bridge forwards keys.
* See [Install and test](Install-and-test.txt) for setup and remaining hardware checks.
