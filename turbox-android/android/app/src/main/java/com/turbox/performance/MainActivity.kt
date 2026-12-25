package com.turbox.performance

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

private val Bg = Color(0xFF080B14)
private val Panel = Color(0xFF172238)
private val Cyan = Color(0xFF43E2D3)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TurboXApp() }
    }
}

@Composable
private fun TurboXApp() {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val memory = remember(refresh) { readMemory(context) }
    val batteryTemp = remember(refresh) { readBatteryTemperature(context) }
    val thermal = remember(refresh) { readThermalStatus(context) }
    val refreshRate = remember(refresh) { readRefreshRate(context) }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Cyan,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Column(
            Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("TURBOX", color = Cyan, fontSize = 14.sp)
            Text("Performans merkezi", style = MaterialTheme.typography.headlineMedium)
            Text("Cihaz durumunu izle. Desteklenmeyen ayarları zorlamaz.", color = Color.LightGray)
            InfoCard("Bellek", memory)
            InfoCard("Pil sıcaklığı", batteryTemp)
            InfoCard("Android termal durumu", thermal)
            InfoCard("Ekran yenileme hızı", refreshRate)
            InfoCard("CPU / GPU frekansı", "Bu cihazda güvenli ve doğrulanmış erişim henüz eklenmedi.")
            Button(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) {
                Text("Durumu yenile")
            }
            Text("Oyun FPS bilgisi her Android cihazında üçüncü taraf uygulamalara açık değildir. Bu sürüm gerçek oyun FPS'i veya CPU overclock'u yapmaz.", color = Color.LightGray, fontSize = 12.sp)
            Text("Root / Shizuku: Bu başlangıç sürümünde yalnızca bilgilendirme vardır; henüz yetki isteği veya sistem değişikliği yapılmaz.", color = Color.LightGray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun InfoCard(title: String, value: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, color = Cyan, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(7.dp))
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private fun readMemory(context: Context): String {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val info = ActivityManager.MemoryInfo()
    manager.getMemoryInfo(info)
    val total = info.totalMem / (1024 * 1024)
    val available = info.availMem / (1024 * 1024)
    return "$available MB kullanılabilir / $total MB toplam"
}

private fun readBatteryTemperature(context: Context): String {
    val intent = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
    val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    return if (tenths >= 0) String.format(Locale.getDefault(), "%.1f °C (pil)", tenths / 10f) else "Veri alınamadı"
}

private fun readThermalStatus(context: Context): String {
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (android.os.Build.VERSION.SDK_INT < 29) return "Bu Android sürümünde desteklenmiyor"
    return when (power.currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE -> "Normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "Hafif"
        PowerManager.THERMAL_STATUS_MODERATE -> "Orta"
        PowerManager.THERMAL_STATUS_SEVERE -> "Yüksek"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Kritik"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Acil"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Kapanma seviyesi"
        else -> "Bilinmiyor"
    }
}

@Suppress("DEPRECATION")
private fun readRefreshRate(context: Context): String {
    val activity = context as? Activity ?: return "Okunamadı"
    val rate = activity.windowManager.defaultDisplay.refreshRate
    return String.format(Locale.getDefault(), "%.0f Hz (ekran yenileme; oyun FPS'i değil)", rate)
}
