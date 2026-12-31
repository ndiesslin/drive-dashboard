# Drive Dashboard

![Drive Dashboard emulator preview](docs/rc11/dashboard.png)

A landscape Android 9 home launcher built with Java, Android views and a canvas dial. GPS speed, a volume ring, four shortcuts, navigation notifications and playback controls share one monochrome screen. There are no third-party app libraries, analytics or ads.

See [installation and rollback](Install-and-test.txt) before replacing the factory Home app. This project targets Android 9 aftermarket head units. Android Auto projection and Android Automotive OS are outside its scope.

## RC12

Phone / Zlink has one play/pause button. The icon shows the next action. A combined icon means the state is unknown. When a key has been sent and playback is unconfirmed, the status includes EST. A player update can confirm or correct the estimate. A new media session starts with its own state. Hold either skip button to select Phone / Zlink and set the two labels.

See [RC12 verification](docs/rc12/checks.md) for screenshots and Android 9 tests.

## Earlier releases

### RC11

GPS speed remains at the center of the volume dial. Settings → Preferences → Background GPS keeps GPS active during an optional session while another app, such as Zlink, is in front. Home can use a recent, accurate speed fix on return. This does not supply GPS to the other app. Stop from Preferences or the ongoing notification.

The trip computer, trip recording, automatic dock suggestions, diagnostics, settings export/import and volume mode picker are retired. Existing pins stay in place. On a fresh install, tap any of the four empty slots to choose an app. Hold a tile to change or clear it. The wheel and +/- buttons use `AudioManager.adjustVolume(direction, 0)`. The readout and mute button still use the media stream.

See the [RC10 and RC11 comparison](docs/rc11/performance.md) for emulator checks and measurements.

### RC10

The dial uses GPS only. The clock occupies the space above the dial. OBD-II connections, the RPM page and weather have been removed. The launcher clears its old adapter and forecast preferences on upgrade. Pins, trip totals and Android pairing settings are preserved. The Wi-Fi and Bluetooth shortcuts still open system settings.

The 16 in-app vector icons share one level-list resource. The launcher icon stays separate. See [RC10 verification](docs/rc10/checks.md) for the size comparison and emulator checks.

### RC9

The Apps grid accepts one open request at a time. It closes when Home pauses and refreshes its icons, labels and background together if the display mode changes. Home refreshes playback once when it resumes. Cached dock labels are checked after an 800 ms delay on launch, and a theme switch alone skips routine verification. New pins and taps still trigger immediate checks.

Initial trip migration avoids a second save when the day changes. See the [RC8 and RC9 comparison](docs/rc9/performance.md) for startup, warm returns and memory after opening Apps.

### RC8

The launcher remembers four dock titles locally, tagged with the pinned component, locale and app update time. A worker validates them with Android after the layout is built. Only a changed tile needs to be redrawn. Opening a pin still checks the app's availability. Cached labels are excluded from exported settings.

RC8 skips the opening transition for the launcher window and leaves global animation settings unchanged. Foreground subscriptions start once the dashboard has usable window dimensions. Trip objects are initialized on first use. See the [Android 9 performance comparison](docs/rc8/performance.md) for startup, memory and display checks.

### RC7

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

The script runs tests, generates resource IDs, optimizes with R8 and the manifest keep rules in keep.pro, compresses the DEX at level 9, signs Dashboard.apk with v1 disabled and verifies its signature against API 28. You must keep the same signer for in-place updates. A new key cannot update an APK signed with another key. The original signing material is excluded from Git. No developer credentials are needed to run the installed app.

Keep build/mapping.txt alongside the corresponding APK for crash reports. It is overwritten on the next optimized build. Use `SHRINK=0 bash build.sh` to compare a D8 release build. The test player is always built with D8.

## Tests

Run `bash test.sh` with JDK 17 for GPS, playback, schedule and navigation rules. For the optional integration test use a disposable Android 9 Google APIs emulator, ARM64, 160 dpi, landscape 1024 × 600, 2048 MB RAM, 2 cores, with no existing preferences. Set ANDROID_SERIAL to its emulator ID. With the build environment above and platform-tools on PATH run `bash tests/emulator.sh`. This intentionally changes the emulator's Home and GPS settings, grants location and notification access, and installs a test-only sample app. Discard the test emulator afterward. The sample sends a navigation notification and a silent media session and is never packaged with the launcher.

Run `python3 tests/phone_emulator.py` after the integration test to simulate a bridge with missing or late status updates. Run `python3 tests/gps_emulator.py` for speed, signal loss and recovery, the Settings menu and a background GPS session. Run `python3 tests/dock_emulator.py` on a fresh install or with Maps in the first slot. Run `python3 tests/drawer_emulator.py` for rapid taps, live theme changes and leaving the grid. This test changes Android night mode temporarily and resets the launcher to manual dark mode.

## Data handling

* Location permission powers the speed dial. Android GPS fixes must be at most five seconds old with reported accuracy within 60 meters. The launcher saves no speeds, trip totals or routes. RC10 trip totals are left untouched and unused on upgrade.
* Background GPS is off by default. An explicit session uses a foreground service with a notification and a 12-hour timeout. It stops if the provider is disabled. A process restart or reboot ends the session.
* The launcher requests no internet, network status or Bluetooth permissions. Navigation and media apps may require their own connections.
* The optional notification listener has broad OS access. It reads active session metadata and navigation-category notifications locally.

## Display and media controls

* Use Display mode → Headlights to compare Android night mode and system brightness with the lights off and on. The brightness fallback uses hysteresis. It cannot detect proprietary dimming hidden from Android.
* Hold a media arrow to select per-player controls. Phone / Zlink uses separate media key codes for Play and Pause once the button has a state. With unknown state, or on a long press, it sends a single toggle. The original skip commands use your chosen labels. The launcher cannot read the iPhone settings or guarantee that the bridge forwards keys.
* See [Install and test](Install-and-test.txt) for setup and remaining hardware checks.
