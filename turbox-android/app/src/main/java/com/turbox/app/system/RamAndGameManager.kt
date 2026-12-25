package com.turbox.app.system

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.turbox.app.data.BackgroundAppInfo
import com.turbox.app.data.GameAppInfo
import com.turbox.app.data.GameProfileMode
import java.util.concurrent.TimeUnit

object RamAndGameManager {

    private const val PREFS_NAME = "turbox_prefs"
    private const val KEY_PINNED_GAMES = "pinned_games"
    private const val KEY_PROFILE_PREFIX = "game_profile_"
    private const val KEY_ACTIVE_GAME = "active_target_game"

    private val protectedSystemKeywords = setOf(
        "com.turbox.app",
        "moe.shizuku.privileged.api",
        "com.android.systemui",
        "com.android.settings",
        "com.google.android.gms"
    )

    fun getDiscoveredAndPinnedGames(context: Context): List<GameAppInfo> {
        val pm = context.packageManager
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pinned = prefs.getStringSet(KEY_PINNED_GAMES, emptySet()) ?: emptySet()

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val result = mutableListOf<GameAppInfo>()

        for (ri in resolveInfos) {
            val appInfo = ri.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val systemGame = isSystemDetectedGame(appInfo)
            val userPinned = pkg in pinned
            if (systemGame || userPinned) {
                val label = ri.loadLabel(pm)?.toString()?.ifBlank { pkg } ?: pkg
                val profile = GameProfileMode.fromId(prefs.getString("$KEY_PROFILE_PREFIX$pkg", null))
                result.add(
                    GameAppInfo(
                        packageName = pkg,
                        appName = label,
                        isSystemDetectedGame = systemGame,
                        isUserPinned = userPinned,
                        profile = profile
                    )
                )
            }
        }

        return result.sortedBy { it.appName.lowercase() }
    }

    fun getAllLaunchableApps(context: Context): List<GameAppInfo> {
        val pm = context.packageManager
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pinned = prefs.getStringSet(KEY_PINNED_GAMES, emptySet()) ?: emptySet()

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val seen = HashSet<String>()
        return resolveInfos.mapNotNull { ri ->
            val appInfo = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
            val pkg = appInfo.packageName ?: return@mapNotNull null
            if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
            val label = ri.loadLabel(pm)?.toString()?.ifBlank { pkg } ?: pkg
            val profile = GameProfileMode.fromId(prefs.getString("$KEY_PROFILE_PREFIX$pkg", null))
            GameAppInfo(
                packageName = pkg,
                appName = label,
                isSystemDetectedGame = isSystemDetectedGame(appInfo),
                isUserPinned = pkg in pinned,
                profile = profile
            )
        }.sortedBy { it.appName.lowercase() }
    }

    fun togglePinnedGame(context: Context, packageName: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_PINNED_GAMES, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (packageName in current) current.remove(packageName) else current.add(packageName)
        prefs.edit().putStringSet(KEY_PINNED_GAMES, current).apply()
    }

    fun setGameProfile(context: Context, packageName: String, mode: GameProfileMode) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("$KEY_PROFILE_PREFIX$packageName", mode.id).apply()
    }

    fun setActiveTargetGame(context: Context, packageName: String?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ACTIVE_GAME, packageName).apply()
    }

    fun getActiveTargetGame(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_ACTIVE_GAME, null)
    }

    fun getManageableBackgroundApps(context: Context): List<BackgroundAppInfo> {
        val pm = context.packageManager
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val imePackages = imm?.enabledInputMethodList?.map { it.packageName }?.toSet() ?: emptySet()

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val defaultLauncher = pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName

        val usageByPackage = readRecentUsageMinutes(context)

        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }

        return apps.mapNotNull { appInfo ->
            val pkg = appInfo.packageName ?: return@mapNotNull null
            if (pkg in protectedSystemKeywords || pkg in imePackages || pkg == defaultLauncher) {
                return@mapNotNull null
            }
            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (isSystemApp) return@mapNotNull null

            val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: return@mapNotNull null
            if (launchIntent.component == null) return@mapNotNull null

            val label = pm.getApplicationLabel(appInfo)?.toString()?.ifBlank { pkg } ?: pkg
            val lastUsedMin = usageByPackage[pkg]
            BackgroundAppInfo(
                packageName = pkg,
                appName = label,
                lastUsedMinutesAgo = lastUsedMin,
                isGame = isSystemDetectedGame(appInfo)
            )
        }.sortedWith(
            compareBy<BackgroundAppInfo> { it.lastUsedMinutesAgo ?: Long.MAX_VALUE }
                .thenBy { it.appName.lowercase() }
        )
    }

    data class RamCleanupResult(
        val requestedCount: Int,
        val beforeAvailableMb: Long,
        val afterAvailableMb: Long,
        val usedPrivilegedForceStop: Boolean
    ) {
        val deltaMb: Long get() = afterAvailableMb - beforeAvailableMb
    }

    fun cleanBackgroundApps(
        context: Context,
        packages: List<String>,
        usePrivilegedForceStopIfAvailable: Boolean
    ): RamCleanupResult {
        val beforeMb = TelemetryReader.readRamInfo(context).availableMb
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        var usedPrivileged = false

        packages.forEach { pkg ->
            if (pkg !in protectedSystemKeywords) {
                if (usePrivilegedForceStopIfAvailable && PrivilegedBridge.status.value.hasElevatedTelemetry) {
                    if (PrivilegedBridge.forceStopApp(pkg)) {
                        usedPrivileged = true
                    }
                }
                try {
                    activityManager.killBackgroundProcesses(pkg)
                } catch (_: Exception) {
                }
            }
        }

        val afterMb = TelemetryReader.readRamInfo(context).availableMb
        return RamCleanupResult(
            requestedCount = packages.size,
            beforeAvailableMb = beforeMb,
            afterAvailableMb = afterMb,
            usedPrivilegedForceStop = usedPrivileged
        )
    }

    fun openAppDetailsSettings(context: Context, packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun launchGame(context: Context, packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        setActiveTargetGame(context, packageName)
        context.startActivity(launchIntent)
        return true
    }

    private fun readRecentUsageMinutes(context: Context): Map<String, Long> {
        if (!DeviceCapabilityDetector.hasUsageStatsPermission(context)) return emptyMap()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
            val now = System.currentTimeMillis()
            val start = now - TimeUnit.HOURS.toMillis(12)
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now) ?: return emptyMap()
            val map = HashMap<String, Long>()
            for (item in stats) {
                if (item.lastTimeUsed <= 0L) continue
                val minsAgo = ((now - item.lastTimeUsed) / 60_000L).coerceAtLeast(0L)
                val prev = map[item.packageName]
                if (prev == null || minsAgo < prev) {
                    map[item.packageName] = minsAgo
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun isSystemDetectedGame(appInfo: ApplicationInfo): Boolean {
        if (appInfo.category == ApplicationInfo.CATEGORY_GAME) return true
        @Suppress("DEPRECATION")
        return (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
    }
}
