# TurboX

TurboX is a native Kotlin + Jetpack Compose Android performance-helper application designed for broad compatibility across Android 8.0+ (API 26–35), with priority tuning and verification for **Omix O1 Icon (Android 15)**.

## Version 0.6.1 (`gemini-turbox`)
- **Redesigned Commercial Gaming UI**: Deep black & charcoal surfaces, vivid neon purple and neon red accents, subtle cyan highlights, custom geometric TurboX vector emblem, and 5-tab navigation (**Home**, **Games**, **RAM**, **Monitor**, **Settings**).
- **Automatic Hardware & Capability Detection**: Detects brand/model, Android version/SDK, SoC, CPU core count/ABI, GPU vendor/renderer via EGL/GLES20, display refresh rate modes (`DisplayManager`), and hardware telemetry availability. Unsupported metrics and missing permissions are clearly surfaced instead of faked.
- **Universal Game Mode (All Games)**: Automatically discovers installed games (`CATEGORY_GAME` / `FLAG_IS_GAME`) and lets users add any installed app. Supports per-game profiles (`Standart`, `Performans`, `Pil Tasarrufu`), optional pre-launch background RAM cleanup, sustained performance hint, and `cmd game mode` CLI integration on Android 12+ when Shizuku or Root is available.
- **RAM & Background App Manager**: Live `ActivityManager.MemoryInfo` + optional ZRAM/swap stats, optional `UsageStatsManager` ordering, safe `killBackgroundProcesses` cleanup, optional Shizuku/Root `am force-stop`, and direct App Settings shortcuts.
- **Live CPU / GPU & Thermal Telemetry**: Per-core CPU frequency/governor probing, multi-vendor GPU sysfs probing (Adreno, Mali, MediaTek GED/gpufreq, PowerVR), battery temperature, Android thermal status (API 29+), and thermal headroom (API 30+).
- **Honest FPS Measurement**: Uses real `SurfaceFlinger --latency` and `dumpsys gfxinfo framestats` via Shizuku (`ITurboXPrivilegedService` AIDL UserService) or verified Root when available. When unavailable, never fakes FPS and never labels display refresh rate (Hz) as game FPS; keeps the manual before/after FPS comparison tool.
- **Draggable Floating Game Monitor**: Modern neon HUD overlay (`FpsOverlayService`) with collapse/expand and explicit close controls, Android 13–15 `POST_NOTIFICATIONS` + `FOREGROUND_SERVICE_SPECIAL_USE` compliance.
- **Shizuku & Safe Root Guide**: Step-by-step wireless debugging Shizuku setup guide (no PC required on Android 11–15) and clear Root safety guide.

## Safety Commitments
- Never disables thermal throttling protections.
- Never writes arbitrary CPU/GPU kernel frequencies.
- Never attempts to bypass anti-cheat systems.
- Never guarantees FPS increases or fabricates unmeasurable metrics.

## Build & Test
Open the repository root in Android Studio (Android SDK 35, JDK 17) or run via Gradle:
```bash
gradle testDebugUnitTest assembleDebug
```
GitHub Actions (`.github/workflows/android.yml`) automatically runs unit tests and produces `TurboX-debug-apk` (`app/build/outputs/apk/debug/app-debug.apk`).
