# RC10 release checks

> Archived test report. Features and test commands refer to this release. See the [current dashboard](../../README.md) and [version history](../README.md).

![RC10 with simulated GPS, navigation and podcast inputs](dashboard.png)

| Build | APK bytes |
|---|---:|
| RC9 | 75,381 |
| RC10 test build with separate icons | 63,025 |
| RC10 with bundled icons | 53,811 |

The signed release is 21,570 bytes smaller than RC9 (28.6%). The intermediate comparison used a disposable test certificate. APK alignment and signing data also change when the number of files changes. These figures measure package size only.

## Android 9 verification

The release ran on a disposable Android 9 Google APIs ARM64 emulator with 2,048 MB RAM, two virtual CPUs and a 1024 × 600 screen at 160 dpi.

* RC10 (version code 19) installed over RC9 with the same signing certificate and first-install time. The metric unit selection, dock labels and GPS permission survived. The installed APK matched the release file byte for byte.
* The APK requests fine location, audio settings and foreground service permissions. The Bluetooth and network permissions are gone. Old preference names remain in the cleanup code so the launcher can discard saved adapter details and cached forecasts on upgrade.
* The four local Java suites and the Android trip persistence checks passed. The GPS test exercised movement, both center swipe directions, a valid zero, disabling the GPS provider, recovery, the startup app picker and trip panel.
* The signed build passed the route, playback, podcast pause, timed skip, volume and dock checks. The Android media volume moved from 6 to 5, 6, 12 and 6 after minus, plus, clockwise and counterclockwise gestures.
* A temporary Android test compared all 16 bundled vectors with their previous individual resources. Black and white rendering at 24, 32, 37, 48, 56 and 96 pixels gave 192 matching pairs. The drawer also passed rapid taps, theme changes, interruption and warm returns to Home.

The emulator tests use synthetic GPS and a local test player. Physical headlight signals, the head unit's audio routing and Zlink forwarding still need hardware verification. See the [installation guide](../../Install-and-test.txt).

SHA-256 for the distributed APK is `e0f46a480aa04f3365bacf6666e744a20a25a77d995f24877f1bfe3e9c045a8a`.
