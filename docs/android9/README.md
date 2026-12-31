# Drive Dashboard 0.1 emulator check

> Archived test report. Features and test commands refer to this release. See the [current dashboard](../../README.md) and [version history](../README.md).

Google APIs Android 9 ARM64, API 28, 2 cores, 2048 MB RAM, 1024 × 600 at 160 dpi. Installed the signed test APK with adb and started local.drive.dashboard/.Home as an activity. Default Home replacement was not tested.

![Dashboard](dashboard.png)

The [reference](mockup.png) renders at 1024 × 746. The APK uses a shallower dock, rectangular volume controls and larger bordered panels. No media session or route was connected. Weather was off. The emulator GPS provider reported 27.7 m/s, displayed as 62 mph. The plus button changed the media level from 5 to 6. Two adb dumpsys meminfo samples showed 18,768 and 26,306 KiB total PSS. These are snapshots, not peak memory measurements.

[First launch](first.png) · [Trip](trip.png) · [Settings](settings.png) · [Light settings](daysettings.png) · [Day mode](day.png)
