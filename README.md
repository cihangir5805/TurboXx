# TurboX

TurboX is a native Android performance helper built with Kotlin and Jetpack Compose.

## Version 0.5.1
- Device, memory, battery temperature, thermal and display refresh-rate information
- Shizuku connection and permission status, distinguishing ADB UID from root UID
- Android sustained-performance request when supported by the device
- Best-effort read-only CPU/GPU frequency telemetry
- Manual FPS comparison; no fabricated in-game FPS values
- User-started floating overlay showing display refresh rate separately from unavailable game FPS

## Compatibility
Minimum Android 8.0 (API 26), target SDK 35. Device-specific features are detected and unavailable readings are shown as unavailable.

## Safety and limitations
TurboX does not write arbitrary kernel values, disable thermal protections, or promise FPS gains. Android does not expose a universal third-party game FPS API. Shizuku currently checks connection and permission state; it does not execute privileged tuning commands.

## Build
Open the repository root in Android Studio with Android SDK 35 installed. GitHub Actions builds a debug APK artifact on pushes to the Android app and workflow files.
