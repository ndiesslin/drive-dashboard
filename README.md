# Drive Dashboard

![Drive Dashboard emulator preview](docs/rc1/rc.png)

A landscape Android 9 home launcher built with Java, Android views and a canvas dial. Four shortcuts, navigation notification text, playback controls, trip counters and optional weather share one monochrome screen. There are no third-party app libraries, analytics or ads.

See [installation and rollback](Install-and-test.txt) before replacing the factory Home app. This project targets Android 9 aftermarket head units. Android Auto projection and Android Automotive OS are outside its scope.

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

The script runs tests, builds Dashboard.apk and verifies its signature against API 28. You must keep the same signer for in-place updates. A new key cannot update an APK signed with another key. The original signing material is excluded from Git. No developer credentials are needed to run the installed app.

## Tests

Run `bash test.sh` with JDK 17 for local trip, schedule and navigation rules. For the optional integration test use a disposable Android 9 Google APIs emulator, ARM64, 160 dpi, landscape 1024 × 600, 2048 MB RAM, 2 cores, with no existing preferences. Set ANDROID_SERIAL to its emulator ID. With the build environment above and platform-tools on PATH run `bash tests/emulator.sh`. This intentionally changes the emulator's Home and GPS settings, grants location and notification access, and installs a test-only sample app. Discard the test emulator afterward. The sample sends a navigation notification and a silent media session and is never packaged with the launcher.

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
