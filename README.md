# Watch Power Notification

A Wear OS app (Kotlin + Jetpack Compose) for the Galaxy Watch 8 Classic.

- Checks the battery with WorkManager on an adaptive schedule. Each check schedules the next from the distance to the next threshold, assuming a worst-case drain of 12%/h, within 15 minutes to 4 hours: about 4 hours when the battery is full and 15 minutes just above a threshold. In a simulated full discharge at a typical 2.5%/h, that's about half the wake-ups of a fixed 30-minute timer (39 vs 76), and alerts that land closer to 30/20/10%. The worst-case drain assumption is deliberately conservative, so a sudden GPS workout can't make the app sleep past a threshold.
- Notifies and vibrates **once each** at 30%, 20% and 10%. The vibration at 10% is stronger.
- Alerts reset when the watch starts charging.
- One screen shows the current battery % and an on/off toggle.

## Design

[`docs/design.drawio`](docs/design.drawio) has three pages. Open it at https://app.diagrams.net or in the draw.io desktop app.

1. **Architecture**: the components and how they interact
2. **Alert logic**: a flowchart of the worker
3. **Screen**: a mockup of the single watch screen

## Build & install

Requires JDK 17 and the Android SDK (platform 36, build-tools 36).

```sh
./gradlew assembleDebug
adb connect <watch-ip>:<port>   # Watch: Settings > Developer options > Wireless debugging
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
