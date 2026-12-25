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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbox.app.data.BackgroundAppInfo
import com.turbox.app.data.CapabilityReport
import com.turbox.app.data.PrivilegeStatus
import com.turbox.app.data.RamInfo

@Composable
fun RamManagerScreen(
    ram: RamInfo,
    capabilities: CapabilityReport,
    privilege: PrivilegeStatus,
    apps: List<BackgroundAppInfo>,
    cleanupNotice: String?,
    onCleanSelected: (List<String>) -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onRefreshApps: () -> Unit
) {
    var selectedPackages by remember(apps) {
        mutableStateOf(apps.filter { !it.isGame }.map { it.packageName }.toSet())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TurboColors.Bg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TurboCard(
                title = "RAM & Arka Plan Yönetimi",
                accent = TurboColors.NeonPurple,
                trailingBadge = "${ram.availableMb} MB Boş"
            ) {
                MetricRow("Toplam RAM", "${ram.totalMb} MB")
                MetricRow("Kullanılan RAM", "${ram.usedMb} MB (%${ram.usedPercent})")
                NeonProgressBar(ram.usedPercent / 100f)
                if (capabilities.zramReadable && ram.swapTotalMb != null && ram.swapFreeMb != null) {
                    MetricRow("ZRAM / Takas", "${ram.swapFreeMb} MB boş / ${ram.swapTotalMb} MB")
                }

                Text(
                    text = if (privilege.hasElevatedTelemetry) {
                        "Shizuku/Root aktif: Seçili uygulamalar için güvenli arka plan temizliği ve force-stop uygulanabilir."
                    } else {
                        "Standart mod: Android'in izin verdiği arka plan süreçleri temizlenir. Tam durdurma için Shizuku veya Uygulama Ayarları kullanılabilir."
                    },
                    color = TurboColors.TextMuted,
                    fontSize = 11.5.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onCleanSelected(selectedPackages.toList()) },
                        enabled = selectedPackages.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TurboColors.NeonRed,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Temizle (${selectedPackages.size})", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    OutlinedButton(
                        onClick = onRefreshApps,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, TurboColors.NeonPurple.copy(alpha = 0.5f))
                    ) {
                        Text("Yenile", color = TurboColors.NeonPurpleBright, fontSize = 12.5.sp)
                    }
                }

                cleanupNotice?.let { notice ->
                    Text(notice, color = TurboColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (!capabilities.usageStatsGranted) {
            item {
                TurboCard(title = "Kullanım Erişimi Eksik", accent = TurboColors.Amber) {
                    Text(
                        text = "Son kullanılan uygulamaları en üste sıralamak için Kullanım Erişimi izni verebilirsiniz.",
                        color = TurboColors.TextMuted,
                        fontSize = 12.sp
                    )
                    OutlinedButton(
                        onClick = onOpenUsageAccess,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Kullanım Erişimi Ayarlarını Aç", color = TurboColors.Amber, fontSize = 12.sp)
                    }
                }
            }
        }

        items(apps, key = { it.packageName }) { app ->
            val checked = app.packageName in selectedPackages
            TurboCard(accent = if (checked) TurboColors.NeonPurple else TurboColors.BorderSubtle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedPackages = if (isChecked) {
                                    selectedPackages + app.packageName
                                } else {
                                    selectedPackages - app.packageName
                                }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = TurboColors.NeonPurple,
                                checkmarkColor = Color.White
                            )
                        )
                        Column {
                            Text(
                                text = app.appName,
                                color = TurboColors.TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val usageText = app.lastUsedMinutesAgo?.let { mins ->
                                if (mins == 0L) "Az önce kullanıldı" else "$mins dk önce"
                            } ?: app.packageName
                            Text(
                                text = usageText,
                                color = TurboColors.TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onOpenAppSettings(app.packageName) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Ayar", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
