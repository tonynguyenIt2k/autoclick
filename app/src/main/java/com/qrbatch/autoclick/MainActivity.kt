package com.qrbatch.autoclick

import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var overlayBadge: TextView
    private lateinit var accBadge: TextView
    private lateinit var summaryLine: TextView
    private lateinit var pointsCountLabel: TextView
    private lateinit var launchBtn: TextView

    private lateinit var intervalInput: EditText
    private lateinit var totalInput: EditText
    private lateinit var delayInput: EditText
    private lateinit var offsetInput: EditText
    private lateinit var jsonInput: EditText

    private val speedPresetViews = mutableListOf<Pair<Long, TextView>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F1F5F9"))
        }

        // Top App Bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(dp(20f), dp(22f), dp(20f), dp(20f))
        }
        header.addView(TextView(this).apply {
            text = "QRBatch Auto Click"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        header.addView(TextView(this).apply {
            text = "Tự động chạm đồng bộ theo nhịp và số lượng của web QRBatch"
            textSize = 12.5f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(4f), 0, 0)
        })

        // Scrollable Body
        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = false
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(16f), dp(16f), dp(20f))
        }

        // Card 1: Permissions & Restricted Settings Unlock
        val permCard = makeCard("1. Cấp quyền hoạt động")
        overlayBadge = makeStatusText()
        accBadge = makeStatusText()

        permCard.addView(
            makePermissionRow(
                title = "Hiển thị trên ứng dụng khác",
                badge = overlayBadge,
                actionLabel = "Cấp quyền"
            ) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        )

        permCard.addView(makeDivider())

        permCard.addView(
            makePermissionRow(
                title = "Dịch vụ Trợ năng (Accessibility)",
                badge = accBadge,
                actionLabel = "Bật ngay"
            ) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        )

        permCard.addView(makeDivider())

        // Restricted settings helper box for Xiaomi HyperOS / Android 13-15
        val restrictedBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg("#FFFBEB", 10f, "#FDE68A")
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4f) }
        }
        restrictedBox.addView(TextView(this).apply {
            text = "Bị báo “Ứng dụng bị từ chối cấp quyền” trên Android 13+/Xiaomi?"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#92400E"))
        })
        restrictedBox.addView(TextView(this).apply {
            text = "Bấm nút dưới để mở Thông tin ứng dụng → chạm dấu 3 chấm (⋮) góc phải hoặc cuộn xuống cuối → bật “Cho phép cài đặt bị hạn chế”, sau đó quay lại bật Trợ năng."
            textSize = 11.5f
            setTextColor(Color.parseColor("#78350F"))
            setPadding(0, dp(4f), 0, dp(8f))
            setLineSpacing(dp(2f).toFloat(), 1f)
        })
        restrictedBox.addView(
            makeOutlineButton("Mở Thông tin ứng dụng để mở khóa", "#B45309", "#F59E0B") {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        )
        permCard.addView(restrictedBox)
        content.addView(permCard)

        // Card 2: Timing & Tap Points
        val timingCard = makeCard("2. Nhịp chạy & số lượt chạm")

        summaryLine = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#1D4ED8"))
            setPadding(0, 0, 0, dp(10f))
        }
        timingCard.addView(summaryLine)

        intervalInput = makeNumberInput(AutoClickConfig.current.intervalMs.toString())
        totalInput = makeNumberInput(AutoClickConfig.current.totalCycles.toString())
        delayInput = makeNumberInput(AutoClickConfig.current.startDelayMs.toString())
        offsetInput = makeNumberInput(AutoClickConfig.current.offsetAfterQrMs.toString())

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                updateSummaryPreview()
            }
        }
        intervalInput.addTextChangedListener(watcher)
        totalInput.addTextChangedListener(watcher)
        delayInput.addTextChangedListener(watcher)

        timingCard.addView(
            makeTwoColRow(
                makeFieldColumn("Chu kỳ chạm (ms)", intervalInput),
                makeFieldColumn("Tổng lượt chạm", totalInput)
            )
        )

        // Quick interval presets
        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8f)
                bottomMargin = dp(10f)
            }
        }
        listOf(500L, 1000L, 1200L, 2000L, 3000L).forEachIndexed { idx, ms ->
            val chip = TextView(this).apply {
                text = if (ms % 1000L == 0L) "${ms / 1000}s" else "${ms / 1000.0}s"
                textSize = 11.5f
                typeface = Typeface.MONOSPACE
                gravity = Gravity.CENTER
                setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                ).apply {
                    if (idx > 0) leftMargin = dp(6f)
                }
                setOnClickListener {
                    intervalInput.setText(ms.toString())
                    refreshPresetStyles(ms)
                }
            }
            speedPresetViews.add(ms to chip)
            presetRow.addView(chip)
        }
        timingCard.addView(presetRow)

        timingCard.addView(
            makeTwoColRow(
                makeFieldColumn("Trễ khởi động (ms)", delayInput),
                makeFieldColumn("Lệch sau đổi QR (ms)", offsetInput)
            )
        )

        // Point count stepper row
        val pointRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12f), 0, 0)
        }
        pointsCountLabel = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minusPtBtn = makeSmallSquareBtn("−") {
            if (AutoClickConfig.current.points.size > 1) {
                AutoClickConfig.current.points.removeAt(AutoClickConfig.current.points.lastIndex)
                updateSummaryPreview()
            }
        }
        val plusPtBtn = makeSmallSquareBtn("+") {
            val metrics = resources.displayMetrics
            val idx = AutoClickConfig.current.points.size + 1
            AutoClickConfig.current.points.add(
                TapPoint(
                    label = "Điểm $idx",
                    x = metrics.widthPixels * 0.5f,
                    y = (metrics.heightPixels * 0.72f - (idx - 1) * dp(44f)).coerceAtLeast(metrics.heightPixels * 0.25f)
                )
            )
            updateSummaryPreview()
        }
        pointRow.addView(pointsCountLabel)
        pointRow.addView(minusPtBtn)
        pointRow.addView(plusPtBtn)
        timingCard.addView(pointRow)

        content.addView(timingCard)

        // Card 3: Quick JSON Sync from Web QRBatch
        val syncCard = makeCard("3. Đồng bộ nhanh từ Web QRBatch")
        syncCard.addView(TextView(this).apply {
            text = "Bấm “Chép JSON” trên web QRBatch rồi dán vào đây để cập nhật ngay nhịp chạy và tổng lượt chạm mới."
            textSize = 12f
            setTextColor(Color.parseColor("#64748B"))
            setPadding(0, 0, 0, dp(10f))
        })

        jsonInput = EditText(this).apply {
            hint = "{\"i\":1200,\"n\":15,...}"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            setTextColor(Color.parseColor("#0F172A"))
            setHintTextColor(Color.parseColor("#94A3B8"))
            background = makeRoundedBg("#F8FAFC", 10f, "#CBD5E1")
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        }
        syncCard.addView(jsonInput)

        val syncBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10f) }
        }
        val pasteBtn = makeOutlineButton("Dán từ bộ nhớ tạm", "#334155", "#CBD5E1") {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (clipText.isBlank()) {
                Toast.makeText(this, "Bộ nhớ tạm đang trống.", Toast.LENGTH_SHORT).show()
            } else {
                jsonInput.setText(clipText)
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val applyBtn = TextView(this).apply {
            text = "Áp dụng"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg("#0F172A", 10f)
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(8f)
            }
            setOnClickListener {
                if (AutoClickConfig.applyFromJson(jsonInput.text.toString())) {
                    intervalInput.setText(AutoClickConfig.current.intervalMs.toString())
                    totalInput.setText(AutoClickConfig.current.totalCycles.toString())
                    delayInput.setText(AutoClickConfig.current.startDelayMs.toString())
                    offsetInput.setText(AutoClickConfig.current.offsetAfterQrMs.toString())
                    updateSummaryPreview()
                    Toast.makeText(this@MainActivity, "Đã đồng bộ cấu hình từ web!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, "Chuỗi JSON không hợp lệ.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        syncBtnRow.addView(pasteBtn)
        syncBtnRow.addView(applyBtn)
        syncCard.addView(syncBtnRow)
        content.addView(syncCard)

        scrollView.addView(content)

        // Bottom Sticky Launch Bar
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(16f), dp(12f), dp(16f), dp(16f))
            elevation = dp(8f).toFloat()
        }

        launchBtn = TextView(this).apply {
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
            setOnClickListener { toggleFloatingOverlay() }
        }
        bottomBar.addView(launchBtn)

        rootLayout.addView(header)
        rootLayout.addView(scrollView)
        rootLayout.addView(bottomBar)
        setContentView(rootLayout)

        updateSummaryPreview()
        refreshOverlayButtonState()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionBadges()
        refreshOverlayButtonState()
        updateSummaryPreview()
    }

    private fun toggleFloatingOverlay() {
        if (FloatingControlService.isOverlayActive) {
            stopService(Intent(this, FloatingControlService::class.java))
            launchBtn.postDelayed({ refreshOverlayButtonState() }, 150)
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Vui lòng bật quyền Hiển thị trên ứng dụng khác trước.", Toast.LENGTH_SHORT).show()
            return
        }

        AutoClickConfig.current.intervalMs =
            intervalInput.text.toString().toLongOrNull()?.coerceAtLeast(200L) ?: 1200L
        AutoClickConfig.current.totalCycles =
            totalInput.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 15
        AutoClickConfig.current.startDelayMs =
            delayInput.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: 3000L
        AutoClickConfig.current.offsetAfterQrMs =
            offsetInput.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: 250L

        val serviceIntent = Intent(this, FloatingControlService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        Toast.makeText(this, "Đã mở bảng nổi! Kéo tâm ngắm vào nút cần chạm.", Toast.LENGTH_SHORT).show()
        launchBtn.postDelayed({ refreshOverlayButtonState() }, 200)
    }

    private fun refreshPermissionBadges() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = AutoClickAccessibilityService.instance != null

        overlayBadge.text = if (hasOverlay) "Đã bật" else "Chưa bật"
        overlayBadge.setTextColor(Color.parseColor(if (hasOverlay) "#15803D" else "#B45309"))

        accBadge.text = if (hasAcc) "Đã bật" else "Chưa bật"
        accBadge.setTextColor(Color.parseColor(if (hasAcc) "#15803D" else "#B45309"))
    }

    private fun refreshOverlayButtonState() {
        val active = FloatingControlService.isOverlayActive
        launchBtn.text = if (active) "Tắt bảng điều khiển nổi" else "Bật bảng điều khiển nổi"
        launchBtn.background = makeRoundedBg(if (active) "#DC2626" else "#1D4ED8", 12f)
    }

    private fun updateSummaryPreview() {
        val interval = intervalInput.text.toString().toLongOrNull()?.coerceAtLeast(200L) ?: 1200L
        val total = totalInput.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 15
        val delay = delayInput.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: 3000L
        val estSec = (interval * total + delay) / 1000.0
        val ptCount = AutoClickConfig.current.points.size

        summaryLine.text = String.format("Ước tính: %.1fs · %d lượt · %d điểm chạm", estSec, total, ptCount)
        pointsCountLabel.text = "Số điểm chạm trên màn hình: $ptCount"
        refreshPresetStyles(interval)
    }

    private fun refreshPresetStyles(selectedMs: Long) {
        speedPresetViews.forEach { (ms, view) ->
            val isSelected = ms == selectedMs
            view.background = makeRoundedBg(
                colorHex = if (isSelected) "#1D4ED8" else "#F1F5F9",
                radiusDp = 8f,
                strokeHex = if (isSelected) "#1D4ED8" else "#E2E8F0"
            )
            view.setTextColor(Color.parseColor(if (isSelected) "#FFFFFF" else "#334155"))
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

    private fun makeCard(titleText: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg("#FFFFFF", 14f, "#E2E8F0")
            setPadding(dp(16f), dp(14f), dp(16f), dp(16f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }

            addView(TextView(this@MainActivity).apply {
                text = titleText
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
                setPadding(0, 0, 0, dp(10f))
            })
        }
    }

    private fun makeStatusText(): TextView {
        return TextView(this).apply {
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(2f), 0, 0)
        }
    }

    private fun makePermissionRow(
        title: String,
        badge: TextView,
        actionLabel: String,
        onClick: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6f), 0, dp(6f))
        }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 13.5f
                setTextColor(Color.parseColor("#0F172A"))
            })
            addView(badge)
        }
        val actionBtn = TextView(this).apply {
            text = actionLabel
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1D4ED8"))
            background = makeRoundedBg("#EFF6FF", 8f, "#BFDBFE")
            setPadding(dp(12f), dp(7f), dp(12f), dp(7f))
            setOnClickListener { onClick() }
        }
        row.addView(left)
        row.addView(actionBtn)
        return row
    }

    private fun makeDivider(): View {
        return View(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1f).coerceAtLeast(1)
            ).apply {
                topMargin = dp(4f)
                bottomMargin = dp(4f)
            }
        }
    }

    private fun makeNumberInput(initial: String): EditText {
        return EditText(this).apply {
            setText(initial)
            inputType = InputType.TYPE_CLASS_NUMBER
            textSize = 14f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.END
            background = makeRoundedBg("#F8FAFC", 10f, "#CBD5E1")
            setPadding(dp(12f), dp(9f), dp(12f), dp(9f))
        }
    }

    private fun makeFieldColumn(label: String, input: EditText): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 11.5f
                setTextColor(Color.parseColor("#475569"))
                setPadding(0, 0, 0, dp(4f))
            })
            addView(input)
        }
    }

    private fun makeTwoColRow(left: View, right: View): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val lpRight = right.layoutParams as LinearLayout.LayoutParams
            lpRight.leftMargin = dp(10f)
            right.layoutParams = lpRight
            addView(left)
            addView(right)
        }
    }

    private fun makeSmallSquareBtn(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F172A"))
            background = makeRoundedBg("#F1F5F9", 8f, "#CBD5E1")
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(34f)).apply {
                leftMargin = dp(8f)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeOutlineButton(
        label: String,
        textHex: String,
        borderHex: String,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(textHex))
            background = makeRoundedBg("#FFFFFF", 10f, borderHex)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            setOnClickListener { onClick() }
        }
    }
}
