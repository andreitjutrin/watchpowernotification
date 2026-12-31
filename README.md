# Watch Power Notification

A Wear OS app (Kotlin + Jetpack Compose) for the Galaxy Watch 8 Classic.

- Checks the battery every 30 minutes with WorkManager.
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
