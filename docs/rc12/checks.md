# RC12 playback verification

| Simulated phone bridge awaiting confirmation | Podcast player after confirmation |
|---|---|
| ![Estimated pause](estimated.png) | ![Confirmed pause](paused.png) |

The Play triangle is the next action in both screenshots. EST. marks an estimate based on a dashboard command. The test app supplied the sample titles. Actual Zlink metadata and forwarded keys depend on the head unit and phone.

## Android 9 tests

The signed RC12 APK ran on an Android 9 Google APIs ARM64 emulator with 2,048 MB of RAM, two virtual CPUs and a 1024 × 600 screen at 160 dpi. The emulator logged a Google Play services crash during startup. No launcher crash appeared in the crash buffer.

* Installed over RC11 with the same certificate, first-install time, location grant and previously selected Phone / Zlink mode with 15- and 30-second labels. The installed APK matched the distributed file byte for byte.
* Ran `bash test.sh` for playback estimates, stale reports, quick successive requests, session reset, GPS, display mode, navigation and skip rules.
* Ran `bash tests/emulator.sh` in Automatic mode. Navigation, podcast pause fallback and seeks to 45 and 75 seconds passed. The media volume moved from 6 to 5, 6, 12 and 6 with minus, plus and opposite wheel movements.
* Ran `python3 tests/phone_emulator.py` using the test app's silent media session. It accepted keys without publishing new state. An estimated pause survived a metadata change and a return from Settings. Later playback updates cleared the estimate. An external pause updated the icon without a dashboard tap. The test checked media key codes, previous/next actions, a long press, token replacement and a tap with unknown state.
* With the test player stopped and no active session, selected Phone / Zlink and labels of 10 and 45 seconds. The combined button changed to Pause and then Play on two taps, with EST. visible. This check covered UI behavior only.

The estimate is kept in memory. The dashboard cannot confirm a key that the bridge silently ignores. Use the [parked test guide](../../Install-and-test.txt) to check actual Apple Podcasts playback and phone controls.

## Package

RC12 is version code 21. The signed package is 41,330 bytes, the same size as RC11. No permissions were added.

SHA-256 is `875bf234698a0c09112ea7203366e3b19307f9cbff2b763257476d599e287c93`.

## APK size comparison

Drive Dashboard RC12 was **second smallest among these six Android car launchers** by APK file size. Car Lite was 2,683 bytes smaller. The next larger APK, Kesh Car, was about 9.1 times the size of RC12.

| Launcher and version | APK filename | Bytes |
|---|---|---:|
| [Car Lite 3.2](https://github.com/madhav669/car-lite/releases/tag/v3.2) | CarLite.apk | 38,647 |
| **[Drive Dashboard 1.0 RC12](#package)** | **Drive-Dashboard-1.0-rc12.apk** | **41,330** |
| [Kesh Car 1.2.0](https://github.com/Kesh-2k/kesh-car-launcher/releases/tag/v1.2.0) | kesh-car-1.2.0.apk | 376,802 |
| [CarDash 4.21](https://github.com/ox1d3x3/cardash/releases/tag/v4.21) | CarDash-v4.21.apk | 747,729 |
| [Dashline 0.3.3](https://github.com/metehankaygsz/dashline/releases/tag/v0.3.3) | dashline-v0.3.3.apk | 1,323,203 |
| [LiteDash 1.15.24](https://github.com/IrvingGuerra/litedash/releases/tag/v1.15.24) | litedash-1.15.24.apk | 2,832,677 |

Checked December 31, 2026. We measured the signed Drive Dashboard APK directly and used GitHub's release asset byte counts for five other projects that provide standalone APKs. The table identifies the specific versions and files so the comparison can be repeated. One decimal KB is 1,000 bytes.

The launchers offer different features. This sample measures download size only. Installed storage, RAM, battery use and launch time require separate tests. The [RC10 and RC11 benchmark](../rc11/performance.md) covers earlier Drive Dashboard builds on a 2 GB emulator.

## GPS checks for RC12

The signed RC12 build passed `python3 tests/gps_emulator.py` on Android 9 with 2 GB of RAM. It displayed movement and zero, recovered after GPS was disabled and re-enabled, and kept an optional GPS session active while another app was open. Stopping the session left foreground speed working.

On the same disposable emulator we also revoked location access, tapped the dial and granted access again. Speed returned after a new fix. We repeated the check after screen sleep and wake, and after a cold start with the GPS provider disabled and then enabled.

A separate test fixture supplied an accurate position with no speed, a zero speed, a moving speed and a reading with 90 m accuracy. RC12 showed **Waiting for GPS** for the position without speed. A valid zero displayed **0 GPS**. Once the last valid speed expired, a 90 m reading left the dash in place. A fresh, accurate moving speed restored the dial. The fixture is separate from the distributed app.

RC12 uses the head unit’s Android GPS provider. The five-second limit applies to the age of each reading. The app continues listening while the dashboard is active. These checks exercise software behavior only. Satellite reception, time to first fix and vehicle ignition sleep require a physical head unit.
