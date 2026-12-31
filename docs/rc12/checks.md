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
