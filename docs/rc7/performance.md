# Drive Dashboard RC7 performance checks

> Archived test report. Features and test commands refer to this release. See the [current dashboard](../../README.md) and [version history](../README.md).

Both signed releases were tested on one disposable Android 9 Google APIs ARM64 emulator with 2,048 MB RAM, two virtual CPUs, 1024 × 600 at 160 dpi and software graphics. Each pass tested RC6 first, then installed RC7 over it. All readings are from the replacement emulator. An earlier run was discarded after an emulator storage error.

## Median results

| Measure | RC6 | RC7 |
|---|---:|---:|
| Signed APK in bytes | 83,640 | 75,381 |
| Uncompressed DEX in bytes | 127,440 | 100,748 |
| Launch time in ms | 122.00 | 128.50 |
| Main thread CPU time per 20 seconds in ms | 21.09 | 5.40 |
| Process CPU ticks per 20 seconds | 2.50 | 1.50 |
| Total PSS in MiB | 31.25 | 35.27 |
| Private dirty pages in MiB, second pass | 15.80 | 16.11 |
| Private clean pages in MiB, second pass | 10.65 | 13.17 |
| APK mappings PSS in MiB, second pass | 12.29 | 14.30 |

RC7 used about 74% less main-thread CPU time during this steady workload. The reduction was about 16 ms spread over 20 seconds, so it does not imply a similar improvement in perceived responsiveness. RC7 used 4.02 MiB more total PSS across the pooled samples. On the second pass most of the difference was in private clean pages, with a smaller increase in private dirty pages. Launch times overlapped and the faster build varied by pass. There is no demonstrated startup improvement.

Launch times are Android Activity Manager TotalTime after force-stopping the launcher with the sample player in front. Each pass included a warm-up and nine timed launches per build. The launcher was precompiled in speed mode. This measures the time to the first frame with existing preferences. Vehicle ignition, Android boot and first-run setup are outside the measurement.

For each build and pass the dashboard then stayed visible with a fixed simulated GPS speed, a route notification and a silent podcast session. Weather and OBD polling were disabled. The script collected three 20-second windows per pass, six per build. Main thread CPU time is the change in Linux schedstat runtime. The separate process tick count includes other threads and has coarse resolution. PSS is Android's estimate of resident memory including each process’s share of shared pages. The second pass broke out private pages and APK mappings from the same memory reports. APK mappings may include system resources and are part of PSS.

See [measurements](readings.json) for individual runs. These are short emulator samples, sensitive to host scheduling, page sharing and the order of tests. They cannot predict the performance of a particular head unit.

## Reproduce

1. Build the signed APK and run `bash tests/emulator.sh` on a disposable Android 9 AVD as described in the README.
2. Run `python3 tests/benchmark.py` with the same ANDROID_SERIAL and the fixture still installed. Keep the emulator untouched until it exits. Repeat after updating the launcher.
3. For the OBD check, use the stock emulator Wi-Fi connection, a fresh adapter selection and no app using local port 35000. Run `python3 tests/obd_emulator.py /tmp/drive-obd-check` with a new output directory. The script serves simulated ELM replies on host loopback, switches the dial, compares screen regions and saves screenshots. No test code or simulated input ships in the APK.

## Installation and functional checks

The signed RC7 update retained RC6 pins and continued an existing trip. Both builds passed navigation, play/pause, timed podcast skips and the active-stream volume checks. The media index moved from 6 to 5 to 6 to 12 and back to 6. RC7 displayed a real weather response for the emulator’s simulated location and switched themes after brightness calibration.

The loopback adapter test passed on the installed release. The dial showed 2,450 RPM and 50 mph from a simulated 80 km/h OBD response. It displayed 0 mph at rest, switched to a simulated 62 mph GPS reading after NO DATA, then returned to 50 mph when OBD speed resumed. Pixel comparisons verified that the fallback and recovered dial matched their reference states.

[Light mode](light.png) · [Dark mode](dark.png) · [RPM](rpm.png)

Physical Bluetooth, Zlink playback and the vehicle’s lighting signal still require testing on the actual head unit.
