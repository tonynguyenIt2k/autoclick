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
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class FloatingControlService : Service(), AutoClickAccessibilityService.StatusListener {

    companion object {
        @Volatile
        var isOverlayActive: Boolean = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private var controlBar: LinearLayout? = null
    private var controlBarParams: WindowManager.LayoutParams? = null
    private var floatingBubble: FrameLayout? = null
    private var floatingBubbleParams: WindowManager.LayoutParams? = null
    private var statusText: TextView? = null
    private var statusDot: View? = null
    private var bubbleCounterBadge: TextView? = null
    private var playPauseBtn: TextView? = null
    private var isMinimized = false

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
        createFloatingBubble()
        AutoClickAccessibilityService.statusListener = this
        val currentSvc = AutoClickAccessibilityService.instance
        val total = AutoClickConfig.current.totalCycles.coerceAtLeast(1)
        val initialCompleted = (currentSvc?.getCompletedCycles() ?: 0).coerceIn(0, total)
        onProgress(currentSvc?.isClicking() == true, initialCompleted, total)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isOverlayActive = false
        AutoClickAccessibilityService.statusListener = null
        val svc = AutoClickAccessibilityService.instance
        svc?.stopClicking()
        svc?.resetProgress()
        controlBar?.let { runCatching { windowManager.removeView(it) } }
        floatingBubble?.let { runCatching { windowManager.removeView(it) } }
        clearMarkers()
        if (svc != null && AutoClickAccessibilityService.isAutoDisableForBankingEnabled(this)) {
            if (svc.disableServiceSafely()) {
                Toast.makeText(
                    applicationContext,
                    "Đã tự tắt Trợ năng — Ngân hàng & MoMo hoạt động bình thường!",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        super.onDestroy()
    }

    override fun onProgress(running: Boolean, completed: Int, total: Int) {
        val label = "$completed/$total"
        statusText?.text = label
        bubbleCounterBadge?.text = label
        val isPausedMidRun = !running && completed in 1 until total
        statusDot?.background = makeCircleBg(
            when {
                running -> "#10B981"
                isPausedMidRun -> "#F59E0B"
                else -> "#64748B"
            }
        )
        playPauseBtn?.apply {
            text = when {
                running -> "❚❚ Dừng"
                isPausedMidRun -> "▶ Tiếp"
                else -> "▶ Chạy"
            }
            background = makeRoundedBg(
                colorHex = if (running) "#D97706" else "#2563EB",
                radiusDp = 11f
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
            .setContentText("Kéo điểm chạm tới vị trí cần bấm rồi nhấn Chạy.")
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
        strokeHex: String? = null,
        strokeWidthDp: Float = 1f
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            cornerRadius = radiusDp * resources.displayMetrics.density
            if (strokeHex != null) {
                setStroke(dp(strokeWidthDp).coerceAtLeast(1), Color.parseColor(strokeHex))
            }
        }
    }

    private fun makeCircleBg(colorHex: String, strokeHex: String? = null, strokeWidthDp: Float = 1.5f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(colorHex))
            if (strokeHex != null) {
                setStroke(dp(strokeWidthDp).coerceAtLeast(1), Color.parseColor(strokeHex))
            }
        }
    }

    private fun makeDockButton(
        label: String,
        bgHex: String,
        textHex: String = "#FFFFFF",
        minWidthDp: Float = 32f,
        horizontalPadDp: Float = 9f,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(textHex))
            gravity = Gravity.CENTER
            minWidth = dp(minWidthDp)
            minimumHeight = dp(32f)
            background = makeRoundedBg(bgHex, 11f)
            setPadding(dp(horizontalPadDp), dp(6f), dp(horizontalPadDp), dp(6f))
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
            setPadding(dp(9f), dp(7f), dp(8f), dp(7f))
            elevation = dp(10f).toFloat()
            background = makeRoundedBg("#F20F172A", 16f, "#334155")
        }

        val grip = TextView(this).apply {
            text = "⋮⋮"
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(dp(2f), 0, dp(6f), 0)
        }

        val dot = View(this).apply {
            background = makeCircleBg("#10B981")
            layoutParams = LinearLayout.LayoutParams(dp(7f), dp(7f)).apply {
                rightMargin = dp(5f)
            }
        }
        statusDot = dot

        val status = TextView(this).apply {
            text = "0/${AutoClickConfig.current.totalCycles}"
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#F8FAFC"))
            setPadding(0, 0, dp(4f), 0)
        }
        statusText = status

        var isSyncStarting = false

        val toggleBtn = makeDockButton("▶ Chạy", "#2563EB", "#FFFFFF", minWidthDp = 64f, horizontalPadDp = 11f) {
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
                isSyncStarting = false
                svc.stopClicking()
                return@makeDockButton
            }
            if (isSyncStarting) return@makeDockButton

            syncMarkerCoordinates()
            val cfg = AutoClickConfig.current
            val resumeFrom = svc.getResumeCycleIndex(cfg.totalCycles)
            val isResuming = resumeFrom > 0
            val runId = "run_${System.currentTimeMillis()}"
            val hasChannel = FirebaseSyncClient.getChannelId(this@FloatingControlService).isNotBlank()

            if (!hasChannel) {
                svc.startClicking(
                    runId = runId,
                    startFromCycle = resumeFrom
                )
                return@makeDockButton
            }

            isSyncStarting = true
            playPauseBtn?.text = "⏳ Đồng bộ..."
            playPauseBtn?.background = makeRoundedBg("#0284C7", 10f)

            FirebaseSyncClient.publishLiveRunSignal(
                context = this@FloatingControlService,
                runId = runId,
                action = "start",
                stepIndex = resumeFrom,
                intervalMs = cfg.intervalMs,
                startDelayMs = cfg.startDelayMs,
                offsetAfterQrMs = cfg.offsetAfterQrMs,
                totalCycles = cfg.totalCycles
            ) { syncedOk, rttMs ->
                isSyncStarting = false
                if (!isOverlayActive) return@publishLiveRunSignal
                val activeSvc = AutoClickAccessibilityService.instance
                if (activeSvc == null) {
                    playPauseBtn?.text = if (isResuming) "▶ Tiếp" else "▶ Chạy"
                    playPauseBtn?.background = makeRoundedBg("#2563EB", 10f)
                    return@publishLiveRunSignal
                }

                val rttComp = if (syncedOk) (rttMs / 2L).coerceIn(0L, 400L) else 0L
                val firstClickDelay = (cfg.startDelayMs - rttComp).coerceAtLeast(0L) + cfg.offsetAfterQrMs

                if (syncedOk) {
                    Toast.makeText(
                        this@FloatingControlService,
                        if (isResuming) {
                            "Tiếp tục chạy đồng bộ từ lượt ${resumeFrom + 1}/${cfg.totalCycles}!"
                        } else {
                            "Đã đồng bộ chạy cùng Web QRBatch!"
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }

                activeSvc.startClicking(
                    runId = runId,
                    startFromCycle = resumeFrom,
                    initialDelayOverrideMs = firstClickDelay,
                    onCycleCompleted = { activeRunId, nextStep, total ->
                        val stepMod = if (cfg.intervalMs >= 450L) 1 else 2
                        if (nextStep % stepMod == 0) {
                            FirebaseSyncClient.publishLiveRunSignal(
                                context = this@FloatingControlService,
                                runId = activeRunId,
                                action = "step",
                                stepIndex = nextStep,
                                intervalMs = cfg.intervalMs,
                                startDelayMs = cfg.startDelayMs,
                                offsetAfterQrMs = cfg.offsetAfterQrMs,
                                totalCycles = total
                            )
                        }
                    },
                    onStopped = { finishedRunId, doneCycles ->
                        FirebaseSyncClient.publishLiveRunSignal(
                            context = this@FloatingControlService,
                            runId = finishedRunId,
                            action = "stop",
                            stepIndex = doneCycles,
                            intervalMs = cfg.intervalMs,
                            startDelayMs = cfg.startDelayMs,
                            offsetAfterQrMs = cfg.offsetAfterQrMs,
                            totalCycles = cfg.totalCycles
                        )
                    }
                )
            }
        }
        playPauseBtn = toggleBtn

        val syncBtn = makeDockButton("↻", "#1E293B", "#93C5FD", minWidthDp = 30f, horizontalPadDp = 7f) {
            val svc = AutoClickAccessibilityService.instance
            if (svc?.isClicking() == true) return@makeDockButton

            val hadProgress = (svc?.getCompletedCycles() ?: 0) > 0
            svc?.resetProgress()
            onProgress(false, 0, AutoClickConfig.current.totalCycles)

            val hasChannel = FirebaseSyncClient.getChannelId(this@FloatingControlService).isNotBlank()
            if (!hasChannel) {
                Toast.makeText(
                    this@FloatingControlService,
                    "Đã đặt lại bộ đếm về 0/${AutoClickConfig.current.totalCycles}",
                    Toast.LENGTH_SHORT
                ).show()
                return@makeDockButton
            }

            FirebaseSyncClient.fetchLatest(this@FloatingControlService, forceApply = true) { res ->
                if (res.success) {
                    onProgress(false, 0, AutoClickConfig.current.totalCycles)
                    if (!FirebaseSyncClient.isKeepLocalPoints(this@FloatingControlService)) {
                        rebuildMarkers()
                    }
                    Toast.makeText(
                        this@FloatingControlService,
                        "Đã đặt lại & đồng bộ Firebase: ${AutoClickConfig.current.intervalMs}ms · ${AutoClickConfig.current.totalCycles} lượt",
                        Toast.LENGTH_SHORT
                    ).show()
                } else if (hadProgress) {
                    Toast.makeText(
                        this@FloatingControlService,
                        "Đã đặt lại bộ đếm về 0/${AutoClickConfig.current.totalCycles}",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(this@FloatingControlService, res.message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        val addBtn = makeDockButton("+", "#334155", "#E2E8F0", minWidthDp = 30f, horizontalPadDp = 7f) {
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

        val removeBtn = makeDockButton("−", "#334155", "#E2E8F0", minWidthDp = 30f, horizontalPadDp = 7f) {
            if (AutoClickAccessibilityService.instance?.isClicking() == true) return@makeDockButton
            if (AutoClickConfig.current.points.size > 1) {
                AutoClickConfig.current.points.removeAt(AutoClickConfig.current.points.lastIndex)
                rebuildMarkers()
            }
        }

        val hideBtn = makeDockButton("Ẩn", "#334155", "#CBD5E1", minWidthDp = 34f, horizontalPadDp = 8f) {
            setMinimizedState(true)
        }

        val closeBtn = makeDockButton("✕", "#1E293B", "#F87171", minWidthDp = 30f, horizontalPadDp = 7f) {
            stopSelf()
        }

        container.addView(grip)
        container.addView(dot)
        container.addView(status)
        container.addView(toggleBtn)
        container.addView(syncBtn)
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
            x = dp(10f)
            y = dp(96f)
        }

        attachDragListener(container, params)
        windowManager.addView(container, params)
        controlBar = container
        controlBarParams = params
    }

    private fun createFloatingBubble() {
        val wrapper = FrameLayout(this).apply {
            visibility = View.GONE
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
        }

        val circleSize = dp(52f)
        val circleBg = GradientDrawable(
            GradientDrawable.Orientation.BL_TR,
            intArrayOf(Color.parseColor("#1D4ED8"), Color.parseColor("#6366F1"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2f), Color.parseColor("#80FFFFFF"))
        }

        val iconView = TextView(this).apply {
            text = "⚡"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = circleBg
            elevation = dp(8f).toFloat()
            layoutParams = FrameLayout.LayoutParams(circleSize, circleSize).apply {
                gravity = Gravity.CENTER
                topMargin = dp(4f)
                rightMargin = dp(4f)
            }
        }

        val badge = TextView(this).apply {
            text = "0/${AutoClickConfig.current.totalCycles}"
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = makeRoundedBg("#10B981", 10f, "#0F172A", 1.5f)
            setPadding(dp(5f), dp(1.5f), dp(5f), dp(1.5f))
            elevation = dp(10f).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
            }
        }
        bubbleCounterBadge = badge

        wrapper.addView(iconView)
        wrapper.addView(badge)

        val metrics = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (metrics.widthPixels - dp(72f)).coerceAtLeast(dp(12f))
            y = dp(120f)
        }

        attachDragListener(
            view = wrapper,
            params = params,
            onClick = { setMinimizedState(false) }
        )
        windowManager.addView(wrapper, params)
        floatingBubble = wrapper
        floatingBubbleParams = params
    }

    private fun setMinimizedState(minimized: Boolean) {
        isMinimized = minimized
        controlBar?.visibility = if (minimized) View.GONE else View.VISIBLE
        floatingBubble?.visibility = if (minimized) View.VISIBLE else View.GONE
        if (minimized) {
            Toast.makeText(
                this,
                "Đã thu nhỏ HUD thành bong bóng nổi — chạm bong bóng để mở lại.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun clearMarkers() {
        markers.forEach { entry -> runCatching { windowManager.removeView(entry.view) } }
        markers.clear()
    }

    private fun rebuildMarkers() {
        clearMarkers()
        val sizePx = dp(48f)
        val isRunningNow = AutoClickAccessibilityService.instance?.isClicking() == true

        AutoClickConfig.current.points.forEachIndexed { idx, point ->
            val marker = TargetMarkerView(this, idx + 1).apply {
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

            attachDragListener(marker, params, onMoved = {
                val loc = IntArray(2)
                marker.getLocationOnScreen(loc)
                point.x = loc[0] + sizePx / 2f
                point.y = loc[1] + sizePx / 2f
            })

            windowManager.addView(marker, params)
            markers.add(MarkerEntry(marker, params, point))
        }
    }

    private fun syncMarkerCoordinates() {
        val sizePx = dp(48f)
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
        onMoved: (() -> Unit)? = null,
        onClick: (() -> Unit)? = null
    ) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        val slop = dp(6f)

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > slop || abs(dy) > slop) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    windowManager.updateViewLayout(view, params)
                    onMoved?.invoke()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && onClick != null) {
                        onClick()
                    }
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
        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#382563EB")
            style = Paint.Style.FILL
        }
        private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCFFFFFF")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * resources.displayMetrics.density
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 12f * resources.displayMetrics.density
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val outerR = (minOf(width, height) / 2f) - (2f * resources.displayMetrics.density)
            val coreR = outerR * 0.68f

            canvas.drawCircle(cx, cy, outerR, haloPaint)
            canvas.drawCircle(cx, cy, coreR, corePaint)
            canvas.drawCircle(cx, cy, coreR, outerRingPaint)

            val textY = cy - ((textPaint.descent() + textPaint.ascent()) / 2f)
            canvas.drawText(indexNum.toString(), cx, textY, textPaint)
        }
    }
}
