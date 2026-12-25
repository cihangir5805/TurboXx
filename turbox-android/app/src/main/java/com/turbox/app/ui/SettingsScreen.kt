package com.turbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbox.app.BuildConfig
import com.turbox.app.data.CapabilityReport
import com.turbox.app.data.DeviceSpecs
import com.turbox.app.data.PrivilegeStatus
import com.turbox.app.data.TurboAppSettings

@Composable
fun SettingsScreen(
    specs: DeviceSpecs,
    capabilities: CapabilityReport,
    privilege: PrivilegeStatus,
    settings: TurboAppSettings,
    sustainedEnabled: Boolean,
    onChangeTelemetryInterval: (Long) -> Unit,
    onToggleAutoCleanRam: (Boolean) -> Unit,
    onToggleAutoOverlay: (Boolean) -> Unit,
    onToggleSustained: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRequestShizuku: () -> Unit,
    onVerifyRoot: () -> Unit,
    onRefreshAll: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TurboColors.Bg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Preferences & Telemetry Interval
        item {
            TurboCard(
                title = "Uygulama Ayarları",
                accent = TurboColors.NeonPurple,
                trailingBadge = "v${BuildConfig.VERSION_NAME}"
            ) {
                Text(
                    text = "Canlı Telemetri Yenileme Sıklığı",
                    color = TurboColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1000L to "1 sn", 2000L to "2 sn", 3000L to "3 sn", 5000L to "5 sn").forEach { (ms, label) ->
                        FilterChip(
                            selected = settings.telemetryIntervalMs == ms,
                            onClick = { onChangeTelemetryInterval(ms) },
                            label = { Text(label, fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TurboColors.NeonPurple.copy(alpha = 0.24f),
                                selectedLabelColor = Color.White,
                                labelColor = TurboColors.TextMuted
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Oyun açılışında RAM temizliği", color = TurboColors.TextPrimary, fontSize = 12.5.sp)
                    Switch(
                        checked = settings.autoCleanRamOnLaunch,
                        onCheckedChange = onToggleAutoCleanRam,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = TurboColors.NeonPurple
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Oyun açılışında yüzen HUD başlat", color = TurboColors.TextPrimary, fontSize = 12.5.sp)
                    Switch(
                        checked = settings.autoOverlayOnLaunch,
                        onCheckedChange = onToggleAutoOverlay,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = TurboColors.NeonRed
                        )
                    )
                }

                if (capabilities.sustainedPerformanceSupported) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sürdürülebilir Performans Modu", color = TurboColors.TextPrimary, fontSize = 12.5.sp)
                            Text("Cihaz termal kararlılık isteği", color = TurboColors.TextDim, fontSize = 11.sp)
                        }
                        Switch(
                            checked = sustainedEnabled,
                            onCheckedChange = onToggleSustained,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = TurboColors.Cyan
                            )
                        )
                    }
                }
            }
        }

        // Permissions Center
        item {
            TurboCard(title = "İzin Yönetimi", accent = TurboColors.Cyan) {
                SettingActionLine(
                    title = "Diğer Uygulamaların Üzerinde Göster",
                    status = if (capabilities.overlayGranted) "İzin verildi" else "Gerekli (Yüzen HUD)",
                    granted = capabilities.overlayGranted,
                    onClick = onOpenOverlayPermission
                )
                SettingActionLine(
                    title = "Kullanım Erişimi",
                    status = if (capabilities.usageStatsGranted) "İzin verildi" else "İsteğe bağlı (RAM sıralaması)",
                    granted = capabilities.usageStatsGranted,
                    onClick = onOpenUsageAccess
                )
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("TurboX Sistem Uygulama Ayarlarını Aç", fontSize = 12.sp)
                }
            }
        }

        // Shizuku Guide & Controls
        item {
            TurboCard(
                title = "Shizuku Kurulumu (Rootsuz)",
                accent = TurboColors.NeonPurple,
                trailingBadge = if (privilege.shizukuUserServiceBound) "Bağlı" else "ADB"
            ) {
                Text(
                    text = "Omix O1 Icon (Android 15) ve Android 11+ cihazlarda bilgisayarsız kurulum:",
                    color = TurboColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                GuideStep("1", "Shizuku uygulamasını yükleyin.")
                GuideStep("2", "Geliştirici Seçenekleri > Kablosuz Hata Ayıklama'yı açın.")
                GuideStep("3", "Shizuku içinden eşleştirme ile servisi başlatın.")
                GuideStep("4", "Aşağıdaki düğmeyle TurboX'a izin verin (Gerçek FPS & Game Mode CLI açılır).")

                Button(
                    onClick = onRequestShizuku,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TurboColors.NeonPurple,
                        contentColor = Color.White
                    )
                ) {
                    Text("Shizuku İzni İste / Kontrol Et", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            }
        }

        // Root Setup & Safety Policy
        item {
            TurboCard(
                title = "Root Erişimi & Güvenlik",
                accent = TurboColors.NeonRed,
                trailingBadge = when {
                    privilege.rootVerified -> "Root Aktif"
                    privilege.suBinaryPresent -> "su Algılandı"
                    else -> "Root Yok"
                }
            ) {
                Text(
                    text = "Root (Magisk/KernelSU) garanti ve bankacılık/anti-cheat uyumluluğunu etkileyebilir. TurboX yalnızca güvenli okuma (FPS, /proc/stat, Game Mode CLI, force-stop) işlemlerini kullanır.",
                    color = TurboColors.TextMuted,
                    fontSize = 12.sp
                )
                Text(
                    text = "Isınma koruması kapatılmaz, işlemciye rastgele frekans yazılmaz, anti-cheat aşılmaz.",
                    color = TurboColors.TextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                if (privilege.suBinaryPresent) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onVerifyRoot,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, TurboColors.NeonRed.copy(alpha = 0.6f))
                        ) {
                            Text("Root Doğrula", color = TurboColors.NeonRed, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onRefreshAll,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Yenile", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Hardware Capability Matrix
        item {
            TurboCard(
                title = "Cihaz Uyumluluk Matrisi",
                accent = TurboColors.Cyan,
                trailingBadge = "${specs.model}"
            ) {
                CapabilityStatus("Sürdürülebilir Performans", capabilities.sustainedPerformanceSupported)
                CapabilityStatus("Android Termal API", capabilities.thermalStatusApiSupported)
                CapabilityStatus("Thermal Headroom API", capabilities.thermalHeadroomSupported)
                CapabilityStatus("Çoklu Ekran Hz", capabilities.multiRefreshRateSupported)
                CapabilityStatus("CPU sysfs Frekansı", capabilities.cpuFreqReadable)
                CapabilityStatus("CPU /proc/stat Yük", capabilities.cpuLoadReadable)
                CapabilityStatus("GPU sysfs Frekansı", capabilities.gpuFreqReadable)
                CapabilityStatus("GPU Yük Yüzdesi", capabilities.gpuLoadReadable)
                CapabilityStatus("ZRAM / Swap", capabilities.zramReadable)
                CapabilityStatus("Gerçek Oyun FPS", capabilities.realGameFpsSupported)
                CapabilityStatus("Game Mode CLI", capabilities.gameManagerCliSupported)
            }
        }

        // About
        item {
            TurboCard(title = "TurboX Hakkında", accent = TurboColors.BorderSubtle) {
                MetricRow("Sürüm", "${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})")
                MetricRow("Uyumluluk", "Android 8.0+ (API 26–35)")
                MetricRow("Güvenlik Yaması", specs.securityPatch)
            }
        }
    }
}

@Composable
private fun SettingActionLine(
    title: String,
    status: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TurboColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            Text(
                text = status,
                color = if (granted) TurboColors.Emerald else TurboColors.NeonRed,
                fontSize = 11.sp
            )
        }
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(if (granted) "Kontrol" else "Aç", fontSize = 11.sp)
        }
    }
}

@Composable
private fun GuideStep(num: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NeonTag(num, TurboColors.NeonPurpleBright)
        Text(
            text = text,
            color = TurboColors.TextMuted,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CapabilityStatus(label: String, supported: Boolean) {
    MetricRow(
        label = label,
        value = if (supported) "Destekleniyor" else "Desteklenmiyor",
        valueColor = if (supported) TurboColors.Emerald else TurboColors.TextDim
    )
}
