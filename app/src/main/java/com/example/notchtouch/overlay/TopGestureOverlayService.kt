package com.example.notchtouch.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import androidx.core.app.NotificationCompat
import com.example.notchtouch.MainActivity
import com.example.notchtouch.R
import com.example.notchtouch.domain.AppSettings
import com.example.notchtouch.domain.GestureType
import com.example.notchtouch.domain.SettingsRepository
import com.example.notchtouch.engine.ActionExecutor
import com.example.notchtouch.engine.TopGestureDetector
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class TopGestureOverlayService : Service(), android.hardware.SensorEventListener {
    @Inject lateinit var repository: SettingsRepository
    @Inject lateinit var areaResolver: TopAreaResolver
    @Inject lateinit var actionExecutor: ActionExecutor

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var gestureView: View? = null
    private var pillView: LinearLayout? = null
    private var pillTextView: TextView? = null
    private var pillHideRunnable: Runnable? = null
    private var clockJob: kotlinx.coroutines.Job? = null
    private var clockView: TextView? = null
    private var settings: AppSettings = AppSettings()
    private var appProfiles: List<com.example.notchtouch.domain.AppGestureProfile> = emptyList()
    private var detector: TopGestureDetector? = null
    
    private var sensorManager: android.hardware.SensorManager? = null
    private var proximitySensor: android.hardware.Sensor? = null
    private var isPocketed = false

    private val mediaApps = setOf(
        "com.google.android.youtube", "com.instagram.android", "com.spotify.music",
        "com.ss.android.ugc.trill", "com.zhiliaoapp.musically", "com.netflix.mediaclient",
        "com.facebook.katana", "com.google.android.apps.youtube.music", "com.twitter.android"
    )

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager
        proximitySensor = sensorManager?.getDefaultSensor(android.hardware.Sensor.TYPE_PROXIMITY)

        // Wire macro provider so ActionExecutor can run macros
        actionExecutor.macroProvider = { id -> settings.macros.firstOrNull { it.id == id } }

        startForeground(NOTIFICATION_ID, foregroundNotification())
        _isRunning.value = true
        scope.launch {
            repository.settings.collectLatest { s ->
                val oldPocket = settings.smart.pocketProtection
                settings = s
                if (s.smart.pocketProtection != oldPocket) {
                    togglePocketSensor(s.smart.pocketProtection)
                }
                updateOverlay(s)
            }
        }
        scope.launch {
            repository.appProfiles.collectLatest { profiles ->
                appProfiles = profiles
            }
        }
    }

    private fun togglePocketSensor(enabled: Boolean) {
        if (enabled) {
            sensorManager?.registerListener(this, proximitySensor, android.hardware.SensorManager.SENSOR_DELAY_NORMAL)
        } else {
            sensorManager?.unregisterListener(this)
            isPocketed = false
        }
    }

    override fun onSensorChanged(event: android.hardware.SensorEvent?) {
        if (event?.sensor?.type == android.hardware.Sensor.TYPE_PROXIMITY) {
            isPocketed = event.values[0] < (proximitySensor?.maximumRange ?: 5f)
        }
    }

    override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateOverlay(settings)
    }

    override fun onDestroy() {
        removePill()
        removeOverlay()
        _isRunning.value = false
        scope.cancel()
        super.onDestroy()
    }

    private fun updateOverlay(s: AppSettings) {
        android.util.Log.d("TopGestureOverlay", "updateOverlay: enabled=${s.area.enabled}, guide=${s.area.showGuide}")
        removeOverlay()
        if (!s.area.enabled) return
        
        if (!android.provider.Settings.canDrawOverlays(this)) {
            android.util.Log.e("TopGestureOverlay", "Permission Missing: canDrawOverlays is false")
            return
        }

        val enabledGestures = GestureType.entries.toSet()

        detector = TopGestureDetector(
            context = this,
            sensitivity = s.area.sensitivity,
            longPressMs = s.area.longPressMs.toLong(),
            doubleTapSpeedMs = s.area.doubleTapSpeedMs.toLong(),
            swipeThresholdDp = s.area.swipeThresholdDp.toFloat(),
            enabledGestures = enabledGestures,
            onGesture = ::onGestureDetected,
            onDebugInfo = { msg -> android.util.Log.d("TopGestureEngine", msg) }
        )

        val view = FrameLayout(this).apply {
            if (s.area.showGuide || s.area.alphaPercent > 0 || s.area.showClock) {
                val alphaVal = if (s.area.showGuide) 180 else (s.area.alphaPercent * 2.55f).toInt()
                
                // Add a child view that actually draws the guide/background
                addView(View(this@TopGestureOverlayService).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                    background = GradientDrawable().apply {
                        val density = resources.displayMetrics.density
                        when (s.area.shape) {
                            com.example.notchtouch.domain.GestureAreaShape.Pill -> {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = (s.area.heightDp * density) / 2f
                            }
                            com.example.notchtouch.domain.GestureAreaShape.Circle -> {
                                shape = GradientDrawable.OVAL
                            }
                        }

                        android.util.Log.d("TopGestureOverlay", "Applied shape: ${s.area.shape}, radius=$cornerRadius")
                        
                        // Priority: Clock Background -> Guide/Alpha
                        if (s.area.showClock && s.area.clockBackgroundColor != 0) {
                            setColor(s.area.clockBackgroundColor)
                        } else if (s.area.showGuide || s.area.alphaPercent > 0) {
                            val color = if (s.area.showGuide) Color.argb(alphaVal, 216, 180, 106) else Color.argb(alphaVal, 0, 0, 0)
                            setColor(color)
                        } else {
                            setColor(Color.TRANSPARENT)
                        }
                    }
                })
            } else {
                setBackgroundColor(Color.TRANSPARENT)
            }

            if (s.area.showClock) {
                val clock = TextView(this@TopGestureOverlayService).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                    setTextColor(s.area.clockColor)
                    textSize = 12f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                }
                clockView = clock
                addView(clock)
                startClockUpdates()
            } else {
                clockView = null
                stopClockUpdates()
            }
            android.util.Log.d("TopGestureOverlay", "Overlay updated: showGuide=${s.area.showGuide}")
            
            setOnApplyWindowInsetsListener { _, insets: WindowInsets -> resizeForCurrentArea(this); insets }
            setOnTouchListener { _, event ->
                detector?.onTouch(event) == true
            }
        }
        gestureView = view

        val area = areaResolver.resolve(this, view, s.area)
        val params = WindowManager.LayoutParams(
            area.widthPx, area.heightPx,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = area.gravity
            x = area.xOffsetPx
            y = s.area.verticalOffsetDp.dpToPx()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        android.util.Log.d("TopGestureOverlay", "Adding view to WindowManager: ${area.widthPx}x${area.heightPx} at ${area.xOffsetPx},${s.area.verticalOffsetDp.dpToPx()}")
        runCatching { 
            windowManager?.addView(view, params) 
        }.onFailure {
            android.util.Log.e("TopGestureOverlay", "Failed to add view", it)
        }
    }

    private fun startClockUpdates() {
        clockJob?.cancel()
        clockJob = scope.launch {
            while (true) {
                updateClockTime()
                kotlinx.coroutines.delay(10000)
            }
        }
    }

    private fun stopClockUpdates() {
        clockJob?.cancel()
        clockJob = null
    }

    private fun updateClockTime() {
        val clock = clockView ?: return
        val now = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        clock.text = now
    }

    private fun resizeForCurrentArea(view: View) {
        val area = areaResolver.resolve(this, view, settings.area)
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        params.width = area.widthPx; params.height = area.heightPx
        params.x = area.xOffsetPx; params.gravity = area.gravity
        runCatching { windowManager?.updateViewLayout(view, params) }
    }

    private fun removeOverlay() {
        detector?.destroy()
        detector = null
        gestureView?.let { runCatching { windowManager?.removeView(it) } }
        gestureView = null
    }

    private fun onGestureDetected(gesture: GestureType) {
        if (isPocketed && settings.smart.pocketProtection) return

        val foregroundPkg = com.example.notchtouch.accessibility.AccessibilityActionBridge.foregroundPackage

        // Gaming Mode logic
        if (settings.smart.gamingMode) {
            if (foregroundPkg.contains("game", ignoreCase = true) ||
                foregroundPkg.contains("tencent", ignoreCase = true) ||
                foregroundPkg.contains("unity", ignoreCase = true)) return
        }

        // Battery Saver logic
        val batteryManager = getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager
        val batteryLevel = batteryManager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val isLowBattery = batteryLevel < 20
        val effectiveHaptics = settings.area.haptics && (!isLowBattery || !settings.smart.batterySaverMode)

        val profile = appProfiles.firstOrNull { it.packageName == foregroundPkg }

        val action = when {
            profile != null && !profile.enabled -> return
            profile != null -> {
                val cfg = profile.mappings.configFor(gesture)
                if (!cfg.enabled) return
                cfg.action
            }
            else -> {
                val cfg = settings.mappings.configFor(gesture)
                if (!cfg.enabled) return
                cfg.action
            }
        }

        // Music Mode
        if (settings.smart.musicMode && (gesture == GestureType.SwipeLeft || gesture == GestureType.SwipeRight)) {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            if (audioManager.isMusicActive) {
                val musicAction = if (gesture == GestureType.SwipeLeft)
                    com.example.notchtouch.domain.GestureAction(com.example.notchtouch.domain.ActionType.MediaPrevious)
                else
                    com.example.notchtouch.domain.GestureAction(com.example.notchtouch.domain.ActionType.MediaNext)
                if (effectiveHaptics) vibrate(settings.area.hapticIntensity)
                if (settings.smart.dynamicIslandPill) showPill(gesture, musicAction.displayTitle)
                actionExecutor.execute(musicAction)
                return
            }
        }

        if (effectiveHaptics) vibrate(settings.area.hapticIntensity)
        if (settings.area.visualFeedback) gestureView?.let { flashFeedback(it) }
        if (settings.smart.dynamicIslandPill) showPill(gesture, action.displayTitle)
        actionExecutor.execute(action)
    }

    // ─── Dynamic Island Pill ──────────────────────────────────────────────────
    private fun createPillView() {
        if (pillView != null) return
        val density = resources.displayMetrics.density

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding((14 * density).toInt(), (8 * density).toInt(), (18 * density).toInt(), (8 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 40 * density
                setColor(0xF0111318.toInt())
                setStroke((1.2 * density).toInt(), 0xFFD8B46A.toInt())
            }
            elevation = 24 * density
            alpha = 0f
            scaleX = 0.4f
            scaleY = 0.4f
        }

        val emojiText = TextView(this).apply {
            textSize = 16f
            setPadding(0, 0, (8 * density).toInt(), 0)
        }

        val label = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFF4F0E8.toInt())
            maxLines = 1
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        pillTextView = label

        pill.addView(emojiText)
        pill.addView(label)
        pillView = pill

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (8 * density).toInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching { windowManager?.addView(pill, params) }
    }

    private fun showPill(gesture: GestureType, actionTitle: String) {
        createPillView()
        val pill = pillView ?: return

        // Set emoji icon by gesture
        val emoji = when (gesture) {
            GestureType.SingleTap   -> "👆"
            GestureType.DoubleTap   -> "⚡"
            GestureType.SwipeLeft   -> "⬅️"
            GestureType.SwipeRight  -> "➡️"
            GestureType.LongPress   -> "🔄"
        }
        (pill.getChildAt(0) as? TextView)?.text = emoji
        pillTextView?.text = actionTitle

        // Cancel any pending hide
        pillHideRunnable?.let { pill.removeCallbacks(it) }

        // Animate in: scale + fade
        pill.animate().cancel()
        pill.alpha = 0f; pill.scaleX = 0.5f; pill.scaleY = 0.5f
        pill.animate()
            .alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(220)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.5f))
            .start()

        // Auto-hide after 1.8s
        val hideRunnable = Runnable {
            pill.animate()
                .alpha(0f).scaleX(0.6f).scaleY(0.6f)
                .setDuration(280)
                .setInterpolator(android.view.animation.AccelerateInterpolator())
                .start()
        }
        pillHideRunnable = hideRunnable
        pill.postDelayed(hideRunnable, 1800)
    }

    private fun removePill() {
        pillHideRunnable?.let { pillView?.removeCallbacks(it) }
        pillView?.let { runCatching { windowManager?.removeView(it) } }
        pillView = null
        pillTextView = null
    }

    private fun flashFeedback(view: View) {
        view.setBackgroundColor(0x33D8B46A)
        view.animate().alpha(0.35f).setDuration(60).withEndAction {
            view.animate().alpha(1f).setDuration(120).withEndAction {
                view.setBackgroundColor(Color.TRANSPARENT)
            }.start()
        }.start()
    }

    private fun vibrate(intensity: Int) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION") getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val amplitude = (intensity * 2.55f).toInt().coerceIn(1, 255)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(18, amplitude))
        } else {
            @Suppress("DEPRECATION") vibrator.vibrate(18)
        }
    }

    private fun overlayType() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun Int.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()

    private fun foregroundNotification(): android.app.Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "Gesture overlay", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1,
            Intent(this, TopGestureOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Top Gesture Controller")
            .setContentText("Gesture area is active — tap to configure.")
            .setContentIntent(open)
            .addAction(R.mipmap.ic_launcher, "Stop", stop)
            .setOngoing(true).setSilent(true).build()
    }

    companion object {
        const val ACTION_STOP = "com.example.notchtouch.action.STOP_OVERLAY"
        private const val CHANNEL_ID = "top_gesture_overlay"
        private const val NOTIFICATION_ID = 41
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
