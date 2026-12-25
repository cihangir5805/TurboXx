package com.turbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbox.app.BuildConfig
import com.turbox.app.data.CapabilityReport
import com.turbox.app.data.DeviceSpecs
import com.turbox.app.data.PrivilegeStatus
import com.turbox.app.data.RealFpsResult
import com.turbox.app.data.TelemetrySnapshot
import java.util.Locale

@Composable
fun HomeScreen(
    specs: DeviceSpecs,
    capabilities: CapabilityReport,
    telemetry: TelemetrySnapshot,
    privilege: PrivilegeStatus,
    gamingModeEnabled: Boolean,
    gamingModeFeedback: String?,
    sustainedEnabled: Boolean,
    overlayRunning: Boolean,
    onToggleGamingMode: (Boolean) -> Unit,
    onToggleOverlay: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onRequestShizuku: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGames: () -> Unit
) {
    val readableCoreMhz = telemetry.cpuCores.mapNotNull { it.currentMhz }
    val peakCpuMhz = readableCoreMhz.maxOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TurboColors.Bg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Reserved banner placement. Live AdMob serving is not configured here.
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = TurboColors.Surface),
                border = BorderStroke(1.dp, TurboColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "REKLAM ALANI",
                            color = TurboColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Banner yerleşimi · AdMob henüz bağlı değil",
                            color = TurboColors.TextDim,
                            fontSize = 11.sp
                        )
                    }
                    NeonTag("BANNER", TurboColors.NeonPurpleBright)
                }
            }
        }

        // Brand Header with TurboX Logo, Version, and Device Identity
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                TurboColors.NeonPurple.copy(alpha = 0.22f),
                                TurboColors.Charcoal,
                                TurboColors.NeonRed.copy(alpha = 0.16f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                TurboColors.NeonPurple.copy(alpha = 0.55f),
                                TurboColors.NeonRed.copy(alpha = 0.35f)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TurboXLogo(size = 38.dp)
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "TURBOX",
                                        color = TurboColors.TextPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.5.sp
                                    )
                                    NeonTag("v${BuildConfig.VERSION_NAME}", TurboColors.NeonPurpleBright)
                                }
                                Text(
                                    text = "Performans & Telemetri Merkezi",
                                    color = TurboColors.TextMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        if (specs.isOmixDevice) {
                            NeonTag("Omix A15", TurboColors.Cyan)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${specs.brand.uppercase()} ${specs.model}".trim(),
                                color = TurboColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Android ${specs.androidVersion} (API ${specs.sdkInt}) · ${specs.socModel}",
                                color = TurboColors.TextMuted,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        NeonTag(
                            text = when {
                                privilege.shizukuUserServiceBound -> "Shizuku"
                                privilege.rootVerified -> "Root"
                                else -> "Standart"
                            },
                            color = if (privilege.hasElevatedTelemetry) TurboColors.Cyan else TurboColors.TextMuted
                        )
                    }
                }
            }
        }

        // Prominent Gaming Mode Control Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = TurboColors.Surface),
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        if (gamingModeEnabled) {
                            listOf(TurboColors.NeonRed, TurboColors.NeonPurple)
                        } else {
                            listOf(TurboColors.NeonPurple.copy(alpha = 0.6f), TurboColors.BorderSubtle)
                        }
                    )
                )
            ) {
                Column(
                    modifier = Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "GAMING MODE",
                                    color = if (gamingModeEnabled) TurboColors.NeonRed else TurboColors.NeonPurpleBright,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.2.sp
                                )
                                NeonTag(
                                    text = if (gamingModeEnabled) "AKTİF" else "HAZIR",
                                    color = if (gamingModeEnabled) TurboColors.NeonRed else TurboColors.TextMuted
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (capabilities.sustainedPerformanceSupported) {
                                    "Termal denge + arka plan RAM düzeni + yüzen gösterge"
                                } else {
                                    "Güvenli arka plan RAM düzeni + yüzen gösterge"
                                },
                                color = TurboColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = gamingModeEnabled,
                            onCheckedChange = onToggleGamingMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = TurboColors.NeonRed,
                                uncheckedThumbColor = TurboColors.TextMuted,
                                uncheckedTrackColor = TurboColors.SurfaceElevated
                            )
                        )
                    }

                    gamingModeFeedback?.let { msg ->
                        Text(
                            text = msg,
                            color = TurboColors.Cyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenGames,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TurboColors.NeonPurple,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Oyun Başlat", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onToggleOverlay,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (overlayRunning) TurboColors.NeonRed else TurboColors.NeonPurple.copy(alpha = 0.55f)
                            )
                        ) {
                            Text(
                                text = if (overlayRunning) "HUD Kapat" else "Yüzen HUD",
                                color = if (overlayRunning) TurboColors.NeonRed else TurboColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (sustainedEnabled) {
                        Text(
                            text = "Sürdürülebilir performans modu açık (uzun seans kararlılığı için; tepe FPS garantisi vermez).",
                            color = TurboColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        if (telemetry.thermal.isPowerSaveMode) {
            item {
                TurboCard(title = "Pil Tasarrufu Açık", accent = TurboColors.NeonRed) {
                    Text(
                        text = "Android Pil Tasarrufu aktif. İşlemci ve ekran yenileme hızı sistem tarafından sınırlandırılabilir.",
                        color = TurboColors.TextPrimary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Responsive 2-Column Hardware Grid: CPU & GPU
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactStatCard(
                    title = "CPU",
                    accent = TurboColors.NeonPurple,
                    primaryValue = when {
                        peakCpuMhz != null -> "$peakCpuMhz MHz"
                        telemetry.cpuLoadPercent != null -> "%${telemetry.cpuLoadPercent}"
                        else -> "${specs.cpuCoreCount} Çekirdek"
                    },
                    secondaryLine = buildString {
                        append(specs.socModel)
                        telemetry.cpuLoadPercent?.let { append(" · %$it yük") }
                    },
                    footer = if (!capabilities.cpuFreqReadable && !capabilities.cpuLoadReadable) {
                        "Kernel sysfs erişimi kısıtlı"
                    } else {
                        "${readableCoreMhz.size}/${specs.cpuCoreCount} çekirdek okunuyor"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                CompactStatCard(
                    title = "GPU",
                    accent = TurboColors.NeonRed,
                    primaryValue = telemetry.gpu.currentFreqMhz?.let { "$it MHz" }
                        ?: telemetry.gpu.loadPercent?.let { "%$it" }
                        ?: specs.gpuVendor,
                    secondaryLine = specs.gpuRenderer,
                    footer = when {
                        telemetry.gpu.loadPercent != null -> "GPU yükü: %${telemetry.gpu.loadPercent}"
                        capabilities.gpuFreqReadable -> "Canlı frekans aktif"
                        else -> "Frekans node'u kapalı"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Responsive 2-Column Grid: RAM & Thermal/Battery
        item {
            val ram = telemetry.ram
            val temp = telemetry.thermal.batteryTempCelsius
            val thermalAccent = when {
                temp != null && temp >= 42f -> TurboColors.NeonRed
                temp != null && temp >= 38f -> TurboColors.Amber
                else -> TurboColors.Cyan
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = TurboColors.Surface),
                    border = BorderStroke(1.dp, TurboColors.NeonPurple.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "RAM KULLANIMI",
                            color = TurboColors.NeonPurpleBright,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "%${ram.usedPercent}",
                            color = TurboColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        NeonProgressBar(ram.usedPercent / 100f)
                        Text(
                            text = "${ram.availableMb} MB boş / ${ram.totalMb} MB",
                            color = TurboColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                CompactStatCard(
                    title = "PİL & TERMAL",
                    accent = thermalAccent,
                    primaryValue = temp?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Bilinmiyor",
                    secondaryLine = telemetry.thermal.androidThermalLabel ?: "Termal API yok",
                    footer = "Isınma koruması aktif",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Responsive 2-Column Grid: Refresh Rate & Real FPS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactStatCard(
                    title = "EKRAN HZ",
                    accent = TurboColors.Cyan,
                    primaryValue = "${telemetry.refreshRateHz} Hz",
                    secondaryLine = if (capabilities.multiRefreshRateSupported) {
                        specs.supportedRefreshRatesHz.joinToString("/") { "${it}Hz" }
                    } else {
                        "Sabit yenileme hızı"
                    },
                    footer = "Ekran yenileme (FPS değil)",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                val fpsVal = telemetry.realFps
                CompactStatCard(
                    title = "GERÇEK FPS",
                    accent = if (fpsVal is RealFpsResult.Measured) TurboColors.Emerald else TurboColors.NeonRed,
                    primaryValue = when (fpsVal) {
                        is RealFpsResult.Measured -> String.format(Locale.US, "%.1f", fpsVal.fps)
                        is RealFpsResult.Unavailable -> "Yok"
                    },
                    secondaryLine = when (fpsVal) {
                        is RealFpsResult.Measured -> "${fpsVal.source} · ${fpsVal.packageName}"
                        is RealFpsResult.Unavailable -> if (capabilities.realGameFpsSupported) {
                            "Aktif oyun bekleniyor"
                        } else {
                            "Shizuku / Root gerekli"
                        }
                    },
                    footer = if (capabilities.realGameFpsSupported) {
                        "Kare telemetrisi hazır"
                    } else {
                        "Sahte FPS gösterilmez"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Clear Status Indicators for Unavailable Permissions & Unsupported Features
        item {
            TurboCard(
                title = "İzinler & Sistem Durumu",
                accent = TurboColors.NeonPurple,
                trailingBadge = "Teşhis"
            ) {
                PermissionStatusRow(
                    label = "Üstte Gösterme İzni (HUD)",
                    granted = capabilities.overlayGranted,
                    actionText = "İzin Ver",
                    onAction = onOpenOverlayPermission
                )
                PermissionStatusRow(
                    label = "Kullanım Erişimi (Arka Plan)",
                    granted = capabilities.usageStatsGranted,
                    actionText = "Ayarları Aç",
                    onAction = onOpenUsageAccess
                )
                PermissionStatusRow(
                    label = "Shizuku / Root Kare Verisi",
                    granted = capabilities.realGameFpsSupported,
                    actionText = if (privilege.shizukuInstalled) "Bağla" else "Rehber",
                    onAction = {
                        if (privilege.shizukuRunning) onRequestShizuku() else onOpenSettings()
                    }
                )

                val unsupportedNotes = buildList {
                    if (!capabilities.sustainedPerformanceSupported) add("Sürdürülebilir Performans")
                    if (!capabilities.cpuFreqReadable) add("CPU sysfs frekansı")
                    if (!capabilities.gpuFreqReadable) add("GPU sysfs frekansı")
                    if (!capabilities.thermalHeadroomSupported) add("Thermal Headroom API")
                }
                if (unsupportedNotes.isNotEmpty()) {
                    Text(
                        text = "Cihaz/kernel tarafından sunulmayanlar: ${unsupportedNotes.joinToString(", ")}.",
                        color = TurboColors.TextDim,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStatCard(
    title: String,
    accent: Color,
    primaryValue: String,
    secondaryLine: String,
    footer: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = TurboColors.Surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = title,
                color = accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = primaryValue,
                color = TurboColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = secondaryLine,
                color = TurboColors.TextMuted,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f, fill = true))
            Text(
                text = footer,
                color = TurboColors.TextDim,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    actionText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = TurboColors.TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (granted) "Etkin" else "İzin verilmedi / Kullanılamıyor",
                color = if (granted) TurboColors.Emerald else TurboColors.NeonRed,
                fontSize = 11.sp
            )
        }
        if (!granted) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, TurboColors.NeonPurple.copy(alpha = 0.6f))
            ) {
                Text(actionText, fontSize = 11.sp, color = TurboColors.NeonPurpleBright)
            }
        } else {
            NeonTag("Hazır", TurboColors.Emerald)
        }
    }
}
