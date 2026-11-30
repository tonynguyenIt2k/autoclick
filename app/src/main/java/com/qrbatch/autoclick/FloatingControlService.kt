package com.qrbatch.autoclick

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FloatingControlService : Service(), AutoClickAccessibilityService.StatusListener {

    private lateinit var windowManager: WindowManager
    private var controlBar: LinearLayout? = null
    private var statusText: TextView? = null
    private var playPauseBtn: Button? = null
    private val targetMarkers = mutableListOf<View>()

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        createTargetMarkers()
        createControlBar()
        AutoClickAccessibilityService.statusListener = this
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        AutoClickAccessibilityService.instance?.stopClicking()
        AutoClickAccessibilityService.statusListener = null
        controlBar?.let { runCatching { windowManager.removeView(it) } }
        targetMarkers.forEach { view -> runCatching { windowManager.removeView(view) } }
        targetMarkers.clear()
        super.onDestroy()
    }

    override fun onProgress(running: Boolean, completed: Int, total: Int) {
        statusText?.text = "$completed/$total"
        playPauseBtn?.text = if (running) "Dừng" else "Chạy"
        playPauseBtn?.setBackgroundColor(
            if (running) Color.parseColor("#D97706") else Color.parseColor("#1D4ED8")
        )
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
            .setContentText("Kéo chấm mục tiêu tới nút cần bấm, sau đó nhấn Chạy.")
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

    private fun createControlBar() {
        val density = resources.displayMetrics.density
        val pad = (8 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE0F172A"))
                cornerRadius = 14 * density
            }
        }

        val status = TextView(this).apply {
            text = "0/${AutoClickConfig.current.totalCycles}"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(pad, 0, pad, 0)
        }
        statusText = status

        val toggleBtn = Button(this).apply {
            text = "Chạy"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1D4ED8"))
            textSize = 12f
            setOnClickListener {
                val svc = AutoClickAccessibilityService.instance
                if (svc == null) {
                    Toast.makeText(
                        this@FloatingControlService,
                        "Vui lòng bật Dịch vụ Trợ năng cho QRBatch Auto Click trước.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }
                if (svc.isClicking()) {
                    svc.stopClicking()
                } else {
                    svc.startClicking()
                }
            }
        }
        playPauseBtn = toggleBtn

        val closeBtn = Button(this).apply {
            text = "Đóng"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#334155"))
            textSize = 12f
            setOnClickListener { stopSelf() }
        }

        container.addView(status)
        container.addView(toggleBtn)
        container.addView(closeBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (24 * density).toInt()
            y = (140 * density).toInt()
        }

        attachDragListener(container, params)
        windowManager.addView(container, params)
        controlBar = container
    }

    private fun createTargetMarkers() {
        val density = resources.displayMetrics.density
        val sizePx = (42 * density).toInt()

        AutoClickConfig.current.points.forEachIndexed { idx, point ->
            val marker = TextView(this).apply {
                text = "${idx + 1}"
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                textSize = 14f
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#CC1D4ED8"))
                    setStroke((2 * density).toInt(), Color.WHITE)
                }
            }

            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (point.x - sizePx / 2f).toInt()
                y = (point.y - sizePx / 2f).toInt()
            }

            attachDragListener(marker, params) { newX, newY ->
                point.x = newX + sizePx / 2f
                point.y = newY + sizePx / 2f
            }

            windowManager.addView(marker, params)
            targetMarkers.add(marker)
        }
    }

    private fun attachDragListener(
        view: View,
        params: WindowManager.LayoutParams,
        onMoved: ((Int, Int) -> Unit)? = null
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
                    onMoved?.invoke(params.x, params.y)
                    true
                }
                else -> false
            }
        }
    }
}
