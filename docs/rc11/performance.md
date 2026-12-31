# RC11 on Android 9 with 2 GB of RAM

> Archived test report. Features and test commands refer to this release. See the [current dashboard](../../README.md) and [version history](../README.md).

![RC11 with simulated speed, navigation and podcast playback](dashboard.png)

RC11 saves 12,481 bytes (23.2%) on the signed APK. The two builds were close in memory use and the time to a populated screen. The launch median fell by 11.5 ms, with overlapping individual timings.

| Measurement | RC10 | RC11 |
|---|---:|---:|
| Signed APK | 53,811 bytes | 41,330 bytes |
| Android launch median, 18 starts after settling | 114.5 ms | 103 ms |
| Populated dashboard median, 9 starts | 418 ms | 409 ms |
| Steady dashboard median PSS | 21.30 MiB | 21.11 MiB |
| Private dirty memory | 15.47 MiB | 15.82 MiB |
| Mapped APK pages within PSS | 1.32 MiB | 1.07 MiB |
| Main-thread CPU time per 20 seconds | 3.98 ms | 4.66 ms |
| Whole-process CPU ticks per 20 seconds | 1 | 2 |

The small PSS reduction coincided with higher private dirty memory. Main-thread CPU time increased by 0.68 ms per 20 seconds at the median. With only three windows per build, neither difference establishes a consistent change in runtime resource use.

## Test conditions

Both signed releases ran on the same disposable Android 9 Google APIs ARM64 emulator with 2,048 MB of RAM, two virtual CPUs, SwiftShader, 1024 × 600 pixels at 160 dpi and the same four pins. A first emulator reset before it could complete the comparison. We discarded that run. On the replacement emulator, Google Play services crashed during boot before the launcher's first installation.

Run the RC11 test scripts with each signed build as Dashboard.apk. Start with RC10 and its suggested Maps, Play Music, Phone and Settings tiles. Install RC11 as an update, keeping the same user data. The [raw measurements](readings.json) include hashes, every timed start and all memory samples.

1. Run `bash tests/emulator.sh` to configure the emulator and exercise the launcher.
2. Run `python3 tests/benchmark.py`. The first nine measured starts took place soon after emulator setup. RC10 ranged from 361 to 1,719 ms during heavy boot activity, compared with 78 to 126 ms for RC11 later. Those initial groups are recorded separately for both builds. The subsequent three 20-second windows used simulated GPS, a podcast and navigation. Background GPS was off. Memory is proportional set size (PSS) from dumpsys meminfo. The main thread's CPU time comes from schedstat. Whole-process CPU ticks have coarse resolution.
3. Run `python3 tests/visible_start.py` with playback stopped. The host measures time from launching Home in a stopped process to the first matching screen capture of the dial area, navigation, playback controls and dock. This includes ADB and screen transfer time.
4. Run `python3 tests/benchmark.py --launch-only` twice. Pool these two later groups for the Android launch median. Each group uses ART speed compilation, a force stop before each launch, one warm-up and nine measured launches. Android's TotalTime ends earlier than the screen capture measurement.

These are small samples in a fixed order. The figures do not measure ignition-to-ready time or establish the impact on a physical head unit.

## Release checks

* RC11 (version code 20) installed over RC10 (19). The signing certificate, first-install time, four pinned labels and location grant matched. The installed APK was identical to the distributed file. The package contains v2 and v3 signatures and no v1 files.
* The Java suites passed. The emulator displayed a navigation instruction and a silent player. Podcast pause fallback and skips to 45 and 75 seconds passed. Android's media level went from 6 to 5, 6, 12 and 6 with minus, plus and two opposite wheel movements on RC11.
* `python3 tests/gps_emulator.py` checked motion, zero, center swipes, signal loss, recovery and the startup picker. Background GPS started only on request, kept a GPS subscription with Android Settings in front, and showed the updated speed on returning Home. Stopping the session left foreground speed working.
* The drawer passed rapid taps, day/night/day changes, interruption and warm returns. A clean install displayed four empty slots. The dock test pinned Maps, replaced it with Clock, launched it, cleared the slot and pinned Maps again across process restarts.

The emulator used synthetic GPS, Android Settings as the foreground app and a silent local media player. Actual Zlink forwarding, the head unit's installer, amplifier and headlight signal still need a parked test. The 12-hour GPS cutoff was not timed.

SHA-256 for Drive-Dashboard-1.0-rc11.apk is `048fab1278980d7de88fba1eb9a13757ae7cde607f17474ffe518fe506a4b9a0`.
