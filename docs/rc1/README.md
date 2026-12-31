# 1.0 RC1 verification

> Archived test report. Features and test commands refer to this release. See the [current dashboard](../../README.md) and [version history](../README.md).

![1024 × 600](rc.png)
![800 × 480](compact.png)

These are Android screenshots. The emulator supplied the location and speed. Weather came from Open-Meteo at the synthetic coordinates. A separate test app supplied a navigation notification, title, artist and a silent Android media session. The test APK is not a dependency of the launcher.

## Environment and observations

* Google APIs ARM64 Android 9 (API 28), 2 cores, 2048 MiB configured RAM, 160 dpi.
* Checked updates from the existing 0.2 signing key through the development builds. Tested four pinned applications, display settings, diagnostics export and JSON backup/restore. Storage and file-picker access used Android's system dialogs.
* Verified the Home gesture, display sleep/wake and a reboot with Calculator selected as the startup app. Android activity logs showed Home starting before Calculator, approximately five seconds apart.
* During development, tested foreground service notification, background counting across app switches, stopping, and volume via drag. The emulator media stream changed from level 5 to 9 and back. A real amplifier was not present.
* On the 0.9 build, 29 recorded app-switch cycles followed by one repeated cycle returned to Home. The host log file timed out on the initial attempt to save the last cycle. Six total PSS readings were 25,571, 25,699, 26,174, 26,307, 26,455 and 27,275 KiB. This short run cannot exclude a slow leak.
* RC1 passes the host test suite and the Home, media and route smoke test. Its foreground PSS sample was 25,948 KiB. Resizing between the two resolutions above without a launcher restart preserved the dock and volume layout.
* The emulator is not a physical head unit. Real navigation apps, Bluetooth sources, vendor-specific audio paths, camera switching and ignition behavior require a parked hardware check. Follow [the checklist](../../Install-and-test.txt).

![Day mode](rc-light.png)
![Current trip](rc-trip.png)
