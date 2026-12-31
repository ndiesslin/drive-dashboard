# Drive Dashboard

**One of the lightest Android car launchers in our [six-app APK size comparison](docs/rc12/checks.md#apk-size-comparison).** The signed 1.0 RC12 download is **41.33 KB** (41,330 bytes).

Drive Dashboard puts a GPS speedometer inside a volume dial. The other half of the screen shows the next turn and the current track or podcast. Four shortcuts stay within reach along the bottom.

[Install or update](Install-and-test.txt) · [RC12 test results](docs/rc12/checks.md) · [Build and test](docs/DEVELOPMENT.md) · [Release history](docs/README.md)

![RC12 in dark mode with GPS speed, a navigation prompt, a paused podcast and four unassigned shortcuts](docs/rc12/paused.png)

*Android 9 emulator with 2 GB RAM and a 1024 × 600 display. The test player supplied the route and podcast. The speed is simulated.*

## Get started

Drive Dashboard is a landscape Home app for aftermarket Android head units. RC12 targets Android 9 (API 28). It can control media exposed by a phone bridge such as Zlink. The head unit still needs its own projection software.

1. While parked, follow the [installation and rollback guide](Install-and-test.txt). If you already use RC11, install the signed RC12 update over it to keep your pins and settings.
2. Tap **Pin** to choose an app. Hold a shortcut to change it or clear the slot. **Apps** opens the full grid.
3. Tap the speed dial to enable location. In **Settings → Media & route**, optionally grant notification access for media and turn information.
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
