# Watch Power Notification

A Wear OS app (Kotlin + Jetpack Compose) for the Galaxy Watch 8 Classic.

- Checks the battery with WorkManager on an adaptive schedule. Each check schedules the next from the distance to the next threshold, assuming a worst-case drain of 12%/h, within 15 minutes to 4 hours: about 4 hours when the battery is full and 15 minutes just above a threshold. In a simulated full discharge at a typical 2.5%/h, that's about half the wake-ups of a fixed 30-minute timer (39 vs 76), and alerts that land closer to 30/20/10%. The worst-case drain assumption is deliberately conservative, so a sudden GPS workout can't make the app sleep past a threshold.
- Alerts **once each** at 30%, 20% and 10%. An alert turns the screen on and shows a full-screen page (amber, or red at 10%) with a **Dismiss** button. It stays until dismissed: swipe and back are disabled, and plugging in the charger also dismisses it.
- While an alert is shown, the watch buzzes at full strength every ~4.5 seconds: 2 long buzzes at 30% and 20%, 3 at 10%. The buzzing stops after 10 minutes, but the alert page stays until dismissed.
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
# Required so the alert screen can open from the background (Android 15+ blocks it otherwise):
adb shell appops set com.andreitjutrin.powernotification SYSTEM_ALERT_WINDOW allow
adb shell appops set com.andreitjutrin.powernotification USE_FULL_SCREEN_INTENT allow
```
