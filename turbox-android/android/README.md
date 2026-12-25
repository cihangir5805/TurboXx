# TurboX Android

Native Android Studio project. Open the repository root in Android Studio and allow Gradle sync.

## Current version: 0.5.0
- Compose dashboard: memory, battery temperature, thermal status, refresh rate and SoC model
- Shizuku binder/permission status, distinguishing root UID 0 from ADB UID 2000
- Checks whether the device supports sustained performance mode before offering the toggle
- Best-effort read-only CPU/GPU frequency telemetry from common exposed sysfs paths
- Manual before/after FPS comparison
- Optional floating overlay, started by the user, showing display refresh rate and an explicitly unavailable game-FPS field; updates every 2.5 seconds and can be dragged or tapped to close

## Limitations
- Android does not expose a universal third-party game FPS API. The overlay never presents display Hz as game FPS; the FPS field remains unavailable where the system does not expose frame statistics.
- CPU/GPU tuning or overclocking requires verified vendor-specific supported controls and is not implemented.

The overlay requires the user to grant "Display over other apps" permission in Android settings. It runs as a foreground service only after the user starts it. No arbitrary kernel writes and no disabling thermal protection. Shizuku currently handles connection/permission state only. Sustained mode is a consistency hint, not a peak-FPS boost guarantee.

Minimum Android: 8.0 (API 26). Target SDK: 35.
