package com.turbox.app

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku
import java.io.File
import java.util.Locale

private val Bg = Color(0xFF080D18)
private val Panel = Color(0xFF141F32)
private val Cyan = Color(0xFF43E2D3)
private val Muted = Color(0xFF9BA9C0)
private const val SHIZUKU_REQUEST_CODE = 7102

class MainActivity : ComponentActivity() {
    private val shizukuState = mutableStateOf("Kontrol edilmedi")
    private val shizukuUid = mutableStateOf<Int?>(null)
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_REQUEST_CODE) refreshShizukuState()
    }
    private val binderListener = Shizuku.OnBinderReceivedListener { refreshShizukuState() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener { refreshShizukuState() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        refreshShizukuState()
        setContent { TurboXApp(this, shizukuState.value, shizukuUid.value, ::requestShizukuPermission, ::startFpsOverlay) }
    }

    override fun onResume() {
        super.onResume()
        refreshShizukuState()
    }

    override fun onDestroy() {
        try {
            if (Build.VERSION.SDK_INT >= 24) window.setSustainedPerformanceMode(false)
        } catch (_: Exception) { }
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        super.onDestroy()
    }

    private fun startFpsOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val serviceIntent = Intent(this, FpsOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent) else startService(serviceIntent)
    }

    private fun requestShizukuPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                shizukuState.value = "Shizuku servisi çalışmıyor"
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refreshShizukuState()
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                shizukuState.value = "İzin reddedilmiş; Shizuku içinden kontrol et"
            } else {
                Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
            }
        } catch (_: Exception) {
            shizukuState.value = "Shizuku kullanılamıyor"
        }
    }

    private fun refreshShizukuState() {
        try {
            if (!Shizuku.pingBinder()) {
                shizukuState.value = "Bağlı değil"
                shizukuUid.value = null
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                val uid = Shizuku.getUid()
                shizukuUid.value = uid
                shizukuState.value = when (uid) {
                    0 -> "Bağlı · Root"
                    2000 -> "Bağlı · ADB"
                    else -> "Bağlı · UID $uid"
                }
            } else {
                shizukuUid.value = null
                shizukuState.value = "Servis açık · izin bekleniyor"
            }
        } catch (_: Exception) {
            shizukuState.value = "Durum okunamadı"
            shizukuUid.value = null
        }
    }
}

