package com.turbox.app.data

enum class GameProfileMode(val id: String, val label: String, val cliMode: String) {
    STANDARD("standard", "Standart", "standard"),
    PERFORMANCE("performance", "Performans", "performance"),
    BATTERY("battery", "Pil Tasarrufu", "battery");

    companion object {
        fun fromId(id: String?): GameProfileMode =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class PrivilegeMode {
    NONE,
    SHIZUKU_ADB,
    SHIZUKU_ROOT,
    ROOT_SU
}

data class PrivilegeStatus(
    val shizukuInstalled: Boolean = false,
    val shizukuRunning: Boolean = false,
    val shizukuPermissionGranted: Boolean = false,
    val shizukuUserServiceBound: Boolean = false,
    val shizukuUid: Int? = null,
    val suBinaryPresent: Boolean = false,
    val suBinaryPath: String? = null,
    val rootVerified: Boolean = false,
    val statusSummary: String = "Kontrol edilmedi"
) {
    val activeMode: PrivilegeMode
        get() = when {
            shizukuUserServiceBound && shizukuUid == 0 -> PrivilegeMode.SHIZUKU_ROOT
            shizukuUserServiceBound && shizukuUid != null -> PrivilegeMode.SHIZUKU_ADB
            rootVerified -> PrivilegeMode.ROOT_SU
            else -> PrivilegeMode.NONE
        }

    val hasElevatedTelemetry: Boolean
        get() = activeMode != PrivilegeMode.NONE
}

data class DeviceSpecs(
    val brand: String,
    val manufacturer: String,
    val model: String,
    val deviceCode: String,
    val androidVersion: String,
    val sdkInt: Int,
    val securityPatch: String,
    val socManufacturer: String,
    val socModel: String,
    val cpuAbi: String,
    val cpuCoreCount: Int,
    val gpuVendor: String,
    val gpuRenderer: String,
    val gpuGlVersion: String,
    val currentRefreshRateHz: Int,
    val supportedRefreshRatesHz: List<Int>,
    val isOmixDevice: Boolean
)

data class CapabilityReport(
    val sustainedPerformanceSupported: Boolean,
    val thermalStatusApiSupported: Boolean,
    val thermalHeadroomSupported: Boolean,
    val gameManagerCliSupported: Boolean,
    val multiRefreshRateSupported: Boolean,
    val cpuFreqReadable: Boolean,
    val cpuLoadReadable: Boolean,
    val gpuFreqReadable: Boolean,
    val gpuLoadReadable: Boolean,
    val zramReadable: Boolean,
    val batteryTempReadable: Boolean,
    val usageStatsGranted: Boolean,
    val overlayGranted: Boolean,
    val realGameFpsSupported: Boolean,
    val realGameFpsReason: String
)

data class CpuCoreInfo(
    val coreIndex: Int,
    val currentFreqKhz: Long?,
    val minFreqKhz: Long?,
    val maxFreqKhz: Long?,
    val governor: String?
) {
    val currentMhz: Int?
        get() = currentFreqKhz?.takeIf { it > 0 }?.let { (it / 1000L).toInt() }

    val maxMhz: Int?
        get() = maxFreqKhz?.takeIf { it > 0 }?.let { (it / 1000L).toInt() }

    val ratio: Float?
        get() {
            val cur = currentFreqKhz ?: return null
            val max = maxFreqKhz?.takeIf { it > 0 } ?: return null
            return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
        }
}

data class GpuTelemetry(
    val vendorName: String,
    val rendererName: String,
    val currentFreqMhz: Int?,
    val loadPercent: Int?,
    val sourceNode: String?
)

data class RamInfo(
    val totalMb: Long,
    val availableMb: Long,
    val usedMb: Long,
    val usedPercent: Int,
    val lowMemory: Boolean,
    val thresholdMb: Long,
    val swapTotalMb: Long?,
    val swapFreeMb: Long?
)

data class ThermalSnapshot(
    val batteryTempCelsius: Float?,
    val androidThermalCode: Int?,
    val androidThermalLabel: String?,
    val thermalHeadroom: Float?,
    val isPowerSaveMode: Boolean
)

sealed class RealFpsResult {
    data class Measured(
        val fps: Double,
        val frameTimeMs: Double,
        val jankPercent: Double?,
        val packageName: String,
        val source: String
    ) : RealFpsResult()

    data class Unavailable(val reason: String) : RealFpsResult()
}

data class TelemetrySnapshot(
    val timestampMs: Long,
    val cpuCores: List<CpuCoreInfo>,
    val cpuLoadPercent: Int?,
    val gpu: GpuTelemetry,
    val ram: RamInfo,
    val thermal: ThermalSnapshot,
    val refreshRateHz: Int,
    val realFps: RealFpsResult
)

data class BackgroundAppInfo(
    val packageName: String,
    val appName: String,
    val lastUsedMinutesAgo: Long?,
    val isGame: Boolean
)

data class GameAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemDetectedGame: Boolean,
    val isUserPinned: Boolean,
    val profile: GameProfileMode
)

data class FpsComparisonEntry(
    val gameName: String,
    val beforeFps: Int,
    val afterFps: Int,
    val notes: String
) {
    val delta: Int get() = afterFps - beforeFps
}
