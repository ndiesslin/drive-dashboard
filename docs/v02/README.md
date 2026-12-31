# Android 9 visual check, version 0.2

> Archived test report. Features and test commands refer to this release. See the [current dashboard](../../README.md) and [version history](../README.md).

![Emulator capture](v02.png)

Google APIs ARM64 API 28, 1024 × 600, 160 dpi, 2048 MB, two cores. Installed 0.1 on a fresh emulator and pinned Maps, Play Music, Phone and Files. Updated in place with the same signing key. All four pins survived. One foreground PSS sample was 25,389 KiB.

The emulator reported 27.7 m/s. A separate test app provided a navigation-category notification and active media session with simulated metadata and play/pause callbacks. The test app is excluded from the release. Weather was disabled. Provider-specific notifications, third-party playback and head-unit hardware remain unverified.

[Reference](../android9/mockup.png) · [Previous version](../android9/dashboard.png) · [Day](v02-day.png) · [Trip](v02-trip.png) · [Settings](v02-settings.png) · [Paused](v02-pause.png)