@Composable
private fun TurboXApp(activity: Activity, shizukuStatus: String, shizukuUid: Int?, onShizukuRequest: () -> Unit, onOverlayStart: () -> Unit) {
    var before by remember { mutableStateOf("") }
    var after by remember { mutableStateOf("") }
    val power = activity.getSystemService(Context.POWER_SERVICE) as PowerManager
    val sustainedSupported = remember { Build.VERSION.SDK_INT >= 24 && power.isSustainedPerformanceModeSupported }
    var sustained by remember { mutableStateOf(false) }
    var telemetry by remember { mutableStateOf(readFrequencyTelemetry()) }
    val memory = remember { readMemory(activity) }
    val batteryTemp = remember { readBatteryTemperature(activity) }
    val thermal = remember { readThermalStatus(activity) }
    val refresh = remember { activity.windowManager.defaultDisplay.refreshRate.toInt().toString() }
    val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.ifBlank { "Bilinmiyor" } else "Android tarafından sunulmuyor"

    LaunchedEffect(Unit) {
        while (true) {
            telemetry = readFrequencyTelemetry()
            delay(3000)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Bg, surface = Panel, onPrimary = Bg)) {
        Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("TURBOX", color = Cyan, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Text("Oyun performans merkezi", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Önce ölç. Sonra güvenli ayarları dene.", color = Muted)
            InfoCard("Cihaz durumu") {
                InfoLine("Android", Build.VERSION.RELEASE)
                InfoLine("İşlemci modeli", soc)
                InfoLine("Bellek boşta", memory)
                InfoLine("Pil sıcaklığı", batteryTemp)
                InfoLine("Termal durum", thermal)
                InfoLine("Ekran yenileme", "$refresh Hz")
            }
            InfoCard("Sürdürülebilir performans") {
                Text(if (sustainedSupported) "Cihaz bu Android performans isteğini destekliyor." else "Bu cihaz Android sürekli performans isteğini desteklemiyor.", color = Muted, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (sustained) "Mod açık" else "Mod kapalı", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = sustained,
                        enabled = sustainedSupported,
                        onCheckedChange = { enabled ->
                            try {
                                activity.window.setSustainedPerformanceMode(enabled)
                                sustained = enabled
                            } catch (_: Exception) {
                                sustained = false
                            }
                        }
                    )
                }
                Text("Bu mod daha yüksek tepe FPS garantisi vermez; uzun süreli performansın daha tutarlı olmasını hedefler.", color = Muted, fontSize = 12.sp)
            }
            InfoCard("Shizuku / Root bağlantısı") {
                InfoLine("Bağlantı", shizukuStatus)
                InfoLine("Yetki kimliği", shizukuUid?.toString() ?: "—")
                Button(onClick = onShizukuRequest, modifier = Modifier.fillMaxWidth()) { Text("Shizuku iznini kontrol et / iste") }
                Text("UID 0 root, UID 2000 ADB anlamına gelir. Bu sürüm bağlantı ve izin durumunu doğrular; ayrıcalıklı ayar komutu çalıştırmaz.", color = Muted, fontSize = 12.sp)
            }
            InfoCard("Canlı oyun göstergesi") {
                Text("Küçük pencere diğer uygulamaların üzerinde kalır. Tek dokunuşla kapatabilirsin.", color = Muted, fontSize = 13.sp)
                Button(onClick = onOverlayStart, modifier = Modifier.fillMaxWidth()) { Text("Yüzen göstergeyi başlat") }
                Text("Not: Pencere ekranın yenileme hızını canlı gösterir. Gerçek oyun FPS bilgisi Android tarafından açılmıyorsa FPS alanı — görünür; yenileme hızı FPS diye sunulmaz.", color = Muted, fontSize = 12.sp)
            }
            InfoCard("CPU / GPU telemetrisi") {
                InfoLine("CPU frekansı", telemetry.cpu)
                InfoLine("GPU frekansı", telemetry.gpu)
                Text("Yalnızca cihazın uygulamaya okunabilir olarak sunduğu bilgiler gösterilir. Okunamayan değerler tahmin edilmez.", color = Muted, fontSize = 12.sp)
            }
            InfoCard("FPS karşılaştırması") {
                Text("Aynı oyun, aynı grafik ayarı ve benzer sıcaklıkta ölçtüğün değerleri gir.", color = Muted, fontSize = 13.sp)
                OutlinedTextField(value = before, onValueChange = { before = it.filter(Char::isDigit).take(3) }, label = { Text("Önceki FPS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = after, onValueChange = { after = it.filter(Char::isDigit).take(3) }, label = { Text("Sonraki FPS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                val delta = (after.toIntOrNull() ?: 0) - (before.toIntOrNull() ?: 0)
                if (before.isNotBlank() && after.isNotBlank()) Text("Fark: ${if (delta > 0) "+" else ""}$delta FPS", color = if (delta > 0) Cyan else Color.White, fontWeight = FontWeight.Bold)
                Text("Bu manuel testtir. Android, başka bir oyunun gerçek FPS bilgisini her cihazda üçüncü taraf uygulamalara açmaz; bu nedenle sahte otomatik FPS değeri göstermiyoruz.", color = Muted, fontSize = 12.sp)
            }
            InfoCard("Güvenlik") {
                Text("TurboX frekans sınırlarını zorlamaz ve termal korumayı kapatmaz. CPU/GPU ayarı yalnızca üreticinin güvenli, belgelenmiş arayüzü doğrulanırsa eklenebilir.", color = Muted, fontSize = 13.sp)
            }
            Text("TurboX 0.5.1 · Android 8.0+", color = Muted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** Lightweight overlay: refresh rate is shown separately, never mislabeled as game FPS. */
class FpsOverlayService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var windowManager: WindowManager
    private var overlay: TextView? = null
    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f
    private val refreshTask = object : Runnable {
        override fun run() {
            val hz = try { windowManager.defaultDisplay.refreshRate.toInt() } catch (_: Exception) { 0 }
            overlay?.text = "OYUN FPS: —\nEKRAN: " + (if (hz > 0) "$hz Hz" else "—") + "\nKapatmak için dokun"
            handler.postDelayed(this, 2500L)
        }
    }
    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "TurboX yüzen gösterge", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        val notification = builder.setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("TurboX göstergesi açık")
            .setContentText("Kapatmak için ekrandaki yüzen pencereye dokun.")
            .setOngoing(true).build()
        startForeground(NOTIFICATION_ID, notification)
        showOverlay()
    }
    private fun showOverlay() {
        val view = TextView(this).apply {
            text = "OYUN FPS: —\nEKRAN: ölçülüyor\nKapatmak için dokun"
            textSize = 12f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(14, 10, 14, 10)
            background = GradientDrawable().apply {
                setColor(android.graphics.Color.argb(225, 12, 24, 42))
                cornerRadius = 22f
                setStroke(2, android.graphics.Color.rgb(67, 226, 211))
            }
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = (v.layoutParams as WindowManager.LayoutParams).x
                        startY = (v.layoutParams as WindowManager.LayoutParams).y
                        touchX = event.rawX; touchY = event.rawY; true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val p = v.layoutParams as WindowManager.LayoutParams
                        p.x = startX - (event.rawX - touchX).toInt()
                        p.y = startY + (event.rawY - touchY).toInt()
                        try { windowManager.updateViewLayout(v, p) } catch (_: Exception) { }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (kotlin.math.abs(event.rawX - touchX) < 8 && kotlin.math.abs(event.rawY - touchY) < 8) stopSelf()
                        true
                    }
                    else -> true
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 16; y = 140 }
        try { windowManager.addView(view, params); overlay = view; handler.post(refreshTask) }
        catch (_: Exception) { stopSelf() }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY
    override fun onDestroy() {
        handler.removeCallbacks(refreshTask)
        overlay?.let { try { windowManager.removeView(it) } catch (_: Exception) { } }
        overlay = null
        stopForeground(true)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object { private const val CHANNEL_ID = "turbox_overlay"; private const val NOTIFICATION_ID = 42 }
}

private data class FrequencyTelemetry(val cpu: String, val gpu: String)

private fun readFrequencyTelemetry(): FrequencyTelemetry {
    val cpuPaths = listOf(
        "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq",
        "/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_cur_freq"
    )
    val cpu = cpuPaths.firstNotNullOfOrNull { path ->
        try {
            val value = File(path).takeIf { it.canRead() }?.readText()?.trim()?.toLongOrNull()
            if (value != null && value > 0) String.format(Locale.US, "%.0f MHz", value / 1000.0) else null
        } catch (_: Exception) { null }
    } ?: "Erişilemiyor"
    val gpuPaths = listOf(
        "/sys/class/kgsl/kgsl-3d0/gpuclk",
        "/sys/class/devfreq/gpu/cur_freq",
        "/sys/devices/platform/gpu/devfreq/gpu/cur_freq"
    )
    val gpu = gpuPaths.firstNotNullOfOrNull { path ->
        try {
            val value = File(path).takeIf { it.canRead() }?.readText()?.trim()?.toLongOrNull()
            if (value != null && value > 0) String.format(Locale.US, "%.0f MHz", value / 1_000_000.0) else null
        } catch (_: Exception) { null }
    } ?: "Erişilemiyor"
    return FrequencyTelemetry(cpu, gpu)
}

@Composable
private fun InfoCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(title, color = Cyan, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun readMemory(context: Context): String {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val info = ActivityManager.MemoryInfo()
    manager.getMemoryInfo(info)
    return "${info.availMem / (1024 * 1024)} MB boş"
}

private fun readBatteryTemperature(context: Context): String {
    val battery = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
    val raw = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    return if (raw > 0) "%.1f °C".format(Locale.US, raw / 10f) else "Bilinmiyor"
}

private fun readThermalStatus(context: Context): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "Bu Android sürümünde yok"
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return when (power.currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE -> "Normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "Hafif"
        PowerManager.THERMAL_STATUS_MODERATE -> "Orta"
        PowerManager.THERMAL_STATUS_SEVERE -> "Yüksek"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Kritik"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Acil"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Kapanma riski"
        else -> "Bilinmiyor"
    }
}
