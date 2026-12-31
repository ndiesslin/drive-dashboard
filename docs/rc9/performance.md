# RC9 on Android 9 with 2 GB of RAM

> Archived test report. Features and test commands refer to this release. See the [current dashboard](../../README.md) and [version history](../README.md).

RC9 addresses drawer and theme reliability. Both builds stayed near 21 MiB on the dashboard. Android launch times were close, and returning from another app depended on which app was in front.

## Median measurements

| Measurement | RC8 | RC9 |
|---|---:|---:|
| Android launch time, 18 starts | 107 ms | 105.5 ms |
| Populated dashboard, 9 starts | 392 ms | 369 ms |
| Home from Maps, 5 returns | 1,400 ms | 1,162 ms |
| Home from Play Music, 5 returns | 796 ms | 837 ms |
| Steady dashboard PSS | 21.67 MiB | 21.25 MiB |
| Private dirty memory | 15.93 MiB | 15.82 MiB |
| Mapped APK pages within PSS | 1.16 MiB | 1.02 MiB |
| Main-thread CPU per 20 seconds | 7.60 ms | 9.16 ms |
| Process CPU ticks per 20 seconds | 2 | 3 |

The 23 ms difference in observed dashboard time was smaller than the variation between trials. RC9 had two observations above 750 ms, including the slowest at 812 ms. The best Home return improvement was 238 ms from Maps. Play Music took 41 ms longer. These tests measure returning from the apps' initial screens, without an active route or song.

The main thread used an extra 1.56 ms per 20 seconds at the median. The three RC9 readings ranged from 4.62 to 13.76 ms and the three RC8 readings from 4.89 to 8.55 ms. That sample is too small to establish a consistent change in CPU demand. Both signed APKs were 75,381 bytes.

## Apps drawer

Each point below is one process memory snapshot in MiB. The drawer test starts from a fresh process without the player, so its starting memory can differ from the steady workload above.

| Stage | RC8 | RC9 |
|---|---:|---:|
| Before opening Apps | 20.20 | 20.45 |
| First open | 47.14 | 53.73 |
| After closing once | 26.02 | 27.15 |
| After five cycles | 28.88 | 31.35 |
| After ten cycles | 29.76 | 34.62 |
| After switching to Maps and Play Music and returning Home | 25.14 | 25.78 |

The first open loads labels for installed apps. Mapped APK pages accounted for 23.72 MiB on RC8 and 30.06 MiB on RC9 during that first open, explaining most of the difference at that point. After app switching, these pages accounted for about 1 MiB on each build with the original launcher process still running.

### Second drawer run

After both builds had opened the same apps, we stopped Maps and Play Music. We repeated the drawer test in reverse order on the same disposable emulator, reinstalling and speed-compiling each build, then running `python3 tests/return_drawer.py --drawer-only`. We added a final sample ten seconds after the tenth close.

| PSS in MiB | RC8 | RC9 |
|---|---:|---:|
| Before opening Apps | 19.09 | 18.97 |
| First open | 46.12 | 44.06 |
| After closing once | 25.57 | 25.48 |
| After five cycles | 28.79 | 30.21 |
| After ten cycles | 31.96 | 33.31 |
| Ten seconds later | 31.26 | 31.38 |

The first-open difference reversed. Immediately after ten closes, RC9 still used more memory in both runs. The gap fell to about 0.1 MiB after the additional wait in the second run. Both processes remained above their starting levels. These short tests cannot determine long-term retention or establish a leak. For a head unit with limited memory, the dock is still the lighter way to open frequently used apps.

## Reproducing the comparison

One fresh Android 9 Google APIs ARM64 emulator used 2,048 MB RAM, two virtual CPUs, SwiftShader and a 1024 × 600 landscape screen at 160 dpi. A Google Play services crash appeared in the emulator log during boot before either launcher was installed. The crash buffer showed no dashboard crash. The four default pins were Maps, Play Music, Phone and Settings. Weather and OBD were off. We ran the signed RC8 first, stopped Maps and Play Music, then updated the same installation to signed RC9. The launcher's first-install time stayed the same. Both releases used the same signing certificate, and the installed RC9 APK matched the distributed file byte for byte.

With the emulator setup in the [README](../../README.md), use each release as Dashboard.apk with the RC9 test scripts. Run in this order for each build.

1. Run `bash tests/emulator.sh` to install, configure and test Home, playback, podcast skips, navigation, volume buttons and the ring using the test player.
2. Run `python3 tests/benchmark.py` for startup and steady dashboard samples. Android reports TotalTime after a force stop with ART speed compilation and one warm-up. The three 20-second CPU and PSS windows use simulated GPS, a podcast and a navigation notification. Main-thread time comes from schedstat. Process ticks include other threads and have coarse resolution.
3. Run `python3 tests/visible_start.py` for nine timed launches from Settings after a warm-up. The player is stopped. A host timer measures the launch command through the first captured screen matching four dashboard regions.
4. Run `python3 tests/return_drawer.py` for the ten drawer cycles and the Home key checks. The launcher restarts once at the beginning. After one warm-up per app, five measured returns alternate between Maps and Play Music. The test checks foreground packages and verifies the launcher PID. It opens the apps without starting navigation, signing in or streaming. The timed interval starts with the Home key command and ends on a matching dashboard capture.
5. Run `python3 tests/benchmark.py --launch-only` for the second nine-launch series. Pool both launch series before calculating the median.

Screen observations include Android transitions, ADB latency and image transfer. They measure neither ignition-to-ready time nor touch response. The small sample counts, fixed build order, host load, shared pages and work in other apps limit comparisons. Memory is proportional set size (PSS) from dumpsys meminfo. Mapped APK pages are included in the totals. See the [raw readings and APK hashes](readings.json).

## Verification

* All six local test suites passed. The Android trip persistence test counted one save on fresh install and migration, preserved the current trip, reset the daily count on rollover and confirmed no extra save on a same-day reload.
* The signed APK passed the Home, route, media pause, podcast seek and volume checks. Starting at Android media level 6, minus, plus, clockwise and counterclockwise produced 5, 6, 12 and 6.
* The drawer test exercised rapid taps, a day/night/day switch with the grid open and leaving the grid for Settings. Screen samples confirmed contrast for icons and labels in the first row. Home resumed with the correct background after Android night mode changed in Settings. The dock test replaced, opened, cleared and restored the first pin across restarts.
* A loopback Wi-Fi ELM simulator exercised RPM, moving and stopped speeds, GPS fallback and OBD recovery. A separate local test used socket doubles to exercise Classic Bluetooth cancellation, failure and closure. Neither test connects to a real vehicle.

The remaining hardware checks include the actual Bluetooth adapter, headlights or brightness signal, Zlink transport controls and the factory amplifier, camera and steering wheel integration. See the [parked test guide](../../Install-and-test.txt).
