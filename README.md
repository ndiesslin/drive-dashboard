# Drive Dashboard

![Drive Dashboard emulator preview](docs/rc9/dashboard.png)

A landscape Android 9 home launcher built with Java, Android views and a canvas dial. Four shortcuts, navigation notification text, playback controls, trip counters and optional weather share one monochrome screen. There are no third-party app libraries, analytics or ads.

See [installation and rollback](Install-and-test.txt) before replacing the factory Home app. This project targets Android 9 aftermarket head units. Android Auto projection and Android Automotive OS are outside its scope.

## RC9

The Apps grid accepts one open request at a time. It closes when Home pauses and refreshes its icons, labels and background together if the display mode changes. Home refreshes playback once when it resumes. Cached dock labels are checked after an 800 ms delay on launch, and a theme switch alone skips routine verification. New pins and taps still trigger immediate checks.

Classic Bluetooth now closes the socket directly if setup fails or is cancelled. Initial trip migration avoids a second save when the day changes. See the [RC8 and RC9 comparison](docs/rc9/performance.md) for startup, warm returns and memory after opening Apps.

## RC8

The launcher remembers four dock titles locally, tagged with the pinned component, locale and app update time. A worker validates them with Android after the layout is built. Only a changed tile needs to be redrawn. Opening a pin still checks the app's availability. Cached labels are excluded from exported settings.

RC8 skips the opening transition for the launcher window and leaves global animation settings unchanged. Foreground subscriptions start once the dashboard has usable window dimensions. Trip objects are initialized on first use. See the [Android 9 performance comparison](docs/rc8/performance.md) for startup, memory and display checks.

## RC7

The dashboard now listens for changes to media sessions, navigation, volume, brightness and Android night mode while visible. A fallback check runs every 15 seconds, or every 30 seconds in low memory mode. GPS fixes immediately update the speed display. The trip panel has its own update timer. See the [API 28 comparison](docs/rc7/performance.md).

Weather accepts a recent fix within 2 km, while speed and trip calculations still require a fix within 60 meters. Weather responses are capped at 64 KiB. Aggregate trip counters migrate from the main preferences to a separate local file with double precision. Periodic saves move from 15 to 30 seconds to reduce writes. An abrupt power loss can lose recent changes.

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

Run `bash tests/trips_emulator.sh` to check migration and the number of saves. With default pins and the fixture installed, `python3 tests/drawer_emulator.py` tests rapid taps, theme changes and leaving the grid. This test changes Android night mode temporarily and resets the launcher to manual dark mode. The [performance notes](docs/rc9/performance.md) describe the order of the benchmarks.

## Data handling

* Android location permission powers the speed and trip views. Aggregate distance, elapsed and stopped time and peak speed are kept locally. The app does not store a route. Explicit background recording runs as a foreground service with an ongoing notification.
* Weather is off until enabled. A request to [Open-Meteo](https://open-meteo.com/) includes GPS coordinates rounded to 0.1 degrees. Results are cached locally. Attribution and units are in the installation guide.
* The optional notification listener has broad OS access. It reads active session metadata and navigation-category notifications locally. No message bodies, locations, app names or track titles go in diagnostic reports.
* Backups include pinned component identifiers, units, layout, theme, schedule, clock format and low-memory preference. They never grant permissions or automatically enable tracking, weather or startup. Store the backup where other people cannot read it.

## RC3 tachometer
The dial center swipes left to engine RPM and right to speed. The Bluetooth LE client scans only on request and uses the selected adapter, with no background connection. It tries characteristic pairs under FFF0, FFE0 and Nordic UART services and requires ELM-compatible ASCII responses with a prompt. It configures the adapter for automatic protocol selection and requests only current engine RPM (service 01, PID 0C). No diagnostic codes are cleared. Do not assume a specific BLE device is compatible based only on its name.

The parser tests cover fragmented replies, headers, zero, unsupported PID and malformed data. Swipe and fallback states were tested on an API 28 emulator with no BLE radio. A test-only build injected a split 41 0C 26 48 reply for the [RPM preview](docs/rc3/rpm-preview.png). The release contains no test input. Physical adapter testing is pending.

## RC4 suggested pins
[Fresh Android 9 emulator dock](docs/rc4/rc4-dock.png) with simulated media, GPS and navigation. The image has no radio, so the fourth shortcut opens Settings. Existing pins survive upgrades. Hold a tile to customize it, or use Settings → Preferences → Restore suggested pins to scan again and replace all four. No apps are installed or made system defaults. RC3 and earlier cleared pins by deleting the preference, so formerly cleared slots can be filled once on upgrade.

## RC5 volume test
Wheel steps and the two volume buttons default to AudioManager.adjustVolume(direction, 0). This intentionally omits FLAG_SHOW_UI. The Android 9 emulator logged commands without consistently changing levels when that flag was set. The other two modes are under Settings → Preferences → Volume control. Mute and the readout still use the media stream. The emulator test fixture plays silent PCM and checks Android's reported media index after each gesture. No amplifier hardware is simulated.

## RC6

* Swipe across the center to switch between road speed and RPM. The dashboard uses the selected adapter while in the foreground. Select GPS only to limit OBD polling to the RPM page. No adapter is selected by default. An existing BLE selection carries over. Trips and weather remain GPS-based.
* Supported transports include paired Classic Bluetooth SPP (VP11), BLE with the RC3 characteristic layouts, and a private IPv4 TCP socket on Wi-Fi. Adapters must implement the ELM327 text protocol. Requests are limited to adapter configuration and service 01 PIDs 0C and 0D. The speed readout switches to GPS if the adapter is unavailable, a reply is invalid or a sample reaches two seconds old. GPS expires after five seconds. A real zero remains zero.
* Use Display mode → Headlights to compare Android night mode and system brightness with the lights off and on. The brightness fallback uses hysteresis. It cannot detect proprietary dimming hidden from Android.
* Hold a media arrow to select per-player controls. Phone / Zlink sends discrete Play and Pause keys and keeps the original skip commands with user-specified labels. The launcher cannot read the iPhone settings or guarantee that the bridge forwards keys. Weather shows permission, GPS and connection guidance.
* Tests include a simulated player that ignores transport pause, fragmented ELM messages, zero speed, address checks and dimmer thresholds. For setup and remaining hardware checks see [Install and test](Install-and-test.txt).

### Android 9 emulator checks
[Light](docs/rc6/day6.png) · [Dark](docs/rc6/dark6.png) · [RPM](docs/rc6/rpm6.png) · [GPS fallback](docs/rc6/fallback6.png)

The signed APK ran on an API 28 AVD with 2 GB of RAM. A local ELM simulator over the emulator Wi-Fi connection supplied 80 km/h and 2,450 rpm. Missing speed data switched the dial to simulated GPS at 62 mph. Media and navigation came from the test app. Android night mode and brightness changes were simulated separately. This does not establish compatibility with any specific head unit, adapter, or phone bridge.
