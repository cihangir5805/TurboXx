package com.turbox.app.system

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.Display
import com.turbox.app.data.CapabilityReport
import com.turbox.app.data.DeviceSpecs
import com.turbox.app.data.PrivilegeStatus
import java.io.File
import kotlin.math.roundToInt

object DeviceCapabilityDetector {

    private data class GlDetails(val vendor: String, val renderer: String, val version: String)

    @Volatile
    private var cachedGlDetails: GlDetails? = null

    fun detectDeviceSpecs(context: Context): DeviceSpecs {
        val gl = readGlDetails()
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val currentHz = display?.mode?.refreshRate?.roundToInt()
            ?: display?.refreshRate?.roundToInt()
            ?: 60
        val supportedRates = display?.supportedModes
            ?.map { it.refreshRate.roundToInt() }
            ?.filter { it > 0 }
            ?.distinct()
            ?.sorted()
            ?: listOf(currentHz)

        val socManufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: inferSocVendor(gl.renderer)
        } else {
            inferSocVendor(gl.renderer)
        }

        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
                ?: readCpuInfoHardware()
                ?: Build.HARDWARE
        } else {
            readCpuInfoHardware() ?: Build.HARDWARE
        }

        val brand = Build.BRAND.orEmpty()
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val model = Build.MODEL.orEmpty()
        val isOmix = brand.contains("omix", ignoreCase = true) ||
            manufacturer.contains("omix", ignoreCase = true) ||
            model.contains("omix", ignoreCase = true)

        return DeviceSpecs(
            brand = brand,
            manufacturer = manufacturer,
            model = model,
            deviceCode = Build.DEVICE.orEmpty(),
            androidVersion = Build.VERSION.RELEASE ?: "8+",
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH ?: "Bilinmiyor",
            socManufacturer = socManufacturer,
            socModel = socModel,
            cpuAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            cpuCoreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            gpuVendor = gl.vendor,
            gpuRenderer = gl.renderer,
            gpuGlVersion = gl.version,
            currentRefreshRateHz = currentHz,
            supportedRefreshRatesHz = supportedRates,
            isOmixDevice = isOmix
        )
    }

    fun detectCapabilities(
        context: Context,
        specs: DeviceSpecs,
        privilege: PrivilegeStatus
    ): CapabilityReport {
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val sustainedSupported = power.isSustainedPerformanceModeSupported
        val thermalStatusSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val thermalHeadroomSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val sample = power.getThermalHeadroom(0)
                !sample.isNaN()
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }

        val cpuFreqReadable = (0 until specs.cpuCoreCount).any { core ->
            TelemetryReader.findReadableCpuFreqNode(core) != null
        }
        val cpuLoadReadable = TelemetryReader.canReadProcStatDirectly() || privilege.hasElevatedTelemetry
        val gpuFreqReadable = TelemetryReader.findReadableGpuFreqNode() != null
        val gpuLoadReadable = TelemetryReader.findReadableGpuLoadNode() != null
        val zramReadable = TelemetryReader.readSwapInfoMb() != null

        val batteryIntent = context.registerReceiver(
            null,
            android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
        )
        val batteryTempReadable = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1) > 0

        val usageStatsGranted = hasUsageStatsPermission(context)
        val overlayGranted = Settings.canDrawOverlays(context)

        val realFpsSupported = privilege.hasElevatedTelemetry
        val realFpsReason = when {
            privilege.shizukuUserServiceBound ->
                "Shizuku bağlı; aktif oyunda SurfaceFlinger / gfxinfo kare verisi okunabiliyor."
            privilege.rootVerified ->
                "Root doğrulandı; aktif oyunda kare verisi okunabiliyor."
            else ->
                "Android standart uygulamalara başka oyunların FPS bilgisini açmaz. Gerçek ölçüm için Shizuku veya Root gerekir."
        }

        return CapabilityReport(
            sustainedPerformanceSupported = sustainedSupported,
            thermalStatusApiSupported = thermalStatusSupported,
            thermalHeadroomSupported = thermalHeadroomSupported,
            gameManagerCliSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && privilege.hasElevatedTelemetry,
            multiRefreshRateSupported = specs.supportedRefreshRatesHz.size > 1,
            cpuFreqReadable = cpuFreqReadable,
            cpuLoadReadable = cpuLoadReadable,
            gpuFreqReadable = gpuFreqReadable,
            gpuLoadReadable = gpuLoadReadable,
            zramReadable = zramReadable,
            batteryTempReadable = batteryTempReadable,
            usageStatsGranted = usageStatsGranted,
            overlayGranted = overlayGranted,
            realGameFpsSupported = realFpsSupported,
            realGameFpsReason = realFpsReason
        )
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    private fun readCpuInfoHardware(): String? {
        return try {
            val file = File("/proc/cpuinfo")
            if (!file.canRead()) return null
            file.useLines { lines ->
                lines.firstNotNullOfOrNull { line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("Hardware", ignoreCase = true) ||
                        trimmed.startsWith("model name", ignoreCase = true)
                    ) {
                        trimmed.substringAfter(':').trim().takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun inferSocVendor(gpuRenderer: String): String {
        val lower = gpuRenderer.lowercase()
        return when {
            "adreno" in lower -> "Qualcomm"
            "mali" in lower || "immortalis" in lower -> "ARM / MediaTek / Exynos"
            "powervr" in lower -> "Imagination / MediaTek"
            "xclipse" in lower -> "Samsung"
            else -> Build.HARDWARE.ifBlank { "Bilinmiyor" }
        }
    }

    private fun readGlDetails(): GlDetails {
        cachedGlDetails?.let { return it }
        val resolved = try {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            if (display == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display, version, 0, version, 1)) {
                GlDetails("Bilinmiyor", "Bilinmiyor", "OpenGL ES")
            } else {
                val attribList = intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_NONE
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val numConfig = IntArray(1)
                EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfig, 0)
                val config = configs[0]
                if (config == null) {
                    EGL14.eglTerminate(display)
                    GlDetails("Bilinmiyor", "Bilinmiyor", "OpenGL ES")
                } else {
                    val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
                    val eglContext = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
                    val surfaceAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
                    val surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttribs, 0)

                    val prevDisplay = EGL14.eglGetCurrentDisplay()
                    val prevDraw = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
                    val prevRead = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
                    val prevContext = EGL14.eglGetCurrentContext()

                    EGL14.eglMakeCurrent(display, surface, surface, eglContext)
                    val vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Bilinmiyor"
                    val renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "Bilinmiyor"
                    val glVersion = GLES20.glGetString(GLES20.GL_VERSION) ?: "OpenGL ES 2.0+"

                    if (prevContext != EGL14.EGL_NO_CONTEXT && prevDisplay != EGL14.EGL_NO_DISPLAY) {
                        EGL14.eglMakeCurrent(prevDisplay, prevDraw, prevRead, prevContext)
                    } else {
                        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    }
                    EGL14.eglDestroySurface(display, surface)
                    EGL14.eglDestroyContext(display, eglContext)
                    EGL14.eglTerminate(display)

                    GlDetails(vendor, renderer, glVersion)
                }
            }
        } catch (_: Exception) {
            GlDetails("Bilinmiyor", "Bilinmiyor", "OpenGL ES")
        }
        cachedGlDetails = resolved
        return resolved
    }
}
