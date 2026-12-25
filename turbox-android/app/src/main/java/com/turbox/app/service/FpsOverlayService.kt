package com.turbox.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.turbox.app.data.RealFpsResult
import com.turbox.app.system.DeviceCapabilityDetector
import com.turbox.app.system.PrivilegedBridge
import com.turbox.app.system.RamAndGameManager
import com.turbox.app.system.TelemetryReader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class FpsOverlayService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var windowManager: WindowManager

    private var rootContainer: LinearLayout? = null
    private var bodyTextView: TextView? = null
    private var toggleButton: TextView? = null
    private var isCollapsed = false

    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f

    private val refreshTask = object : Runnable {
        override fun run() {
            val intervalMs = com.turbox.app.data.TurboPreferences.load(this@FpsOverlayService).telemetryIntervalMs
            worker.execute {
                val text = buildOverlayText()
                mainHandler.post {
                    bodyTextView?.text = text
                }
            }
            mainHandler.postDelayed(this, intervalMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        showOverlay()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "TurboX Yüzen Gösterge",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Oyun sırasında ekran yenileme, sıcaklık ve desteklenen telemetriyi gösterir."
        }
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("TurboX oyun göstergesi aktif")
            .setContentText("Yüzen pencereyi sürükleyebilir veya ✕ ile kapatabilirsiniz.")
            .setOngoing(true)
            .build()
    }

    private fun buildOverlayText(): String {
        val specs = DeviceCapabilityDetector.detectDeviceSpecs(this)
        val privilege = PrivilegedBridge.status.value
        val targetGame = RamAndGameManager.getActiveTargetGame(this)
        val realFps = if (privilege.hasElevatedTelemetry) {
            PrivilegedBridge.measureRealGameFps(targetGame)
        } else {
            RealFpsResult.Unavailable("Yetki yok")
        }
        val snapshot = TelemetryReader.readSnapshot(this, specs, realFps = realFps)

        val lines = mutableListOf<String>()

        // Never fake FPS or mislabel Hz as FPS
        if (privilege.hasElevatedTelemetry) {
            when (realFps) {
                is RealFpsResult.Measured -> {
                    lines.add(String.format(Locale.US, "FPS: %.1f (%s)", realFps.fps, realFps.source))
                }
                is RealFpsResult.Unavailable -> {
                    lines.add("FPS: Oyun bekleniyor")
                }
            }
        }

        lines.add("EKRAN: ${snapshot.refreshRateHz} Hz")
        lines.add("RAM BOŞ: ${snapshot.ram.availableMb} MB")

        snapshot.thermal.batteryTempCelsius?.let { temp ->
            val thermalTag = snapshot.thermal.androidThermalLabel?.let { " · $it" }.orEmpty()
            lines.add(String.format(Locale.US, "ISI: %.1f °C%s", temp, thermalTag))
        }

        val maxCoreMhz = snapshot.cpuCores.mapNotNull { it.currentMhz }.maxOrNull()
        if (maxCoreMhz != null) {
            val loadStr = snapshot.cpuLoadPercent?.let { " · %$it" }.orEmpty()
            lines.add("CPU: $maxCoreMhz MHz$loadStr")
        }

        snapshot.gpu.currentFreqMhz?.let { gpuMhz ->
            val loadStr = snapshot.gpu.loadPercent?.let { " · %$it" }.orEmpty()
            lines.add("GPU: $gpuMhz MHz$loadStr")
        }

        return lines.joinToString("\n")
    }

    private fun showOverlay() {
        val density = resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).roundToInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(8), dp(11), dp(9))
            background = GradientDrawable().apply {
                setColor(Color.argb(235, 11, 13, 20))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(168, 85, 247))
            }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleView = TextView(this).apply {
            text = "TURBOX"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(192, 132, 252))
            setPadding(0, 0, dp(10), 0)
        }

        val bodyView = TextView(this).apply {
            text = "Telemetri okunuyor..."
            textSize = 11.5f
            setTextColor(Color.WHITE)
            setPadding(0, dp(4), 0, 0)
            setLineSpacing(dp(2).toFloat(), 1f)
        }

        val collapseBtn = TextView(this).apply {
            text = "–"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(148, 163, 184))
            setPadding(dp(6), 0, dp(6), 0)
            setOnClickListener {
                isCollapsed = !isCollapsed
                bodyView.visibility = if (isCollapsed) View.GONE else View.VISIBLE
                text = if (isCollapsed) "+" else "–"
            }
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(255, 46, 84))
            setPadding(dp(6), 0, 0, 0)
            setOnClickListener {
                stopSelf()
            }
        }

        header.addView(titleView)
        header.addView(collapseBtn)
        header.addView(closeBtn)
        container.addView(header)
        container.addView(bodyView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12)
            y = dp(90)
        }

        container.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    val p = view.layoutParams as WindowManager.LayoutParams
                    startX = p.x
                    startY = p.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val p = view.layoutParams as WindowManager.LayoutParams
                    p.x = startX - (event.rawX - touchX).toInt()
                    p.y = startY + (event.rawY - touchY).toInt()
                    try {
                        windowManager.updateViewLayout(view, p)
                    } catch (_: Exception) {
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(container, params)
            rootContainer = container
            bodyTextView = bodyView
            toggleButton = collapseBtn
            mainHandler.post(refreshTask)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        _isRunning.value = false
        mainHandler.removeCallbacks(refreshTask)
        rootContainer?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootContainer = null
        bodyTextView = null
        toggleButton = null
        worker.shutdownNow()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "turbox_overlay"
        private const val NOTIFICATION_ID = 42

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
