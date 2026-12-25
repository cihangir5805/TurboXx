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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbox.app.data.CapabilityReport
import com.turbox.app.data.DeviceSpecs
import com.turbox.app.data.PrivilegeStatus
import com.turbox.app.data.RealFpsResult
import com.turbox.app.data.TelemetrySnapshot
import java.util.Locale

@Composable
fun MonitoringScreen(
    specs: DeviceSpecs,
    capabilities: CapabilityReport,
    telemetry: TelemetrySnapshot,
    privilege: PrivilegeStatus,
    overlayRunning: Boolean,
    onToggleOverlay: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var beforeFps by remember { mutableStateOf("") }
    var afterFps by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TurboColors.Bg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Floating Overlay Quick Control
        item {
            TurboCard(
                title = "Yüzen Oyun Göstergesi (HUD)",
                accent = if (overlayRunning) TurboColors.NeonRed else TurboColors.NeonPurple,
                trailingBadge = if (overlayRunning) "Çalışıyor" else "Kapalı"
            ) {
                Text(
                    text = "Sürüklenebilir gösterge oyunların üzerinde ekran yenileme hızı, boş RAM, pil sıcaklığı ve yetki varsa gerçek kare verisini gösterir.",
                    color = TurboColors.TextMuted,
                    fontSize = 12.sp
                )
                Button(
                    onClick = onToggleOverlay,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (overlayRunning) TurboColors.NeonRed else TurboColors.NeonPurple,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = if (overlayRunning) "Yüzen Göstergeyi Durdur" else "Yüzen Göstergeyi Başlat",
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!capabilities.overlayGranted) {
                    Text(
                        text = "Başlatıldığında 'Diğer uygulamaların üzerinde göster' izni istenecektir.",
                        color = TurboColors.Amber,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // Real Game FPS Measurement Card
        item {
            TurboCard(
                title = "Gerçek Oyun FPS Ölçümü",
                accent = if (capabilities.realGameFpsSupported) TurboColors.Cyan else TurboColors.NeonRed,
                trailingBadge = if (capabilities.realGameFpsSupported) "Aktif" else "Kısıtlı"
            ) {
                if (capabilities.realGameFpsSupported) {
                    when (val fps = telemetry.realFps) {
                        is RealFpsResult.Measured -> {
                            MetricRow("Ölçülen FPS", String.format(Locale.US, "%.1f FPS", fps.fps), TurboColors.Cyan)
                            MetricRow("Ortalama Kare Süresi", String.format(Locale.US, "%.1f ms", fps.frameTimeMs))
                            fps.jankPercent?.let { jank ->
                                MetricRow("Takılma Oranı (Jank)", String.format(Locale.US, "%.1f%%", jank))
                            }
                            MetricRow("Kaynak", fps.source)
                            MetricRow("Hedef Paket", fps.packageName)
                        }
                        is RealFpsResult.Unavailable -> {
                            Text(fps.reason, color = TurboColors.TextMuted, fontSize = 12.5.sp)
                        }
                    }
                } else {
                    Text(
                        text = capabilities.realGameFpsReason,
                        color = TurboColors.TextMuted,
                        fontSize = 12.sp
                    )
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TurboColors.NeonPurple.copy(alpha = 0.5f))
                    ) {
                        Text("Shizuku / Root Kurulumunu Aç", color = TurboColors.NeonPurpleBright, fontSize = 12.sp)
                    }
                }
            }
        }

        // CPU Live Per-Core Monitoring
        item {
            val readableCores = telemetry.cpuCores.filter { it.currentMhz != null }
            TurboCard(
                title = "CPU Çekirdek İzleme",
                accent = TurboColors.NeonPurple,
                trailingBadge = telemetry.cpuLoadPercent?.let { "%$it Yük" }
                    ?: "${readableCores.size}/${specs.cpuCoreCount} Çekirdek"
            ) {
                MetricRow("İşlemci / Mimari", "${specs.socModel} (${specs.cpuAbi})")
                telemetry.cpuLoadPercent?.let { load ->
                    MetricRow("Toplam CPU Kullanımı", "%$load", TurboColors.Cyan)
                    NeonProgressBar(load / 100f)
                }
                if (readableCores.isEmpty()) {
                    Text(
                        text = "Bu Android sürümünde / çekirdekte CPU frekans düğümleri (cpufreq) uygulama erişimine kapalı. Eksik değerler tahmin edilmez.",
                        color = TurboColors.TextMuted,
                        fontSize = 12.sp
                    )
                } else {
                    readableCores.forEach { core ->
                        val cur = core.currentMhz ?: return@forEach
                        val maxText = core.maxMhz?.let { " / $it MHz" }.orEmpty()
                        val gov = core.governor?.let { " · $it" }.orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MetricRow("Çekirdek ${core.coreIndex}$gov", "$cur MHz$maxText")
                            core.ratio?.let { NeonProgressBar(it) }
                        }
                    }
                }
                if (!capabilities.cpuLoadReadable && !privilege.hasElevatedTelemetry) {
                    Text(
                        text = "Android 8+ SELinux nedeniyle /proc/stat yalnızca Shizuku veya Root ile okunabilir.",
                        color = TurboColors.TextDim,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // GPU Telemetry
        item {
            TurboCard(
                title = "GPU Telemetrisi",
                accent = TurboColors.NeonRed,
                trailingBadge = specs.gpuVendor
            ) {
                MetricRow("GPU Modeli", specs.gpuRenderer)
                MetricRow("Grafik API", specs.gpuGlVersion)
                if (capabilities.gpuFreqReadable) {
                    telemetry.gpu.currentFreqMhz?.let { mhz ->
                        MetricRow("GPU Frekansı", "$mhz MHz", TurboColors.Cyan)
                    }
                } else {
                    MetricRow("GPU Frekansı", "Kernel tarafından gizli", TurboColors.TextDim)
                }
                if (capabilities.gpuLoadReadable) {
                    telemetry.gpu.loadPercent?.let { load ->
                        MetricRow("GPU Kullanımı", "%$load", TurboColors.NeonPurpleBright)
                        NeonProgressBar(load / 100f, TurboColors.NeonPurple, TurboColors.NeonRed)
                    }
                }
            }
        }

        // Thermal & Display Refresh Modes
        item {
            TurboCard(
                title = "Termal Durum & Ekran Yenileme",
                accent = TurboColors.Cyan,
                trailingBadge = "${telemetry.refreshRateHz} Hz"
            ) {
                MetricRow("Ekran Yenileme Hızı", "${telemetry.refreshRateHz} Hz (Oyun FPS değil)", TurboColors.Cyan)
                if (capabilities.multiRefreshRateSupported) {
                    MetricRow(
                        "Desteklenen Modlar",
                        specs.supportedRefreshRatesHz.joinToString(" / ") { "$it Hz" }
                    )
                }
                telemetry.thermal.batteryTempCelsius?.let { temp ->
                    val tempColor = when {
                        temp >= 42f -> TurboColors.NeonRed
                        temp >= 38f -> TurboColors.Amber
                        else -> TurboColors.Emerald
                    }
                    MetricRow("Pil Sıcaklığı", String.format(Locale.US, "%.1f °C", temp), tempColor)
                }
                telemetry.thermal.androidThermalLabel?.let { label ->
                    MetricRow("Android Termal Seviye", label)
                }
                telemetry.thermal.thermalHeadroom?.let { headroom ->
                    MetricRow("Termal Pay (Headroom)", String.format(Locale.US, "%.0f%%", headroom * 100f))
                }
                MetricRow("Pil Tasarrufu", if (telemetry.thermal.isPowerSaveMode) "Açık" else "Kapalı")
            }
        }

        // Manual Before/After FPS Benchmark
        item {
            TurboCard(title = "Manuel FPS Karşılaştırması", accent = TurboColors.NeonPurple) {
                Text(
                    text = "Aynı oyun, grafik ayarı ve sıcaklıkta ölçtüğünüz gerçek değerleri kıyaslayın.",
                    color = TurboColors.TextMuted,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = beforeFps,
                        onValueChange = { beforeFps = it.filter(Char::isDigit).take(3) },
                        label = { Text("Önceki FPS") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = afterFps,
                        onValueChange = { afterFps = it.filter(Char::isDigit).take(3) },
                        label = { Text("Sonraki FPS") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                val b = beforeFps.toIntOrNull()
                val a = afterFps.toIntOrNull()
                if (b != null && a != null) {
                    val delta = a - b
                    val sign = if (delta > 0) "+" else ""
                    Text(
                        text = "Fark: $sign$delta FPS",
                        color = when {
                            delta > 0 -> TurboColors.Emerald
                            delta < 0 -> TurboColors.NeonRed
                            else -> TurboColors.TextPrimary
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
