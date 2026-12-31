# Building and testing Drive Dashboard

[Project overview](../README.md) · [RC12 verification](rc12/checks.md) · [Version history](README.md)

## Build a signed APK

Use JDK 17, Android SDK Platform 28, Android Build Tools 35.0.1, Bash and zip. Set `JAVA_HOME` and `ANDROID_HOME` and run the commands below from the repository root in Bash.

For a new local build, create a single-key keystore outside the checkout. Use the same password for the key and store. Skip key creation when you already have a key. Android requires the original signer for an in-place update. Keep the keystore and its password private.

```bash
export KEYSTORE=/absolute/path/outside/repo/dashboard.p12
"$JAVA_HOME/bin/keytool" -genkeypair -alias drive -keystore "$KEYSTORE" \
  -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Local Dashboard"
```

Set `KEYSTORE` to the file you intend to use. Run build and emulator tests in the same shell, then unset the password.

```bash
read -rs -p "Keystore password " STOREPASS
export STOREPASS
bash build.sh
```

[build.sh](../build.sh) runs the Java tests, compiles resources with aapt2 and optimizes Java bytecode with R8 and [keep.pro](../keep.pro). It compresses the DEX at level 9, aligns the APK, signs with v1 disabled and verifies the signature for API 28. The output is `Dashboard.apk`. Keep `build/mapping.txt` with each optimized APK for crash reports. A later build overwrites it.

Use `SHRINK=0 bash build.sh` for a D8 comparison build. The separate test player always uses D8. The distributed RC12 APK has a version-specific filename and its own [size and SHA-256](rc12/checks.md#package). A local build can differ.

## Verify a build

Run `bash test.sh` with JDK 17 for GPS, schedule, navigation and playback rules. The Android tests require a **disposable emulator**. They change Home, GPS, permissions, volume and display settings. They also install a silent media player that posts a sample navigation notification. This fixture is excluded from the dashboard APK.

Use the Android 9 Google APIs ARM64 image with 2,048 MB RAM, two CPUs, 1024 × 600 landscape and 160 dpi. Start with fresh preferences. Set `ANDROID_SERIAL` to the emulator shown by `adb devices`. The Python checks use Python 3 and the standard library.

```bash
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
adb devices
export ANDROID_SERIAL=emulator-5554  # Replace with the disposable AVD's ID.
bash tests/emulator.sh
python3 tests/phone_emulator.py
python3 tests/gps_emulator.py
python3 tests/dock_emulator.py
python3 tests/drawer_emulator.py
unset STOREPASS
```

| Test | Coverage |
|---|---|
| [Emulator](../tests/emulator.sh) | Installs Home and the fixture, grants permissions, checks navigation, volume, podcast fallback and timed seeks. Start in Automatic playback mode. |
| [Phone bridge](../tests/phone_emulator.py) | Simulates frozen or absent playback state, metadata refreshes and phone commands. Checks the icon, accessible label and media key count. |
| [GPS](../tests/gps_emulator.py) | Exercises speed, loss of signal, recovery and the optional GPS service across app switches. |
| [Dock](../tests/dock_emulator.py) | Starts with four empty slots or Maps first. Tests pinning, replacing, launching and clearing across restarts. |
| [Drawer](../tests/drawer_emulator.py) | Tests rapid taps, live theme changes and returns to Home. Restores Android night mode and sets the launcher to manual dark. |

Discard the test device when finished. Check hardware-specific behavior using the [parked test guide](../Install-and-test.txt).

## Performance measurements

After the emulator integration test, run `python3 tests/benchmark.py` for process launches, PSS and CPU samples. Add `--launch-only` to skip the CPU windows. Before running `python3 tests/visible_start.py` or `python3 tests/return_drawer.py`, pin Maps first and Play Music second on the test image. Fresh RC12 installs leave all four slots empty.

For comparison runs, keep the same pins, emulator settings and build order records. Separate Android launch timing from the time to a populated screen. The [RC11 report](rc11/performance.md) documents the sampling method and limitations.
