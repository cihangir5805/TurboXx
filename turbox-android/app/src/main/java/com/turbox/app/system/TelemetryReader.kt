package com.turbox.app.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import com.turbox.app.data.CpuCoreInfo
import com.turbox.app.data.DeviceSpecs
import com.turbox.app.data.GpuTelemetry
import com.turbox.app.data.RamInfo
import com.turbox.app.data.RealFpsResult
import com.turbox.app.data.TelemetrySnapshot
import com.turbox.app.data.ThermalSnapshot
import java.io.File
import kotlin.math.roundToInt

object TelemetryReader {

    private var prevCpuTotal: Long? = null
    private var prevCpuIdle: Long? = null

    fun readSnapshot(
        context: Context,
        specs: DeviceSpecs,
        privilegedCpuStatText: String? = null,
        realFps: RealFpsResult = RealFpsResult.Unavailable("Ölçüm bekleniyor")
    ): TelemetrySnapshot {
        val cores = readAllCpuCores(specs.cpuCoreCount)
        val cpuLoad = computeCpuLoadPercent(privilegedCpuStatText ?: readProcStatDirectly())
        val gpu = readGpuTelemetry(specs)
        val ram = readRamInfo(context)
        val thermal = readThermalSnapshot(context)
        val refreshHz = readCurrentRefreshRate(context)

        return TelemetrySnapshot(
            timestampMs = System.currentTimeMillis(),
            cpuCores = cores,
            cpuLoadPercent = cpuLoad,
            gpu = gpu,
            ram = ram,
            thermal = thermal,
            refreshRateHz = refreshHz,
            realFps = realFps
        )
    }

    fun readCurrentRefreshRate(context: Context): Int {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        return display?.mode?.refreshRate?.roundToInt()
            ?: display?.refreshRate?.roundToInt()
            ?: 60
    }

    fun readAllCpuCores(coreCount: Int): List<CpuCoreInfo> {
        return (0 until coreCount).map { core ->
            val curNode = findReadableCpuFreqNode(core)
            val curFreq = curNode?.let { readLongSafe(it) }
            val minFreq = readLongSafe("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_min_freq")
            val maxFreq = readLongSafe("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_max_freq")
                ?: readLongSafe("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq")
            val gov = readTextSafe("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_governor")
            CpuCoreInfo(
                coreIndex = core,
                currentFreqKhz = curFreq,
                minFreqKhz = minFreq,
                maxFreqKhz = maxFreq,
                governor = gov
            )
        }
    }

    fun findReadableCpuFreqNode(core: Int): String? {
        val candidates = listOf(
            "/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq",
            "/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_cur_freq"
        )
        return candidates.firstOrNull { path ->
            val value = readLongSafe(path)
            value != null && value > 0
        }
    }

    fun canReadProcStatDirectly(): Boolean = readProcStatDirectly() != null

    private fun readProcStatDirectly(): String? {
        return try {
            val f = File("/proc/stat")
            if (!f.canRead()) return null
            f.bufferedReader().use { it.readLine() }
        } catch (_: Exception) {
            null
        }
    }

    internal fun computeCpuLoadPercent(procStatText: String?): Int? {
        if (procStatText.isNullOrBlank()) return null
        val line = procStatText.lineSequence()
            .firstOrNull { it.startsWith("cpu ") }
            ?: return null
        val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (parts.size < 4) return null

        val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
        val total = parts.sum()

        val oldTotal = prevCpuTotal
        val oldIdle = prevCpuIdle
        prevCpuTotal = total
        prevCpuIdle = idle

        if (oldTotal == null || oldIdle == null) return null
        val diffTotal = total - oldTotal
        val diffIdle = idle - oldIdle
        if (diffTotal <= 0L) return null
        val usage = ((diffTotal - diffIdle).toDouble() / diffTotal.toDouble()) * 100.0
        return usage.roundToInt().coerceIn(0, 100)
    }

    fun findReadableGpuFreqNode(): String? {
        val staticCandidates = listOf(
            "/sys/class/kgsl/kgsl-3d0/gpuclk",
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
            "/sys/class/devfreq/gpu/cur_freq",
            "/sys/devices/platform/gpu/devfreq/gpu/cur_freq",
            "/sys/module/ged/parameters/gpu_freq",
            "/proc/gpufreq/gpufreq_var_dump"
        )
        staticCandidates.firstOrNull { readLongSafe(it)?.let { v -> v > 0 } == true }?.let { return it }

        return scanDevfreqGpuNodes("cur_freq")
    }

    fun findReadableGpuLoadNode(): String? {
        val staticCandidates = listOf(
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
            "/sys/class/misc/mali0/device/utilization",
            "/proc/mali/utilization",
            "/sys/module/ged/parameters/gpu_loading"
        )
        staticCandidates.firstOrNull { path ->
            parsePercentSafe(readTextSafe(path)) != null
        }?.let { return it }

        return scanDevfreqGpuNodes("load")
    }

