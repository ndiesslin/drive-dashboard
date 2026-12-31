# RC8 startup and memory checks

> Archived test report. Features and test commands refer to this release. See the [current dashboard](../../README.md) and [version history](../README.md).

RC7 used more memory overall in the earlier comparison with RC6. Most of the measurable difference in that comparison’s second pass appeared in private clean pages. That test did not isolate a single RC7 change. The faster build also varied by pass, so the 6.5 ms difference in launch medians was inconclusive.

Both versions loaded app labels from the pinned apps during startup. RC8 keeps only the four names, component and locale keys, and update timestamps. On subsequent starts, a worker checks availability and update times and reloads labels only when needed. The launcher still verifies availability on tap. The cache stays on the unit and is not included in settings exports.

## Median results

| Measurement | RC7 | RC8 |
|---|---:|---:|
| Steady dashboard PSS (MiB) | 33.5 | 21.1 |
| Mapped APK pages within PSS (MiB) | 12.2 | 1.0 |
| Private dirty memory (MiB) | 16.7 | 15.8 |
| Android launch time (ms) | 141.5 | 121.5 |
| Observed populated dashboard (ms) | 740.0 | 446.0 |
| Main-thread CPU per 20 s (ms) | 10.2 | 6.2 |

The two Android timing series contain 18 launches per release. The separate visual series contains nine launches per release, with normal emulator transition settings. The intermediate RC8 build left the original animation intact and recorded a median of 743 ms in the visual test. Skipping the launcher’s incoming animation reduced this to 446 ms, versus 740 ms on RC7. The slowest RC8 visual trial still took 814 ms. The test measures the initial transition into Home. Device boot and phone reconnection are outside the measurement.

We ran the full RC7 benchmark first, then the intermediate build. We repeated the launch trials in reverse order. We tested the final RC8 build after the animation experiment. Results use only the signed RC7 and final RC8 builds. Host load, cached files and the order of tests could affect the size of the difference. The visual check includes screenshot overhead and is deliberately reported apart from Android's launch time.

## Isolating the dock cost

A temporary control build used the same RC8 code but always called Android to load the label of each installed dock app. With the same default pins, three restarts per build and no test player active, median memory after two seconds was 27.9 MiB with forced reloads versus 18.9 MiB with the cache. Mapped APK pages accounted for 9.47 MiB and 0.95 MiB respectively. That result identifies a substantial startup cost shared by RC6 and RC7. It does not explain the entire historical difference between them.

## Setup

One Android 9 ARM64 Google APIs emulator had 2 GB of RAM, two virtual CPUs, software graphics and a 1024 × 600 display at 160 dpi. The same four suggested pins were present across tests. Weather and OBD were off during benchmarks. Absolute results depend on the apps installed, Android's handling of shared pages and the host load.

* Run `bash tests/emulator.sh` on the disposable emulator described in the project README. Run `python3 tests/benchmark.py` with the test player installed and normal preferences. One warm-up precedes nine timed force-stop launches after ART speed compilation. Android Activity Manager reports TotalTime. `--launch-only` repeats startup without the CPU windows.
* During the full benchmark, simulated GPS, podcast metadata and a navigation notification remain active. Android dumpsys meminfo provides three PSS samples at the ends of 20-second windows. PSS counts private pages and apportions shared pages. This short steady workload does not establish a peak memory limit.
* Run `python3 tests/visible_start.py` separately. This uses Settings as the starting activity and closes the test player so delayed notification rebinding does not control the measurement. It samples four screen regions until the dial, navigation area, controls and dock match the settled dashboard. There is one warm-up and nine timed launches. Times include the host command, Android transitions and screenshot transfer. They are upper bounds for the observed display time and do not measure touch latency.
* Run `python3 tests/dock_emulator.py` on the same disposable image with default pins. The test changes the first pin to Clock, restarts the launcher, opens Clock, clears the pin, restarts and restores Maps. An additional test with a temporary app verified relabeling on package update, removal and automatic restoration after reinstall.

See the [raw readings](readings.json), [Android startup metrics](https://developer.android.com/topic/performance/issues/launch-time) and [Android memory reporting](https://developer.android.com/tools/dumpsys#meminfo).

## Release verification

The final signed APK passed the Android 9 home, route, pause, timed skip, volume button and ring checks. The loopback ELM test also passed for RPM, speed, zero speed, fallback to GPS and recovery. The dock edit and package lifecycle checks used the intermediate build before the entry animation change. The Android 9 install was byte-compared with the distributed APK. In-car Bluetooth and phone projection remain hardware checks.
