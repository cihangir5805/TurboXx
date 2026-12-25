package com.turbox.app.system

import android.os.Build
import android.os.Process
import com.turbox.app.ITurboXPrivilegedService
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

class TurboXPrivilegedService : ITurboXPrivilegedService.Stub() {

    private val protectedPackages = setOf(
        "com.turbox.app",
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "moe.shizuku.privileged.api"
    )

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun runReadOnlyShell(command: String?): String {
        val cmd = command?.trim() ?: return ""
        val allowed = cmd == "cat /proc/stat" ||
            cmd == "dumpsys activity activities" ||
            cmd == "dumpsys SurfaceFlinger --list"
        if (!allowed) return ""
        return execCommand(listOf("sh", "-c", cmd), timeoutMs = 1500L)
    }

    override fun getForegroundPackage(): String {
        val output = execCommand(listOf("dumpsys", "activity", "activities"), timeoutMs = 1500L)
        return FrameStatsParser.extractResumedPackage(output).orEmpty()
    }

    override fun sampleFrameStats(packageName: String?): String {
        val pkg = packageName?.trim().orEmpty()
        if (!FrameStatsParser.isSafePackageName(pkg)) return ""

        // Prefer SurfaceFlinger latency for Vulkan/OpenGL games when layer exists
        val layersOutput = execCommand(listOf("dumpsys", "SurfaceFlinger", "--list"), timeoutMs = 1200L)
        val candidateLayer = layersOutput.lineSequence()
            .map { it.trim() }
            .firstOrNull { line ->
                line.contains(pkg) && (line.contains("SurfaceView", ignoreCase = true) || line.contains("BLAST", ignoreCase = true))
            }
            ?: layersOutput.lineSequence().map { it.trim() }.firstOrNull { it.contains(pkg) }

        if (!candidateLayer.isNullOrBlank()) {
            val sfOut = execCommand(listOf("dumpsys", "SurfaceFlinger", "--latency", candidateLayer), timeoutMs = 1500L)
            if (sfOut.lineSequence().count() >= 5) {
                return "SF::$sfOut"
            }
        }

        val gfxOut = execCommand(listOf("dumpsys", "gfxinfo", pkg, "framestats"), timeoutMs = 1800L)
        return if (gfxOut.isNotBlank()) "GFX::$gfxOut" else ""
    }

    override fun setGameMode(packageName: String?, mode: String?): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val pkg = packageName?.trim().orEmpty()
        val m = mode?.trim().orEmpty()
        if (!FrameStatsParser.isSafePackageName(pkg)) return false
        if (m !in setOf("standard", "performance", "battery")) return false

        val out = execCommand(listOf("cmd", "game", "mode", m, pkg), timeoutMs = 2000L)
        if (!out.contains("Unknown", ignoreCase = true) && !out.contains("Error", ignoreCase = true)) {
            return true
        }
        val legacyOut = execCommand(listOf("cmd", "game", "set-mode", m, "--package", pkg), timeoutMs = 2000L)
        return !legacyOut.contains("Error", ignoreCase = true)
    }

    override fun forceStopPackage(packageName: String?): Boolean {
        val pkg = packageName?.trim().orEmpty()
        if (!FrameStatsParser.isSafePackageName(pkg) || pkg in protectedPackages) return false
        execCommand(listOf("am", "force-stop", pkg), timeoutMs = 2000L)
        return true
    }

    private fun execCommand(args: List<String>, timeoutMs: Long): String {
        return try {
            val process = ProcessBuilder(args)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return ""
            }
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
        } catch (_: Exception) {
            ""
        }
    }
}
