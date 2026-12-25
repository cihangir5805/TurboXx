package com.turbox.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.turbox.app.data.BackgroundAppInfo
import com.turbox.app.data.GameAppInfo
import com.turbox.app.data.GameProfileMode
import com.turbox.app.data.RealFpsResult
import com.turbox.app.data.TurboPreferences
import com.turbox.app.service.FpsOverlayService
import com.turbox.app.system.DeviceCapabilityDetector
import com.turbox.app.system.PrivilegedBridge
import com.turbox.app.system.RamAndGameManager
import com.turbox.app.system.TelemetryReader
import com.turbox.app.ui.GamesScreen
import com.turbox.app.ui.HomeScreen
import com.turbox.app.ui.MonitoringScreen
import com.turbox.app.ui.RamManagerScreen
import com.turbox.app.ui.SettingsScreen
import com.turbox.app.ui.TurboColorScheme
import com.turbox.app.ui.TurboColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class TurboTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    GAMES("Games", Icons.Rounded.SportsEsports),
    RAM("RAM", Icons.Rounded.Memory),
    MONITORING("Monitor", Icons.Rounded.MonitorHeart),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private var pendingOverlayAfterPermission = false

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted && pendingOverlayAfterPermission) {
                pendingOverlayAfterPermission = false
                launchOverlayService()
            } else {
                pendingOverlayAfterPermission = false
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PrivilegedBridge.register(this)

        setContent {
            TurboXRoot(
                activity = this,
                onToggleSustained = { enabled ->
                    try {
                        window.setSustainedPerformanceMode(enabled)
                        true
                    } catch (_: Exception) {
                        false
                    }
                },
                onToggleOverlay = { shouldStart ->
                    if (shouldStart) startOverlayWithPermissions()
                    else stopService(Intent(this, FpsOverlayService::class.java))
                },
                onOpenOverlayPermission = {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                },
                onOpenSelfAppSettings = {
                    RamAndGameManager.openAppDetailsSettings(this, packageName)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        PrivilegedBridge.refreshStatus(this)
    }

    override fun onDestroy() {
        try {
            window.setSustainedPerformanceMode(false)
        } catch (_: Exception) {
        }
        PrivilegedBridge.unregister()
        super.onDestroy()
    }

    private fun startOverlayWithPermissions() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingOverlayAfterPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        launchOverlayService()
    }

    private fun launchOverlayService() {
        val intent = Intent(this, FpsOverlayService::class.java)
        startForegroundService(intent)
    }
}

@Composable
private fun TurboXRoot(
    activity: MainActivity,
    onToggleSustained: (Boolean) -> Boolean,
    onToggleOverlay: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenSelfAppSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val privilege by PrivilegedBridge.status.collectAsState()
    val overlayRunning by FpsOverlayService.isRunning.collectAsState()

    var currentTab by remember { mutableIntStateOf(0) }
    var appSettings by remember { mutableStateOf(TurboPreferences.load(activity)) }
    var sustainedEnabled by remember { mutableStateOf(false) }

    var specs by remember { mutableStateOf(DeviceCapabilityDetector.detectDeviceSpecs(activity)) }
    var capabilities by remember {
        mutableStateOf(DeviceCapabilityDetector.detectCapabilities(activity, specs, privilege))
    }
    var telemetry by remember {
        mutableStateOf(TelemetryReader.readSnapshot(activity, specs))
    }

    var games by remember { mutableStateOf<List<GameAppInfo>>(emptyList()) }
    var allApps by remember { mutableStateOf<List<GameAppInfo>>(emptyList()) }
    var backgroundApps by remember { mutableStateOf<List<BackgroundAppInfo>>(emptyList()) }

    var gamingModeFeedback by remember { mutableStateOf<String?>(null) }
    var gameNotice by remember { mutableStateOf<String?>(null) }
    var ramNotice by remember { mutableStateOf<String?>(null) }

    fun reloadLists() {
        scope.launch {
            val loadedGames = withContext(Dispatchers.IO) { RamAndGameManager.getDiscoveredAndPinnedGames(activity) }
            val loadedAll = withContext(Dispatchers.IO) { RamAndGameManager.getAllLaunchableApps(activity) }
            val loadedBg = withContext(Dispatchers.IO) { RamAndGameManager.getManageableBackgroundApps(activity) }
            games = loadedGames
            allApps = loadedAll
            backgroundApps = loadedBg
        }
    }

    LaunchedEffect(privilege) {
        capabilities = DeviceCapabilityDetector.detectCapabilities(activity, specs, privilege)
        reloadLists()
    }

    DisposableEffect(activity) {
        val dm = activity.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    specs = DeviceCapabilityDetector.detectDeviceSpecs(activity)
                }
            }
        }
        dm?.registerDisplayListener(listener, null)
        onDispose { dm?.unregisterDisplayListener(listener) }
    }

    LaunchedEffect(privilege, appSettings.telemetryIntervalMs) {
        while (true) {
            val snap = withContext(Dispatchers.IO) {
                val cpuStat = if (privilege.hasElevatedTelemetry && !TelemetryReader.canReadProcStatDirectly()) {
                    PrivilegedBridge.readCpuStatPrivileged()
                } else {
                    null
                }
                val fps = if (privilege.hasElevatedTelemetry) {
                    PrivilegedBridge.measureRealGameFps(RamAndGameManager.getActiveTargetGame(activity))
                } else {
                    RealFpsResult.Unavailable(capabilities.realGameFpsReason)
                }
                TelemetryReader.readSnapshot(activity, specs, cpuStat, fps)
            }
            telemetry = snap
            capabilities = DeviceCapabilityDetector.detectCapabilities(activity, specs, privilege)
            delay(appSettings.telemetryIntervalMs)
        }
    }

    MaterialTheme(colorScheme = TurboColorScheme) {
        Scaffold(
            containerColor = TurboColors.Bg,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                NavigationBar(
                    containerColor = TurboColors.Charcoal
                ) {
                    TurboTab.entries.forEachIndexed { idx, tab ->
                        NavigationBarItem(
                            selected = currentTab == idx,
                            onClick = { currentTab = idx },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TurboColors.NeonPurpleBright,
                                selectedTextColor = TurboColors.NeonPurpleBright,
                                indicatorColor = TurboColors.NeonPurple.copy(alpha = 0.18f),
                                unselectedIconColor = TurboColors.TextMuted,
                                unselectedTextColor = TurboColors.TextMuted
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (TurboTab.entries[currentTab]) {
                    TurboTab.HOME -> HomeScreen(
                        specs = specs,
                        capabilities = capabilities,
                        telemetry = telemetry,
                        privilege = privilege,
                        gamingModeEnabled = appSettings.globalGamingModeEnabled,
                        gamingModeFeedback = gamingModeFeedback,
                        sustainedEnabled = sustainedEnabled,
                        overlayRunning = overlayRunning,
                        onToggleGamingMode = { enabled ->
                            TurboPreferences.setGlobalGamingMode(activity, enabled)
                            appSettings = appSettings.copy(globalGamingModeEnabled = enabled)
                            scope.launch {
                                if (enabled) {
                                    val sustainedOk = if (capabilities.sustainedPerformanceSupported) {
                                        onToggleSustained(true)
                                    } else {
                                        false
                                    }
                                    sustainedEnabled = sustainedOk
                                    val targets = backgroundApps
                                        .filter { !it.isGame }
                                        .map { it.packageName }
                                    val ramRes = withContext(Dispatchers.IO) {
                                        RamAndGameManager.cleanBackgroundApps(activity, targets, false)
                                    }
                                    if (appSettings.autoOverlayOnLaunch && capabilities.overlayGranted && !overlayRunning) {
                                        onToggleOverlay(true)
                                    }
                                    gamingModeFeedback = buildString {
                                        append("Gaming Mode açıldı · ${ramRes.requestedCount} arka plan uygulaması düzenlendi")
                                        if (ramRes.deltaMb > 0) append(" (+${ramRes.deltaMb} MB)")
                                        if (sustainedOk) append(" · Sürdürülebilir mod aktif")
                                    }
                                } else {
                                    if (capabilities.sustainedPerformanceSupported) {
                                        onToggleSustained(false)
                                        sustainedEnabled = false
                                    }
                                    gamingModeFeedback = "Gaming Mode kapatıldı."
                                }
                            }
                        },
                        onToggleOverlay = { onToggleOverlay(!overlayRunning) },
                        onOpenOverlayPermission = onOpenOverlayPermission,
                        onOpenUsageAccess = { RamAndGameManager.openUsageAccessSettings(activity) },
                        onRequestShizuku = { PrivilegedBridge.requestShizukuPermission() },
                        onOpenSettings = { currentTab = TurboTab.SETTINGS.ordinal },
                        onOpenGames = { currentTab = TurboTab.GAMES.ordinal }
                    )

                    TurboTab.GAMES -> GamesScreen(
                        games = games,
                        allApps = allApps,
                        capabilities = capabilities,
                        settings = appSettings,
                        statusMessage = gameNotice,
                        onToggleAutoCleanRam = { enabled ->
                            TurboPreferences.setAutoCleanRamOnLaunch(activity, enabled)
                            appSettings = appSettings.copy(autoCleanRamOnLaunch = enabled)
                        },
                        onToggleAutoOverlay = { enabled ->
                            TurboPreferences.setAutoOverlayOnLaunch(activity, enabled)
                            appSettings = appSettings.copy(autoOverlayOnLaunch = enabled)
                        },
                        onChangeProfile = { game, mode ->
                            RamAndGameManager.setGameProfile(activity, game.packageName, mode)
                            scope.launch {
                                val appliedCli = withContext(Dispatchers.IO) {
                                    if (capabilities.gameManagerCliSupported) {
                                        PrivilegedBridge.applyGameMode(game.packageName, mode)
                                    } else {
                                        false
                                    }
                                }
                                gameNotice = if (appliedCli) {
                                    "${game.appName} için Android Game Mode '${mode.label}' uygulandı."
                                } else {
                                    "${game.appName} profili '${mode.label}' olarak kaydedildi."
                                }
                                reloadLists()
                            }
                        },
                        onTogglePinGame = { pkg ->
                            RamAndGameManager.togglePinnedGame(activity, pkg)
                            reloadLists()
                        },
                        onLaunchGame = { game, cleanRam, startOverlay ->
                            scope.launch {
                                if (cleanRam) {
                                    val targets = backgroundApps
                                        .map { it.packageName }
                                        .filter { it != game.packageName }
                                    withContext(Dispatchers.IO) {
                                        RamAndGameManager.cleanBackgroundApps(activity, targets, false)
                                    }
                                }
                                if (capabilities.gameManagerCliSupported) {
                                    withContext(Dispatchers.IO) {
                                        PrivilegedBridge.applyGameMode(game.packageName, game.profile)
                                    }
                                }
                                if (capabilities.sustainedPerformanceSupported && game.profile == GameProfileMode.PERFORMANCE) {
                                    sustainedEnabled = onToggleSustained(true)
                                }
                                if (startOverlay) {
                                    onToggleOverlay(true)
                                }
                                val launched = RamAndGameManager.launchGame(activity, game.packageName)
                                gameNotice = if (launched) {
                                    "${game.appName} (${game.profile.label}) başlatılıyor..."
                                } else {
                                    "${game.appName} başlatılamadı."
                                }
                            }
                        }
                    )

                    TurboTab.RAM -> RamManagerScreen(
                        ram = telemetry.ram,
                        capabilities = capabilities,
                        privilege = privilege,
                        apps = backgroundApps,
                        cleanupNotice = ramNotice,
                        onCleanSelected = { packages ->
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    RamAndGameManager.cleanBackgroundApps(
                                        context = activity,
                                        packages = packages,
                                        usePrivilegedForceStopIfAvailable = privilege.hasElevatedTelemetry
                                    )
                                }
                                val diffText = if (res.deltaMb > 0) "+${res.deltaMb} MB açıldı" else "Bellek güncellendi"
                                ramNotice = "${res.requestedCount} uygulama işlendi · $diffText (${res.afterAvailableMb} MB boş)"
                                telemetry = withContext(Dispatchers.IO) {
                                    TelemetryReader.readSnapshot(activity, specs)
                                }
                            }
                        },
                        onOpenAppSettings = { pkg -> RamAndGameManager.openAppDetailsSettings(activity, pkg) },
                        onOpenUsageAccess = { RamAndGameManager.openUsageAccessSettings(activity) },
                        onRefreshApps = { reloadLists() }
                    )

                    TurboTab.MONITORING -> MonitoringScreen(
                        specs = specs,
                        capabilities = capabilities,
                        telemetry = telemetry,
                        privilege = privilege,
                        overlayRunning = overlayRunning,
                        onToggleOverlay = { onToggleOverlay(!overlayRunning) },
                        onOpenSettings = { currentTab = TurboTab.SETTINGS.ordinal }
                    )

                    TurboTab.SETTINGS -> SettingsScreen(
                        specs = specs,
                        capabilities = capabilities,
                        privilege = privilege,
                        settings = appSettings,
                        sustainedEnabled = sustainedEnabled,
                        onChangeTelemetryInterval = { ms ->
                            TurboPreferences.setTelemetryIntervalMs(activity, ms)
                            appSettings = appSettings.copy(telemetryIntervalMs = ms)
                        },
                        onToggleAutoCleanRam = { enabled ->
                            TurboPreferences.setAutoCleanRamOnLaunch(activity, enabled)
                            appSettings = appSettings.copy(autoCleanRamOnLaunch = enabled)
                        },
                        onToggleAutoOverlay = { enabled ->
                            TurboPreferences.setAutoOverlayOnLaunch(activity, enabled)
                            appSettings = appSettings.copy(autoOverlayOnLaunch = enabled)
                        },
                        onToggleSustained = { enabled ->
                            sustainedEnabled = onToggleSustained(enabled) && enabled
                        },
                        onOpenOverlayPermission = onOpenOverlayPermission,
                        onOpenUsageAccess = { RamAndGameManager.openUsageAccessSettings(activity) },
                        onOpenAppSettings = onOpenSelfAppSettings,
                        onRequestShizuku = { PrivilegedBridge.requestShizukuPermission() },
                        onVerifyRoot = {
                            scope.launch(Dispatchers.IO) {
                                PrivilegedBridge.verifyRootAccess()
                            }
                        },
                        onRefreshAll = {
                            specs = DeviceCapabilityDetector.detectDeviceSpecs(activity)
                            PrivilegedBridge.refreshStatus(activity)
                            capabilities = DeviceCapabilityDetector.detectCapabilities(activity, specs, privilege)
                            reloadLists()
                        }
                    )
                }
            }
        }
    }
}
