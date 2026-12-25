# TurboX
Native Android gaming utility built with Kotlin and Jetpack Compose.

## Version 0.6.1
- Neon black dashboard with purple and red accents
- Five tabs: Home, Games, RAM, Monitoring and Settings
- Launchable-app library with locally saved favourites
- Live best-effort CPU/GPU, memory, battery, thermal and display telemetry
- Android sustained-performance request when supported
- Shizuku status and user-started floating overlay
- Reserved ad placement; no live ad network is active

## Compatibility
Minimum Android 8.0 (API 26), target SDK 35, Java/Kotlin 17.

## Limitations
- FPS remains unavailable unless Android exposes real game frame statistics; display Hz is separate.
- CPU/GPU readings are read-only and may be unavailable on some devices.
- Games tab lists launchable apps; it does not falsely classify every app as a game.
- RAM remains under Android's memory manager; no arbitrary force-stop behavior.
- Sustained performance mode does not guarantee higher FPS.
- Ad placement is a placeholder; no ad SDK or publisher ID is included.

## Build
Open in Android Studio with Android SDK 35, or use GitHub Actions.