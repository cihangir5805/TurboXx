package com.turbox.app

import com.turbox.app.data.RealFpsResult
import com.turbox.app.system.FrameStatsParser
import com.turbox.app.system.TelemetryReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryParserTest {

    @Test
    fun parseGfxInfoFrameStats_computesRealisticFpsForRecentFrames() {
        val baseNs = 100_000_000_000L
        val stepNs = 16_666_667L // ~60 FPS
        val rows = buildString {
            appendLine("---PROFILEDATA---")
            appendLine("Flags,IntendedVsync,Vsync,OldestInputEvent,NewestInputEvent,HandleInputStart,AnimationStart,PerformTraversalsStart,DrawStart,SyncQueued,SyncStart,IssueDrawCommandsStart,SwapBuffers,FrameCompleted")
            for (i in 0 until 15) {
                val intended = baseNs + i * stepNs
                val completed = intended + 8_000_000L
                appendLine("0,$intended,$intended,0,0,0,0,0,0,0,0,0,0,$completed")
            }
            appendLine("---PROFILEDATA---")
        }

        val nowNs = baseNs + 15 * stepNs
        val result = FrameStatsParser.parseGfxInfoFrameStats(rows, "com.example.game", nowNs)
        assertTrue(result is RealFpsResult.Measured)
        val measured = result as RealFpsResult.Measured
        assertEquals(60.0, measured.fps, 1.0)
        assertEquals(8.0, measured.frameTimeMs, 0.5)
        assertEquals(0.0, measured.jankPercent ?: -1.0, 0.1)
    }

    @Test
    fun parseGfxInfoFrameStats_rejectsStaleFrames() {
        val baseNs = 10_000_000_000L
        val stepNs = 16_666_667L
        val rows = buildString {
            appendLine("---PROFILEDATA---")
            for (i in 0 until 10) {
                val intended = baseNs + i * stepNs
                val completed = intended + 5_000_000L
                appendLine("0,$intended,$intended,0,0,0,0,0,0,0,0,0,0,$completed")
            }
            appendLine("---PROFILEDATA---")
        }

        val tenSecondsLater = baseNs + 10_000_000_000L
        val result = FrameStatsParser.parseGfxInfoFrameStats(rows, "com.example.game", tenSecondsLater)
        assertTrue(result is RealFpsResult.Unavailable)
    }

    @Test
    fun parseSurfaceFlingerLatency_computes90FpsCorrectly() {
        val refreshPeriodNs = 11_111_111L // 90Hz
        val baseNs = 500_000_000_000L
        val dump = buildString {
            appendLine(refreshPeriodNs)
            for (i in 0 until 20) {
                val t = baseNs + i * refreshPeriodNs
                appendLine("$t\t$t\t$t")
            }
        }

        val result = FrameStatsParser.parseSurfaceFlingerLatency(dump, "com.example.vulkan", baseNs + 21 * refreshPeriodNs)
        assertTrue(result is RealFpsResult.Measured)
        val measured = result as RealFpsResult.Measured
        assertEquals(90.0, measured.fps, 1.5)
        assertEquals("SurfaceFlinger", measured.source)
    }

    @Test
    fun extractResumedPackage_handlesAndroid15AndLegacyFormats() {
        val a15 = "topResumedActivity=ActivityRecord{abc u0 com.miHoYo.GenshinImpact/com.unity3d.player.UnityPlayerActivity t12}"
        assertEquals("com.miHoYo.GenshinImpact", FrameStatsParser.extractResumedPackage(a15))

        val legacy = "mResumedActivity: ActivityRecord{xyz u0 com.tencent.ig/com.epicgames.ue4.GameActivity t7}"
        assertEquals("com.tencent.ig", FrameStatsParser.extractResumedPackage(legacy))

        assertFalse(FrameStatsParser.isSafePackageName("com.bad;rm -rf /"))
    }

    @Test
    fun normalizeFrequencyAndSwapParsing_handlesHzKhzMhzAndMeminfo() {
        assertEquals(850, TelemetryReader.normalizeFrequencyToMhz(850_000_000L))
        assertEquals(1800, TelemetryReader.normalizeFrequencyToMhz(1_800_000L))
        assertEquals(650, TelemetryReader.normalizeFrequencyToMhz(650L))
        assertNull(TelemetryReader.normalizeFrequencyToMhz(-10L))

        val meminfo = """
            MemTotal:        8192000 kB
            MemFree:         1024000 kB
            SwapTotal:       4194304 kB
            SwapFree:        3145728 kB
        """.trimIndent()
        val swap = TelemetryReader.parseSwapFromMeminfo(meminfo)
        assertNotNull(swap)
        assertEquals(4096L, swap?.first)
        assertEquals(3072L, swap?.second)
    }
}
