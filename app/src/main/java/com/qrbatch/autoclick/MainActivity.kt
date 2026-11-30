package com.qrbatch.autoclick

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var intervalInput: EditText
    private lateinit var totalInput: EditText
    private lateinit var delayInput: EditText
    private lateinit var jsonInput: EditText
    private lateinit var statusLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val dp = resources.displayMetrics.density
        val pad = (20 * dp).toInt()

        val root = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F8FAFC"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val title = TextView(this).apply {
            text = "QRBatch Auto Click"
            textSize = 22f
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, 0, 0, (4 * dp).toInt())
        }

        val subtitle = TextView(this).apply {
            text = "Tự động chạm đồng bộ theo nhịp và số lượng của web QRBatch."
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, 0, 0, (16 * dp).toInt())
        }

        statusLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#1D4ED8"))
            setPadding(0, 0, 0, (14 * dp).toInt())
        }

        val overlayBtn = Button(this).apply {
            text = "1. Cấp quyền hiển thị trên ứng dụng khác"
            setOnClickListener {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        val accessibilityBtn = Button(this).apply {
            text = "2. Bật Dịch vụ Trợ năng (Accessibility)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        intervalInput = EditText(this).apply {
            hint = "Chu kỳ chạm (ms) - VD: 1200"
            setText(AutoClickConfig.current.intervalMs.toString())
        }

        totalInput = EditText(this).apply {
            hint = "Tổng lượt chạm - VD: 15"
            setText(AutoClickConfig.current.totalCycles.toString())
        }

        delayInput = EditText(this).apply {
            hint = "Độ trễ khởi động (ms) - VD: 3000"
            setText(AutoClickConfig.current.startDelayMs.toString())
        }

        jsonInput = EditText(this).apply {
            hint = "Dán chuỗi JSON đồng bộ từ web QRBatch (tùy chọn)"
            minLines = 2
        }

        val applyJsonBtn = Button(this).apply {
            text = "Áp dụng chuỗi JSON đồng bộ"
            setOnClickListener {
                if (AutoClickConfig.applyFromJson(jsonInput.text.toString())) {
                    intervalInput.setText(AutoClickConfig.current.intervalMs.toString())
                    totalInput.setText(AutoClickConfig.current.totalCycles.toString())
                    delayInput.setText(AutoClickConfig.current.startDelayMs.toString())
                    Toast.makeText(this@MainActivity, "Đã đồng bộ cấu hình thành công!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, "Chuỗi JSON không hợp lệ.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val launchOverlayBtn = Button(this).apply {
            text = "3. Bật bảng nổi Auto Click"
            setBackgroundColor(Color.parseColor("#1D4ED8"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Cần cấp quyền hiển thị trên ứng dụng khác trước.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                AutoClickConfig.current.intervalMs = intervalInput.text.toString().toLongOrNull()?.coerceAtLeast(200L) ?: 1200L
                AutoClickConfig.current.totalCycles = totalInput.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 15
                AutoClickConfig.current.startDelayMs = delayInput.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: 3000L

                val serviceIntent = Intent(this@MainActivity, FloatingControlService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                Toast.makeText(this@MainActivity, "Đã mở bảng nổi! Kéo chấm mục tiêu vào nút cần chạm.", Toast.LENGTH_SHORT).show()
            }
        }

        container.addView(title)
        container.addView(subtitle)
        container.addView(statusLabel)
        container.addView(overlayBtn)
        container.addView(accessibilityBtn)
        container.addView(makeLabel("Chu kỳ mỗi lượt chạm (ms):", dp))
        container.addView(intervalInput)
        container.addView(makeLabel("Tổng số lượt chạm:", dp))
        container.addView(totalInput)
        container.addView(makeLabel("Độ trễ trước khi bắt đầu (ms):", dp))
        container.addView(delayInput)
        container.addView(makeLabel("Đồng bộ nhanh bằng JSON từ web QRBatch:", dp))
        container.addView(jsonInput)
        container.addView(applyJsonBtn)
        container.addView(launchOverlayBtn)

        root.addView(container)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = AutoClickAccessibilityService.instance != null
        statusLabel.text = "Quyền Overlay: ${if (hasOverlay) "Đã bật" else "Chưa bật"} · Trợ năng: ${if (hasAcc) "Đã bật" else "Chưa bật"}"
    }

    private fun makeLabel(textValue: String, dp: Float): TextView {
        return TextView(this).apply {
            text = textValue
            textSize = 12f
            setTextColor(Color.parseColor("#334155"))
            setPadding(0, (12 * dp).toInt(), 0, (4 * dp).toInt())
        }
    }
}