    private fun scanDevfreqGpuNodes(leaf: String): String? {
        return try {
            val devfreq = File("/sys/class/devfreq")
            if (!devfreq.exists() || !devfreq.isDirectory) return null
            devfreq.listFiles()
                ?.filter { dir ->
                    val n = dir.name.lowercase()
                    "gpu" in n || "mali" in n || "kgsl" in n || "gpufreq" in n
                }
                ?.map { File(it, leaf).absolutePath }
                ?.firstOrNull { path ->
                    if (leaf == "cur_freq") readLongSafe(path)?.let { it > 0 } == true
                    else parsePercentSafe(readTextSafe(path)) != null
                }
        } catch (_: Exception) {
            null
        }
    }

    fun readGpuTelemetry(specs: DeviceSpecs): GpuTelemetry {
        val freqNode = findReadableGpuFreqNode()
        val rawFreq = freqNode?.let { readLongSafe(it) }
        val freqMhz = rawFreq?.let { normalizeFrequencyToMhz(it) }

        val loadNode = findReadableGpuLoadNode()
        val loadPercent = loadNode?.let { parsePercentSafe(readTextSafe(it)) }

        return GpuTelemetry(
            vendorName = specs.gpuVendor,
            rendererName = specs.gpuRenderer,
            currentFreqMhz = freqMhz,
            loadPercent = loadPercent,
            sourceNode = freqNode ?: loadNode
        )
    }

    fun readRamInfo(context: Context): RamInfo {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)

        val totalMb = (info.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availMb = (info.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val usedPct = ((usedMb.toDouble() / totalMb.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        val swap = readSwapInfoMb()

        return RamInfo(
            totalMb = totalMb,
            availableMb = availMb,
            usedMb = usedMb,
            usedPercent = usedPct,
            lowMemory = info.lowMemory,
            thresholdMb = info.threshold / (1024L * 1024L),
            swapTotalMb = swap?.first,
            swapFreeMb = swap?.second
        )
    }

    fun readSwapInfoMb(): Pair<Long, Long>? {
        return try {
            val file = File("/proc/meminfo")
            if (!file.canRead()) return null
            parseSwapFromMeminfo(file.readText())
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseSwapFromMeminfo(meminfo: String): Pair<Long, Long>? {
        var totalKb: Long? = null
        var freeKb: Long? = null
        meminfo.lineSequence().forEach { line ->
            when {
                line.startsWith("SwapTotal:") -> totalKb = extractFirstLong(line)
                line.startsWith("SwapFree:") -> freeKb = extractFirstLong(line)
            }
        }
        val t = totalKb ?: return null
        val f = freeKb ?: return null
        if (t <= 0L) return null
        return Pair(t / 1024L, f / 1024L)
    }

    fun readThermalSnapshot(context: Context): ThermalSnapshot {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val batteryCelsius = if (rawTemp > 0) rawTemp / 10f else null

        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermalCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            power.currentThermalStatus
        } else {
            null
        }
        val thermalLabel = thermalCode?.let { code ->
            when (code) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Hafif Isınma"
                PowerManager.THERMAL_STATUS_MODERATE -> "Orta Isınma"
                PowerManager.THERMAL_STATUS_SEVERE -> "Yüksek Sıcaklık"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Kritik Sıcaklık"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Acil Durum"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Kapanma Sınırı"
                else -> "Bilinmiyor"
            }
        }
        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                power.getThermalHeadroom(0).takeIf { !it.isNaN() && it >= 0f }
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        return ThermalSnapshot(
            batteryTempCelsius = batteryCelsius,
            androidThermalCode = thermalCode,
            androidThermalLabel = thermalLabel,
            thermalHeadroom = headroom,
            isPowerSaveMode = power.isPowerSaveMode
        )
    }

    internal fun normalizeFrequencyToMhz(raw: Long): Int? {
        if (raw <= 0L) return null
        val mhz = when {
            raw >= 100_000_000L -> (raw / 1_000_000.0).roundToInt() // Hz (e.g. 850000000)
            raw >= 100_000L -> (raw / 1_000.0).roundToInt()        // kHz (e.g. 850000)
            else -> raw.toInt()                                     // already MHz
        }
        return mhz.takeIf { it in 50..5000 }
    }

    internal fun parsePercentSafe(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val num = Regex("\\d+").find(text)?.value?.toIntOrNull() ?: return null
        return num.takeIf { it in 0..100 }
    }

    private fun extractFirstLong(text: String): Long? =
        Regex("\\d+").find(text)?.value?.toLongOrNull()

    private fun readLongSafe(path: String): Long? =
        readTextSafe(path)?.toLongOrNull()

    private fun readTextSafe(path: String): String? {
        return try {
            val file = File(path)
            if (!file.canRead()) return null
            file.readText().trim().takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }
}
