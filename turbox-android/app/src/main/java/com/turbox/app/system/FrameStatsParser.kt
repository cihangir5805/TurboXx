package com.turbox.app.system

import com.turbox.app.data.RealFpsResult
import kotlin.math.roundToInt

object FrameStatsParser {

    private val SAFE_PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
    private const val STALE_THRESHOLD_NS = 4_000_000_000L
    private const val WINDOW_NS = 2_500_000_000L
    private const val MIN_SPAN_NS = 250_000_000L

    fun isSafePackageName(packageName: String): Boolean =
        packageName.isNotBlank() && packageName.length <= 160 && SAFE_PACKAGE_REGEX.matches(packageName)

    fun parseGfxInfoFrameStats(
        output: String,
        packageName: String,
        nowNs: Long = System.nanoTime()
    ): RealFpsResult {
        if (output.isBlank()) {
            return RealFpsResult.Unavailable("Kare verisi boş")
        }

        val completedTimestamps = mutableListOf<Long>()
        val durationsNs = mutableListOf<Long>()
        var inProfileBlock = false

        output.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line == "---PROFILEDATA---") {
                inProfileBlock = !inProfileBlock
                return@forEach
            }
            if (!inProfileBlock || line.isEmpty() || line.startsWith("Flags")) return@forEach

            val cols = line.split(',')
            if (cols.size < 14) return@forEach
            val intendedVsync = cols[1].trim().toLongOrNull() ?: return@forEach
            val frameCompleted = cols[13].trim().toLongOrNull() ?: return@forEach

            if (intendedVsync <= 0L || frameCompleted <= intendedVsync || frameCompleted >= Long.MAX_VALUE / 2) {
                return@forEach
            }
            completedTimestamps.add(frameCompleted)
            durationsNs.add(frameCompleted - intendedVsync)
        }

        if (completedTimestamps.size < 4) {
            return RealFpsResult.Unavailable("Yeterli HWUI kare örneği yok")
        }

        val paired = completedTimestamps.zip(durationsNs).sortedBy { it.first }
        val latest = paired.last().first
        if (nowNs > 0L && (nowNs - latest) > STALE_THRESHOLD_NS) {
            return RealFpsResult.Unavailable("Aktif kare akışı algılanmadı")
        }

        val cutoff = latest - WINDOW_NS
        val recent = paired.filter { it.first >= cutoff }
        if (recent.size < 4) {
            return RealFpsResult.Unavailable("Pencere içinde yeterli kare yok")
        }

        val spanNs = recent.last().first - recent.first().first
        if (spanNs < MIN_SPAN_NS) {
            return RealFpsResult.Unavailable("Ölçüm aralığı çok kısa")
        }

        val fps = ((recent.size - 1) * 1_000_000_000.0 / spanNs.toDouble()).coerceIn(1.0, 240.0)
        val avgFrameMs = recent.map { it.second }.average() / 1_000_000.0
        val jankCount = recent.count { it.second > 16_666_667L }
        val jankPct = (jankCount * 100.0) / recent.size.toDouble()

        return RealFpsResult.Measured(
            fps = (fps * 10.0).roundToInt() / 10.0,
            frameTimeMs = (avgFrameMs * 10.0).roundToInt() / 10.0,
            jankPercent = (jankPct * 10.0).roundToInt() / 10.0,
            packageName = packageName,
            source = "gfxinfo framestats"
        )
    }

    fun parseSurfaceFlingerLatency(
        output: String,
        packageName: String,
        nowNs: Long = System.nanoTime()
    ): RealFpsResult {
        if (output.isBlank()) {
            return RealFpsResult.Unavailable("SurfaceFlinger verisi boş")
        }

        val lines = output.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.size < 5) {
            return RealFpsResult.Unavailable("Yeterli SurfaceFlinger karesi yok")
        }

        val refreshPeriodNs = lines.first().toLongOrNull()
        val presentTimestamps = mutableListOf<Long>()

        for (i in 1 until lines.size) {
            val parts = lines[i].split(Regex("\\s+"))
            if (parts.size < 3) continue
            val actualPresent = parts[1].toLongOrNull() ?: continue
            if (actualPresent <= 0L || actualPresent >= Long.MAX_VALUE / 2) continue
            presentTimestamps.add(actualPresent)
        }

        if (presentTimestamps.size < 4) {
            return RealFpsResult.Unavailable("Geçerli present zaman damgası yok")
        }

        presentTimestamps.sort()
        val latest = presentTimestamps.last()
        if (nowNs > 0L && (nowNs - latest) > STALE_THRESHOLD_NS) {
            return RealFpsResult.Unavailable("Aktif oyun karesi bulunamadı")
        }

        val cutoff = latest - WINDOW_NS
        val recent = presentTimestamps.filter { it >= cutoff }
        if (recent.size < 4) {
            return RealFpsResult.Unavailable("Son kare sayısı yetersiz")
        }

        val spanNs = recent.last() - recent.first()
        if (spanNs < MIN_SPAN_NS) {
            return RealFpsResult.Unavailable("Ölçüm süresi yetersiz")
        }

        val fps = ((recent.size - 1) * 1_000_000_000.0 / spanNs.toDouble()).coerceIn(1.0, 240.0)
        val frameTimeMs = 1000.0 / fps
        val jankPct = if (refreshPeriodNs != null && refreshPeriodNs > 0L && recent.size > 1) {
            val threshold = (refreshPeriodNs * 1.5).toLong()
            var janks = 0
            for (i in 1 until recent.size) {
                if (recent[i] - recent[i - 1] > threshold) janks++
            }
            (janks * 100.0) / (recent.size - 1).toDouble()
        } else {
            null
        }

        return RealFpsResult.Measured(
            fps = (fps * 10.0).roundToInt() / 10.0,
            frameTimeMs = (frameTimeMs * 10.0).roundToInt() / 10.0,
            jankPercent = jankPct?.let { (it * 10.0).roundToInt() / 10.0 },
            packageName = packageName,
            source = "SurfaceFlinger"
        )
    }

    fun extractResumedPackage(dumpsysActivityOutput: String): String? {
        if (dumpsysActivityOutput.isBlank()) return null
        val patterns = listOf(
            Regex("""topResumedActivity=ActivityRecord\{[^}]*\s([a-zA-Z0-9._]+)/"""),
            Regex("""mResumedActivity:\s*ActivityRecord\{[^}]*\s([a-zA-Z0-9._]+)/"""),
            Regex("""ResumedActivity:\s*ActivityRecord\{[^}]*\s([a-zA-Z0-9._]+)/""")
        )
        for (regex in patterns) {
            val match = regex.find(dumpsysActivityOutput)
            val pkg = match?.groupValues?.getOrNull(1)
            if (pkg != null && isSafePackageName(pkg)) return pkg
        }
        return null
    }
}
