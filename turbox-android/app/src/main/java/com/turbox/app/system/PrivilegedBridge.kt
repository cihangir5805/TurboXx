package com.turbox.app.system

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import com.turbox.app.BuildConfig
import com.turbox.app.ITurboXPrivilegedService
import com.turbox.app.data.GameProfileMode
import com.turbox.app.data.PrivilegeStatus
import com.turbox.app.data.RealFpsResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

object PrivilegedBridge {

    const val SHIZUKU_REQUEST_CODE = 7102
    private const val SHIZUKU_MANAGER_PKG = "moe.shizuku.privileged.api"

    private val _status = MutableStateFlow(PrivilegeStatus())
    val status: StateFlow<PrivilegeStatus> = _status.asStateFlow()

    @Volatile
    private var userService: ITurboXPrivilegedService? = null

    @Volatile
    private var listenersRegistered = false

    @Volatile
    private var rootVerifiedFlag = false

    private val suCandidatePaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/vendor/bin/su",
        "/su/bin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su"
    )

    private val serviceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, TurboXPrivilegedService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("privileged")
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service != null && service.pingBinder()) {
                userService = ITurboXPrivilegedService.Stub.asInterface(service)
                refreshStatusInternal(lastKnownContext)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            refreshStatusInternal(lastKnownContext)
        }
    }

    @Volatile
    private var lastKnownContext: Context? = null

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
        if (requestCode == SHIZUKU_REQUEST_CODE) {
            refreshStatus(lastKnownContext)
        }
    }

    private val binderListener = Shizuku.OnBinderReceivedListener {
        refreshStatus(lastKnownContext)
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        refreshStatus(lastKnownContext)
    }

    fun register(context: Context) {
        lastKnownContext = context.applicationContext
        if (!listenersRegistered) {
            listenersRegistered = true
            try {
                Shizuku.addRequestPermissionResultListener(permissionListener)
                Shizuku.addBinderReceivedListenerSticky(binderListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
            } catch (_: Exception) {
            }
        }
        refreshStatus(lastKnownContext)
    }

    fun unregister() {
        if (listenersRegistered) {
            listenersRegistered = false
            try {
                Shizuku.removeRequestPermissionResultListener(permissionListener)
                Shizuku.removeBinderReceivedListener(binderListener)
                Shizuku.removeBinderDeadListener(binderDeadListener)
            } catch (_: Exception) {
            }
        }
        unbindShizukuService()
    }

    fun refreshStatus(context: Context? = lastKnownContext) {
        if (context != null) lastKnownContext = context.applicationContext
        refreshStatusInternal(lastKnownContext)
    }

    private fun refreshStatusInternal(context: Context?) {
        val shizukuInstalled = context?.let { isPackageInstalled(it, SHIZUKU_MANAGER_PKG) } ?: false
        val suPath = suCandidatePaths.firstOrNull { path ->
            try {
                val f = File(path)
                f.exists() && f.canExecute()
            } catch (_: Exception) {
                false
            }
        }

        var shizukuRunning = false
        var shizukuGranted = false
        var shizukuUid: Int? = null

        try {
            if (Shizuku.pingBinder()) {
                shizukuRunning = true
                if (!Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                    shizukuGranted = true
                    shizukuUid = Shizuku.getUid()
                    if (userService == null) {
                        bindShizukuService()
                    }
                }
            }
        } catch (_: Exception) {
        }

        val bound = userService != null
        val summary = when {
            bound && shizukuUid == 0 -> "Shizuku bağlı · Root (UID 0)"
            bound && shizukuUid == 2000 -> "Shizuku bağlı · ADB (UID 2000)"
            bound && shizukuUid != null -> "Shizuku bağlı · UID $shizukuUid"
            shizukuRunning && shizukuGranted -> "Shizuku izinli · servis bağlanıyor"
            shizukuRunning -> "Shizuku çalışıyor · izin bekleniyor"
            rootVerifiedFlag -> "Root doğrulandı (su)"
            suPath != null -> "Root ikili dosyası bulundu (doğrulanmadı)"
            shizukuInstalled -> "Shizuku yüklü · servis başlatılmamış"
            else -> "Standart mod (Shizuku / Root yok)"
        }

        _status.value = PrivilegeStatus(
            shizukuInstalled = shizukuInstalled,
            shizukuRunning = shizukuRunning,
            shizukuPermissionGranted = shizukuGranted,
            shizukuUserServiceBound = bound,
            shizukuUid = shizukuUid,
            suBinaryPresent = suPath != null,
            suBinaryPath = suPath,
            rootVerified = rootVerifiedFlag,
            statusSummary = summary
        )
    }

    fun requestShizukuPermission(): String {
        return try {
            if (!Shizuku.pingBinder()) {
                refreshStatus()
                "Shizuku servisi çalışmıyor. Önce Shizuku uygulamasından servisi başlatın."
            } else if (Shizuku.isPreV11()) {
                "Shizuku sürümü çok eski; lütfen Shizuku uygulamasını güncelleyin."
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindShizukuService()
                refreshStatus()
                "Shizuku izni zaten verilmiş."
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                "Shizuku izni reddedilmiş; Shizuku > Yetkili Uygulamalar kısmından TurboX'a izin verin."
            } else {
                Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
                "Shizuku izin istemi açıldı."
            }
        } catch (_: Exception) {
            "Shizuku kullanılamıyor."
        }
    }

    fun verifyRootAccess(): Boolean {
        val output = execSu("id")
        val verified = output.contains("uid=0", ignoreCase = true)
        rootVerifiedFlag = verified
        refreshStatus()
        return verified
    }

    private fun bindShizukuService() {
        try {
            if (Shizuku.pingBinder() &&
                !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            ) {
                Shizuku.bindUserService(serviceArgs, serviceConnection)
            }
        } catch (_: Exception) {
        }
    }

    private fun unbindShizukuService() {
        try {
            Shizuku.unbindUserService(serviceArgs, serviceConnection, true)
        } catch (_: Exception) {
        }
        userService = null
    }

    fun readCpuStatPrivileged(): String? {
        userService?.let { svc ->
            try {
                val out = svc.runReadOnlyShell("cat /proc/stat")
                if (out.isNotBlank()) return out
            } catch (_: Exception) {
            }
        }
        if (rootVerifiedFlag) {
            val out = execSu("cat /proc/stat")
            if (out.isNotBlank()) return out
        }
        return null
    }

    fun measureRealGameFps(targetPackageHint: String? = null): RealFpsResult {
        val svc = userService
        if (svc != null) {
            return try {
                val fgPkg = svc.getForegroundPackage().ifBlank { targetPackageHint.orEmpty() }
                if (!FrameStatsParser.isSafePackageName(fgPkg) || fgPkg == BuildConfig.APPLICATION_ID) {
                    return RealFpsResult.Unavailable("Ön planda ölçülecek aktif bir oyun algılanmadı")
                }
                val raw = svc.sampleFrameStats(fgPkg)
                parseTaggedFrameOutput(raw, fgPkg)
            } catch (_: Exception) {
                RealFpsResult.Unavailable("Shizuku kare telemetrisi okunamadı")
            }
        }

        if (rootVerifiedFlag) {
            val actOut = execSu("dumpsys activity activities")
            val fgPkg = FrameStatsParser.extractResumedPackage(actOut) ?: targetPackageHint.orEmpty()
            if (!FrameStatsParser.isSafePackageName(fgPkg) || fgPkg == BuildConfig.APPLICATION_ID) {
                return RealFpsResult.Unavailable("Ön planda ölçülecek aktif bir oyun algılanmadı")
            }
            val layers = execSu("dumpsys SurfaceFlinger --list")
            val layer = layers.lineSequence().map { it.trim() }.firstOrNull {
                it.contains(fgPkg) && (it.contains("SurfaceView", true) || it.contains("BLAST", true))
            } ?: layers.lineSequence().map { it.trim() }.firstOrNull { it.contains(fgPkg) }
            if (!layer.isNullOrBlank()) {
                val sfOut = execSu("dumpsys SurfaceFlinger --latency \"$layer\"")
                val parsed = FrameStatsParser.parseSurfaceFlingerLatency(sfOut, fgPkg)
                if (parsed is RealFpsResult.Measured) return parsed
            }
            val gfxOut = execSu("dumpsys gfxinfo $fgPkg framestats")
            return FrameStatsParser.parseGfxInfoFrameStats(gfxOut, fgPkg)
        }

        return RealFpsResult.Unavailable(
            "Android standart uygulamalara oyun FPS'ini açmaz; gerçek FPS için Shizuku veya Root gerekir."
        )
    }

    private fun parseTaggedFrameOutput(raw: String, pkg: String): RealFpsResult {
        return when {
            raw.startsWith("SF::") ->
                FrameStatsParser.parseSurfaceFlingerLatency(raw.removePrefix("SF::"), pkg)
            raw.startsWith("GFX::") ->
                FrameStatsParser.parseGfxInfoFrameStats(raw.removePrefix("GFX::"), pkg)
            else ->
                RealFpsResult.Unavailable("Oyun aktif kare verisi sunmuyor")
        }
    }

    fun applyGameMode(packageName: String, mode: GameProfileMode): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        if (!FrameStatsParser.isSafePackageName(packageName)) return false

        userService?.let { svc ->
            try {
                if (svc.setGameMode(packageName, mode.cliMode)) return true
            } catch (_: Exception) {
            }
        }
        if (rootVerifiedFlag) {
            val out = execSu("cmd game mode ${mode.cliMode} $packageName")
            return !out.contains("Error", ignoreCase = true) && !out.contains("Unknown", ignoreCase = true)
        }
        return false
    }

    fun forceStopApp(packageName: String): Boolean {
        if (!FrameStatsParser.isSafePackageName(packageName)) return false
        if (packageName == BuildConfig.APPLICATION_ID || packageName == SHIZUKU_MANAGER_PKG) return false

        userService?.let { svc ->
            try {
                if (svc.forceStopPackage(packageName)) return true
            } catch (_: Exception) {
            }
        }
        if (rootVerifiedFlag) {
            execSu("am force-stop $packageName")
            return true
        }
        return false
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun execSu(command: String): String {
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val done = process.waitFor(2000L, TimeUnit.MILLISECONDS)
            if (!done) {
                process.destroyForcibly()
                return ""
            }
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
        } catch (_: Exception) {
            ""
        }
    }
}
