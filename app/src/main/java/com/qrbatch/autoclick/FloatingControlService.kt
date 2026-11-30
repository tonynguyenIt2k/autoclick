package com.qrbatch.autoclick

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FloatingControlService : Service(), AutoClickAccessibilityService.StatusListener {

    companion object {
        @Volatile
        var isOverlayActive: Boolean = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private var controlBar: LinearLayout? = null
    private var statusText: TextView? = null
    private var playPauseBtn: TextView? = null
    private var toggleVisBtn: TextView? = null
    private var markersVisible = true

    private data class MarkerEntry(
        val view: TargetMarkerView,
        val params: WindowManager.LayoutParams,
        val point: TapPoint
    )

    private val markers = mutableListOf<MarkerEntry>()

    override fun onCreate() {
        super.onCreate()
        isOverlayActive = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        rebuildMarkers()
        createControlBar()
        AutoClickAccessibilityService.statusListener = this
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isOverlayActive = false
        AutoClickAccessibilityService.instance?.stopClicking()
        AutoClickAccessibilityService.statusListener = null
        controlBar?.let { runCatching { windowManager.removeView(it) } }
        clearMarkers()
        super.onDestroy()
    }

    override fun onProgress(running: Boolean, completed: Int, total: Int) {
        statusText?.text = "$completed/$total"
        playPauseBtn?.apply {
            text = if (running) "Dừng" else "Chạy"
            background = makeRoundedBg(
                colorHex = if (running) "#D97706" else "#2563EB",
                radiusDp = 10f
            )
        }
        setMarkersClickThrough(running)
    }

    private fun setMarkersClickThrough(clickThrough: Boolean) {
        markers.forEach { entry ->
            entry.params.flags = if (clickThrough) {
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            } else {
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            }
            entry.view.alpha = if (clickThrough) 0.45f else 1f
            runCatching { windowManager.updateViewLayout(entry.view, entry.params) }
        }
    }

    private fun startForegroundNotification() {
        val channelId = "qrbatch_autoclick_overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "QRBatch Auto Click",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notification = builder
            .setContentTitle("QRBatch Auto Click đang bật")
            .setContentText("Kéo tâm ngắm tới nút cần chạm rồi nhấn Chạy.")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                1001,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(1001, notification)
        }
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

    private fun makeRoundedBg(
        colorHex: String,
        radiusDp: Float,
        strokeHex: String? = null
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            cornerRadius = radiusDp * resources.displayMetrics.density
            if (strokeHex != null) {
                setStroke(dp(1f).coerceAtLeast(1), Color.parseColor(strokeHex))
            }
        }
    }

    private fun makeDockButton(
        label: String,
        bgHex: String,
        textHex: String = "#FFFFFF",
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(textHex))
            gravity = Gravity.CENTER
            background = makeRoundedBg(bgHex, 10f)
            setPadding(dp(11f), dp(7f), dp(11f), dp(7f))
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(4f), 0, 0, 0)
            }
            layoutParams = lp
            setOnClickListener { onClick() }
        }
    }

    private fun createControlBar() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10f), dp(7f), dp(8f), dp(7f))
            elevation = dp(8f).toFloat()
            background = makeRoundedBg("#F20F172A", 16f, "#334155")
        }

        val grip = TextView(this).apply {
            text = "⋮⋮"
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(dp(2f), 0, dp(8f), 0)
        }

        val status = TextView(this).apply {
            text = "0/${AutoClickConfig.current.totalCycles}"
            textSize = 12.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#F8FAFC"))
            setPadding(0, 0, dp(6f), 0)
        }
        statusText = status

        val toggleBtn = makeDockButton("Chạy", "#2563EB") {
            val svc = AutoClickAccessibilityService.instance
            if (svc == null) {
                Toast.makeText(
                    this@FloatingControlService,
                    "Hãy bật Dịch vụ Trợ năng cho QRBatch Auto Click trước.",
                    Toast.LENGTH_SHORT
                ).show()
                return@makeDockButton
            }
            if (svc.isClicking()) {
                svc.stopClicking()
            } else {
                syncMarkerCoordinates()
                svc.startClicking()
            }
        }
        playPauseBtn = toggleBtn

        val addBtn = makeDockButton("+", "#1E293B", "#E2E8F0") {
            if (AutoClickAccessibilityService.instance?.isClicking() == true) return@makeDockButton
            val metrics = resources.displayMetrics
            val idx = AutoClickConfig.current.points.size + 1
            AutoClickConfig.current.points.add(
                TapPoint(
                    label = "Điểm $idx",
                    x = metrics.widthPixels * 0.5f,
                    y = (metrics.heightPixels * 0.55f + (idx - 1) * dp(36f)).coerceAtMost(metrics.heightPixels * 0.85f)
                )
            )
            rebuildMarkers()
        }

        val removeBtn = makeDockButton("−", "#1E293B", "#E2E8F0") {
            if (AutoClickAccessibilityService.instance?.isClicking() == true) return@makeDockButton
            if (AutoClickConfig.current.points.size > 1) {
                AutoClickConfig.current.points.removeAt(AutoClickConfig.current.points.lastIndex)
                rebuildMarkers()
            }
        }

        val hideBtn = makeDockButton("Ẩn", "#1E293B", "#CBD5E1") {
            markersVisible = !markersVisible
            toggleVisBtn?.text = if (markersVisible) "Ẩn" else "Hiện"
            markers.forEach { entry ->
                entry.view.visibility = if (markersVisible) View.VISIBLE else View.GONE
            }
        }
        toggleVisBtn = hideBtn

        val closeBtn = makeDockButton("✕", "#334155", "#F8FAFC") {
            stopSelf()
        }

        container.addView(grip)
        container.addView(status)
        container.addView(toggleBtn)
        container.addView(addBtn)
        container.addView(removeBtn)
        container.addView(hideBtn)
        container.addView(closeBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16f)
            y = dp(110f)
        }

        attachDragListener(container, params)
        windowManager.addView(container, params)
        controlBar = container
    }

    private fun clearMarkers() {
        markers.forEach { entry -> runCatching { windowManager.removeView(entry.view) } }
        markers.clear()
    }

    private fun rebuildMarkers() {
        clearMarkers()
        val sizePx = dp(46f)
        val isRunningNow = AutoClickAccessibilityService.instance?.isClicking() == true

        AutoClickConfig.current.points.forEachIndexed { idx, point ->
            val marker = TargetMarkerView(this, idx + 1).apply {
                visibility = if (markersVisible) View.VISIBLE else View.GONE
                alpha = if (isRunningNow) 0.45f else 1f
            }

            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                if (isRunningNow) {
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else {
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                },
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (point.x - sizePx / 2f).toInt().coerceAtLeast(0)
                y = (point.y - sizePx / 2f).toInt().coerceAtLeast(0)
            }

            attachDragListener(marker, params) {
                val loc = IntArray(2)
                marker.getLocationOnScreen(loc)
                point.x = loc[0] + sizePx / 2f
                point.y = loc[1] + sizePx / 2f
            }

            windowManager.addView(marker, params)
            markers.add(MarkerEntry(marker, params, point))
        }
    }

    private fun syncMarkerCoordinates() {
        val sizePx = dp(46f)
        markers.forEach { entry ->
            val loc = IntArray(2)
            entry.view.getLocationOnScreen(loc)
            if (loc[0] > 0 || loc[1] > 0) {
                entry.point.x = loc[0] + sizePx / 2f
                entry.point.y = loc[1] + sizePx / 2f
            }
        }
    }

    private fun attachDragListener(
        view: View,
        params: WindowManager.LayoutParams,
        onMoved: (() -> Unit)? = null
    ) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(view, params)
                    onMoved?.invoke()
                    true
                }
                else -> false
            }
        }
    }

    private class TargetMarkerView(
        context: Context,
        private val indexNum: Int
    ) : View(context) {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#441D4ED8")
            style = Paint.Style.FILL
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2563EB")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * resources.displayMetrics.density
        }
        private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * resources.displayMetrics.density
        }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = 11f * resources.displayMetrics.density
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = (minOf(width, height) / 2f) - ringPaint.strokeWidth

            canvas.drawCircle(cx, cy, r, fillPaint)
            canvas.drawCircle(cx, cy, r, ringPaint)

            val arm = r * 0.45f
            canvas.drawLine(cx - arm, cy, cx + arm, cy, crossPaint)
            canvas.drawLine(cx, cy - arm, cx, cy + arm, crossPaint)

            val badgeR = 10f * resources.displayMetrics.density
            canvas.drawCircle(cx, cy, badgeR, badgePaint)
            val textY = cy - ((textPaint.descent() + textPaint.ascent()) / 2f)
            canvas.drawText(indexNum.toString(), cx, textY, textPaint)
        }
    }
}
