# Drive Dashboard

[![RC12 prerelease](docs/rc12/badges/release.svg)](https://github.com/ndiesslin/drive-dashboard/releases/tag/v1.0-rc12)
![Android 9+](docs/rc12/badges/android.svg)
![APK 41.33 KB](docs/rc12/badges/apk.svg)
[![Tested on 2 GB RAM](docs/rc12/badges/memory.svg)](docs/rc12/checks.md)
[![Java](docs/rc12/badges/language.svg)](docs/DEVELOPMENT.md)
[![MIT license](docs/rc12/badges/license.svg)](LICENSE)

Drive Dashboard is a minimalist Android car launcher built for **2 GB head units**. A large GPS speedometer sits inside a volume ring. Your next turn, music or podcast controls, and four favorite apps share one monochrome screen.

At **41.33 KB**, Drive Dashboard is one of the lightest Android car launchers in our [six-app APK size comparison](docs/rc12/checks.md#apk-size-comparison). No ads, analytics or third-party app libraries.

**[Download the signed RC12 APK](https://github.com/ndiesslin/drive-dashboard/releases/download/v1.0-rc12/Drive-Dashboard-1.0-rc12.apk)** · [SHA-256](https://github.com/ndiesslin/drive-dashboard/releases/download/v1.0-rc12/RC12-SHA256.txt) · [Install or update](Install-and-test.txt) · [Release notes](https://github.com/ndiesslin/drive-dashboard/releases/tag/v1.0-rc12)

![Dark dashboard with a GPS speedometer, navigation, music and four pinned apps](docs/rc12/dashboard.png)

## Screenshots

| Light mode | Quick settings |
|---|---|
| [![Light dashboard with navigation and music](docs/rc12/light.png)](docs/rc12/light.png) | [![Display, GPS and audio shortcuts](docs/rc12/quick-settings.png)](docs/rc12/quick-settings.png) |
| **Apps** | **Podcast controls** |
| [![Four-column app drawer](docs/rc12/apps.png)](docs/rc12/apps.png) | [![A paused podcast with 15-second back and 30-second forward controls](docs/rc12/podcast.png)](docs/rc12/podcast.png) |

*Captured in RC12 on a 1024 × 600 Android 9 emulator with 2 GB RAM. Speed, directions and playback are simulated. The four dock shortcuts were pinned manually.*

## Get started

Drive Dashboard is a landscape Home app for aftermarket Android head units. RC12 requires Android 9 (API 28) or later. We tested Android 9. It can control media exposed by a phone bridge such as Zlink. The head unit still needs its own projection software.

1. While parked, follow the [installation and rollback guide](Install-and-test.txt). If you already use RC11, install the signed RC12 update over it to keep your pins and settings.
2. Tap **Pin** to choose an app. Hold a shortcut to change it or clear the slot. **Apps** opens the full grid.
3. Tap the speed dial to enable location. [Troubleshoot a missing speed reading.](#gps-troubleshooting) In **Settings → Media & route**, optionally grant notification access for media and turn information.
4. Check the factory camera, audio, steering-wheel controls and ignition behavior before making Drive Dashboard the default Home app.

## On the dashboard

| Control | What it does |
|---|---|
| Speed dial | Shows GPS speed in mph or km/h. A dash means a recent, usable reading is unavailable. |
| Ring and − / + | Drag or tap to change Android's active volume. Tap **VOL** to mute or restore media. |
| Navigation | Shows directions shared by a navigation app. Tap to open the active route or your chosen navigation app. |
| Playback | Tap the center button to play or pause. Hold an arrow to choose player controls and skip labels. |
| Top **Settings** | Opens quick settings. Swiping down from the top bar does the same thing. A pinned Android **Settings** app in the dock opens system settings. |

### Podcasts through Zlink

RC12 replaces the two fixed phone controls with one button. **Ⅱ** pauses, **▶** plays and **▶Ⅱ** sends a toggle when the state is unknown. **EST.** means the launcher is estimating playback from your last tap. A player update can confirm or correct it. If the phone changes playback without sending an update, the icon can get out of sync.

Hold either arrow, choose **Phone / Zlink** and match the labels to your phone. The phone determines the actual skip times. Episode titles depend on what the bridge shares. [See estimated and confirmed playback side by side.](docs/rc12/checks.md)

### Display and GPS

In **Settings → Preferences → Display mode**, choose light, dark, a schedule, Android night mode or headlight calibration. Calibration uses changes Android exposes in night mode or brightness. If neither changes, use a schedule.

**Settings → Preferences → Background GPS** keeps the receiver active for an optional session while another app is open. This lets the dial use a fresh fix when you return. The launcher does not record trips or send location to Zlink.

## What runs on the head unit

The app uses Java, Android views and a canvas dial, with no third-party app libraries, ads or analytics. It requests no internet, network status or Bluetooth permissions. Other apps may use their own connections.

- **Location** powers the speedometer. The launcher saves no speed history or routes.
- **Audio settings** allow volume changes. Android's active stream can differ from the factory amplifier.
- **Foreground service** supports optional background GPS with an ongoing notification. Stop it in Preferences or from the notification.
- **Notification access** is optional and broad. The launcher reads media sessions and navigation notifications locally. The dock works without this access or location.

The size comparison measures the APK file only. For earlier measurements of memory and startup on a 2 GB emulator, see the [RC10 and RC11 benchmark](docs/rc11/performance.md).

## GPS troubleshooting

Park outdoors with a clear view of the sky and keep the dashboard visible. The dial uses the head unit’s own Android GPS provider. A route visible in Zlink alone does not establish that this provider has a fix.

| Dial | What to check |
|---|---|
| **Enable GPS** | Tap the speed dial and grant location access to Drive Dashboard. |
| **Waiting for GPS** | Tap the dial to check Android Location settings. A position alone may lack speed. RC12 needs a speed reading no older than five seconds with reported accuracy within 60 meters. |
| **0** with **GPS** | Android has supplied a valid stationary reading. |

If the dial keeps waiting, check satellite reception in the head unit’s GPS status screen, if available. Background GPS is optional. Use the vehicle’s instruments for driving.

## Project

[Build and test](docs/DEVELOPMENT.md) · [RC12 verification](docs/rc12/checks.md) · [Release history](docs/README.md) · [MIT license](LICENSE)
