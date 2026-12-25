package com.turbox.app.data

import android.content.Context

data class TurboAppSettings(
    val telemetryIntervalMs: Long = 2000L,
    val autoCleanRamOnLaunch: Boolean = true,
    val autoOverlayOnLaunch: Boolean = true,
    val globalGamingModeEnabled: Boolean = false
)

object TurboPreferences {
    private const val PREFS_NAME = "turbox_prefs"
    private const val KEY_TELEMETRY_INTERVAL = "telemetry_interval_ms"
    private const val KEY_AUTO_CLEAN_RAM = "auto_clean_ram_launch"
    private const val KEY_AUTO_OVERLAY = "auto_overlay_launch"
    private const val KEY_GLOBAL_GAMING_MODE = "global_gaming_mode"

    fun load(context: Context): TurboAppSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val interval = prefs.getLong(KEY_TELEMETRY_INTERVAL, 2000L).coerceIn(1000L, 5000L)
        return TurboAppSettings(
            telemetryIntervalMs = interval,
            autoCleanRamOnLaunch = prefs.getBoolean(KEY_AUTO_CLEAN_RAM, true),
            autoOverlayOnLaunch = prefs.getBoolean(KEY_AUTO_OVERLAY, true),
            globalGamingModeEnabled = prefs.getBoolean(KEY_GLOBAL_GAMING_MODE, false)
        )
    }

    fun setTelemetryIntervalMs(context: Context, intervalMs: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_TELEMETRY_INTERVAL, intervalMs.coerceIn(1000L, 5000L))
            .apply()
    }

    fun setAutoCleanRamOnLaunch(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_CLEAN_RAM, enabled)
            .apply()
    }

    fun setAutoOverlayOnLaunch(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_OVERLAY, enabled)
            .apply()
    }

    fun setGlobalGamingMode(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GLOBAL_GAMING_MODE, enabled)
            .apply()
    }
}
