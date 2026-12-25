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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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

private val Bg = Color(0xFF05040A)
private val Panel = Color(0xFF15101F)
private val Cyan = Color(0xFF20D9F5)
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
    var tab by remember { mutableIntStateOf(0) }
    val power = activity.getSystemService(Context.POWER_SERVICE) as PowerManager
    val supported = remember { Build.VERSION.SDK_INT >= 24 && power.isSustainedPerformanceModeSupported }
    var sustained by remember { mutableStateOf(false) }
    var telemetry by remember { mutableStateOf(readFrequencyTelemetry()) }
    var memory by remember { mutableStateOf(readMemory(activity)) }
    var battery by remember { mutableStateOf(readBatteryTemperature(activity)) }
    var thermal by remember { mutableStateOf(readThermalStatus(activity)) }
    var hz by remember { mutableIntStateOf(activity.windowManager.defaultDisplay.refreshRate.toInt()) }
    val apps = remember {
        @Suppress("DEPRECATION")
        activity.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != activity.packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(activity.packageManager).toString().lowercase(Locale.getDefault()) }
    }
    val prefs = remember { activity.getSharedPreferences("turbox_games", Context.MODE_PRIVATE) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
    LaunchedEffect(Unit) {
        while (true) {
            telemetry = readFrequencyTelemetry(); memory = readMemory(activity)
            battery = readBatteryTemperature(activity); thermal = readThermalStatus(activity)
            hz = activity.windowManager.defaultDisplay.refreshRate.toInt()
            delay(3000)
        }
    }
    val purple = Color(0xFFB026FF); val red = Color(0xFFFF3158)
    val cyan = Color(0xFF20D9F5); val green = Color(0xFF35E58A)
    val muted = Color(0xFFAAA6C3); val bg = Color(0xFF05040A)
    MaterialTheme(colorScheme = darkColorScheme(primary = purple, secondary = red, background = bg, surface = Color(0xFF15101F))) {
        Column(Modifier.fillMaxSize().background(bg)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("T", color = purple, fontSize = 35.sp, fontWeight = FontWeight.Black)
                            Text("urbo", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
                            Text("X", color = red, fontSize = 35.sp, fontWeight = FontWeight.Black)
                        }
                        Text("ANDROID GAMING CENTER · 0.6.1", color = cyan, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Build.MODEL.ifBlank { "Android cihaz" }, color = Color.White, fontSize = 12.sp)
                        Text("Android " + Build.VERSION.RELEASE + " · API " + Build.VERSION.SDK_INT, color = muted, fontSize = 10.sp)
                    }
                }
                when (tab) {
                    0 -> {
                        NeonCard(purple, red) {
                            Text("PERFORMANS MERKEZİ", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                            Text("Oyun deneyimini\nkontrol et.", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column { Text("GERÇEK OYUN FPS", color = muted, fontSize = 10.sp); Text("—", color = purple, fontSize = 52.sp, fontWeight = FontWeight.Black); Text("Sistem erişimi yoksa boş kalır", color = muted, fontSize = 9.sp) }
                                Column(horizontalAlignment = Alignment.End) { Text("EKRAN", color = muted, fontSize = 10.sp); Text(hz.toString() + " Hz", color = cyan, fontSize = 25.sp, fontWeight = FontWeight.Bold); Text("Hz, FPS değildir", color = muted, fontSize = 9.sp) }
                            }
                            Button(onClick = {
                                if (supported) { val next = !sustained; try { activity.window.setSustainedPerformanceMode(next); sustained = next } catch (_: Exception) { sustained = false } }
                            }, enabled = supported, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = purple)) {
                                Text(if (sustained) "OYUN MODU AKTİF · KAPAT" else "OYUN MODUNU ETKİNLEŞTİR", fontWeight = FontWeight.Bold)
                            }
                            Text(if (supported) "Android sürdürülebilir performans isteği; FPS artışı garanti edilmez." else "Bu cihaz bu performans isteğini desteklemiyor.", color = muted, fontSize = 10.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { MetricCard("CPU", telemetry.cpu, purple, Modifier.weight(1f)); MetricCard("GPU", telemetry.gpu, red, Modifier.weight(1f)) }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { MetricCard("RAM", memory, cyan, Modifier.weight(1f)); MetricCard("PİL SICAKLIĞI", battery, red, Modifier.weight(1f)) }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { MetricCard("TERMAL", thermal, green, Modifier.weight(1f)); MetricCard("YENİLEME", hz.toString() + " Hz", cyan, Modifier.weight(1f)) }
                        NeonCard(red, purple) {
                            Text("OYUN KÜTÜPHANESİ", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(apps.size.toString() + " başlatılabilir uygulama bulundu.", color = muted, fontSize = 12.sp)
                            Button(onClick = { tab = 1 }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = red)) { Text("OYUNLARIMA GİT") }
                        }
                        AdSlot()
                    }
                    1 -> {
                        Text("OYUN KÜTÜPHANESİ", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Başlatılabilir uygulamaları aç, yıldızla favorilerine ekle.", color = muted, fontSize = 12.sp)
                        apps.forEach { app ->
                            val pkg = app.activityInfo.packageName
                            NeonCard(purple, red) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(app.loadLabel(activity.packageManager).toString(), color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(pkg, color = muted, fontSize = 9.sp)
                                    }
                                    TextButton(onClick = {
                                        val next = favorites.toMutableSet()
                                        if (!next.add(pkg)) next.remove(pkg)
                                        favorites = next; prefs.edit().putStringSet("favorites", next).apply()
                                    }) { Text(if (pkg in favorites) "★" else "☆", color = Color(0xFFFFC857), fontSize = 22.sp) }
                                    Button(onClick = { try { activity.startActivity(Intent().setClassName(pkg, app.activityInfo.name)) } catch (_: Exception) {} }) { Text("AÇ") }
                                }
                            }
                        }
                        AdSlot()
                    }
                    2 -> {
                        Text("RAM YÖNETİMİ", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        NeonCard(cyan, purple) {
                            Text("KULLANILABİLİR BELLEK", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(memory, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text("Android belleği otomatik yönetir. Uygulamaları zorla kapatmak her zaman performansı artırmaz.", color = muted, fontSize = 12.sp)
                            OutlinedButton(onClick = { memory = readMemory(activity) }, modifier = Modifier.fillMaxWidth()) { Text("YENİLE") }
                        }
                        AdSlot()
                    }
                    3 -> {
                        Text("CANLI İZLEME", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        MetricCard("CPU FREKANSI", telemetry.cpu, purple, Modifier.fillMaxWidth())
                        MetricCard("GPU FREKANSI", telemetry.gpu, red, Modifier.fillMaxWidth())
                        MetricCard("PİL SICAKLIĞI", battery, red, Modifier.fillMaxWidth())
                        MetricCard("ANDROID TERMAL", thermal, green, Modifier.fillMaxWidth())
                        MetricCard("EKRAN YENİLEME", hz.toString() + " Hz", cyan, Modifier.fillMaxWidth())
                        NeonCard(purple, red) {
                            Text("YÜZEN GÖSTERGE", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Gerçek FPS yalnızca sistem sağlarsa gösterilir; ekran Hz ayrı tutulur.", color = muted, fontSize = 12.sp)
                            Button(onClick = onOverlayStart, modifier = Modifier.fillMaxWidth()) { Text("GÖSTERGEYİ BAŞLAT") }
                        }
                        AdSlot()
                    }
                    else -> {
                        Text("AYARLAR", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        NeonCard(purple, red) {
                            Text("SÜRDÜRÜLEBİLİR PERFORMANS", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(if (supported) "Cihaz destekliyor." else "Cihaz desteklemiyor.", color = muted, fontSize = 12.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(if (sustained) "Açık" else "Kapalı", color = Color.White)
                                Switch(checked = sustained, enabled = supported, onCheckedChange = { enabled -> try { activity.window.setSustainedPerformanceMode(enabled); sustained = enabled } catch (_: Exception) { sustained = false } })
                            }
                        }
                        NeonCard(cyan, purple) {
                            Text("SHIZUKU / ROOT", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(shizukuStatus, color = cyan, fontSize = 13.sp)
                            Text("UID: " + (shizukuUid?.toString() ?: "—"), color = muted, fontSize = 11.sp)
                            Button(onClick = onShizukuRequest, modifier = Modifier.fillMaxWidth()) { Text("SHIZUKU İZNİNİ KONTROL ET") }
                        }
                        NeonCard(red, purple) {
                            Text("YÜZEN GÖSTERGE İZNİ", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Diğer uygulamaların üzerinde gösterme izni gerekir.", color = muted, fontSize = 12.sp)
                            Button(onClick = onOverlayStart, modifier = Modifier.fillMaxWidth()) { Text("İZİNİ KONTROL ET") }
                        }
                        AdSlot()
                        Text("TurboX 0.6.1 · Android 8.0+ · API 35 hedefi", color = muted, fontSize = 10.sp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFF100B19)).padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("⌂" to "Ana Sayfa", "🎮" to "Oyunlar", "▦" to "RAM", "▥" to "İzleme", "⚙" to "Ayarlar").forEachIndexed { i, item ->
                    Column(Modifier.weight(1f).clickable { tab = i }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(item.first, color = if (tab == i) purple else muted, fontSize = 21.sp)
                        Text(item.second, color = if (tab == i) Color.White else muted, fontSize = 9.sp, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

@Composable
private fun NeonCard(first: Color, second: Color, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().border(1.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(first, second)), RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF100C18))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
@Composable
private fun MetricCard(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier.border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF100D18))) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable
private fun AdSlot() {
    NeonCard(Color(0xFFFF3158), Color(0xFFB026FF)) {
        Text("REKLAM ALANI", color = Color(0xFFFF8298), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Text("Sponsorlu içerik burada gösterilecek", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("Şimdilik yer tutucu; canlı reklam ağı bağlı değil.", color = Color(0xFFAAA6C3), fontSize = 10.sp)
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
