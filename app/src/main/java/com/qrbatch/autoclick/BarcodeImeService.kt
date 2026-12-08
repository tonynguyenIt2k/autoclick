package com.qrbatch.autoclick

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class BarcodeImeService : InputMethodService() {

    private val handler = Handler(Looper.getMainLooper())
    private var queue: List<ScanStepEntry> = emptyList()
    private var cursorIndex: Int = 0
    private var isAutoFiring: Boolean = false
    private var isSyncing: Boolean = false
    private var statusMessage: String = ""

    private var statusDot: View? = null
    private var counterText: TextView? = null
    private var codePreviewText: TextView? = null
    private var namePreviewText: TextView? = null
    private var playPauseBtn: TextView? = null
    private var submitModeBtn: TextView? = null
    private val speedChipViews = mutableListOf<Pair<Long, TextView>>()

    private val autoFireRunnable = object : Runnable {
        override fun run() {
            if (!isAutoFiring) return
            fireNextEntry(fromAutoLoop = true)
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        speedChipViews.clear()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1120"))
            setPadding(dp(10f), dp(8f), dp(10f), dp(12f))
        }

        // Row 1: Status bar + Sync + Reset + Switch Keyboard
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8f) }
        }

        val dot = View(this).apply {
            background = makeCircleBg("#64748B")
            layoutParams = LinearLayout.LayoutParams(dp(8f), dp(8f)).apply {
                rightMargin = dp(6f)
            }
        }
        statusDot = dot

        val counter = TextView(this).apply {
            text = "0/0"
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#F8FAFC"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        counterText = counter

        val syncBtn = makeSmallChip("↻ Đồng bộ", "#1E293B", "#93C5FD") {
            triggerKeyboardSync()
        }
        val resetBtn = makeSmallChip("↺ 0", "#1E293B", "#CBD5E1") {
            stopAutoFire()
            cursorIndex = 0
            BarcodeQueueStore.setCursor(this, 0)
            statusMessage = "Đã đặt lại về mã đầu tiên"
            refreshUi()
        }
        val switchBtn = makeSmallChip("🌐 Phím", "#1E293B", "#F8FAFC") {
            switchToPreviousOrPicker()
        }

        topRow.addView(dot)
        topRow.addView(counter)
        topRow.addView(syncBtn)
        topRow.addView(resetBtn)
        topRow.addView(switchBtn)
        root.addView(topRow)

        // Row 2: Current SKU preview card
        val previewCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg("#111827", 12f, "#2A364F")
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8f) }
        }

        val codeTv = TextView(this).apply {
            text = "Chưa có mã sản phẩm"
            textSize = 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#6EE7B7"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.MIDDLE
        }
        codePreviewText = codeTv

        val nameTv = TextView(this).apply {
            text = "Bấm ↻ Đồng bộ để tải danh sách từ QRBatch Web"
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(2f), 0, 0)
        }
        namePreviewText = nameTv

        previewCard.addView(codeTv)
        previewCard.addView(nameTv)
        root.addView(previewCard)

        // Row 3: Main transport controls (Prev | Auto-Fire | +1 Code | Next)
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8f) }
        }

        val prevBtn = TextView(this).apply {
            text = "◀"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#E2E8F0"))
            background = makeRoundedBg("#1E293B", 11f, "#334155")
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(46f))
            setOnClickListener {
                stopAutoFire()
                if (queue.isNotEmpty()) {
                    cursorIndex = (cursorIndex - 1).coerceAtLeast(0)
                    BarcodeQueueStore.setCursor(this@BarcodeImeService, cursorIndex)
                    statusMessage = ""
                    refreshUi()
                }
            }
        }

        val toggleBtn = TextView(this).apply {
            text = "▶ Tự bắn"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg("#2563EB", 11f)
            layoutParams = LinearLayout.LayoutParams(0, dp(46f), 1.55f).apply {
                leftMargin = dp(6f)
            }
            setOnClickListener {
                if (isAutoFiring) {
                    stopAutoFire()
                    statusMessage = "Đã tạm dừng ở lượt $cursorIndex/${queue.size}"
                    refreshUi()
                } else {
                    startAutoFire()
                }
            }
        }
        playPauseBtn = toggleBtn

        val stepOneBtn = TextView(this).apply {
            text = "+1 Mã ↵"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg("#059669", 11f)
            layoutParams = LinearLayout.LayoutParams(0, dp(46f), 1.05f).apply {
                leftMargin = dp(6f)
            }
            setOnClickListener {
                stopAutoFire()
                if (queue.isEmpty()) {
                    reloadQueueFromStore()
                }
                if (queue.isEmpty()) {
                    statusMessage = "Chưa có danh sách mã — bấm ↻ Đồng bộ"
                    refreshUi()
                    return@setOnClickListener
                }
                if (cursorIndex >= queue.size) {
                    cursorIndex = 0
                }
                fireNextEntry(fromAutoLoop = false)
            }
        }

        val nextBtn = TextView(this).apply {
            text = "▶"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#E2E8F0"))
            background = makeRoundedBg("#1E293B", 11f, "#334155")
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(46f)).apply {
                leftMargin = dp(6f)
            }
            setOnClickListener {
                stopAutoFire()
                if (queue.isNotEmpty()) {
                    cursorIndex = (cursorIndex + 1).coerceAtMost(queue.size)
                    BarcodeQueueStore.setCursor(this@BarcodeImeService, cursorIndex)
                    statusMessage = ""
                    refreshUi()
                }
            }
        }

        actionRow.addView(prevBtn)
        actionRow.addView(toggleBtn)
        actionRow.addView(stepOneBtn)
        actionRow.addView(nextBtn)
        root.addView(actionRow)

        // Row 4: Speed selector + Submit mode + Quick Clear/Enter
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val speedPresets = listOf(250L to "0.25s", 400L to "0.4s", 600L to "0.6s", 1000L to "1s")
        speedPresets.forEachIndexed { idx, (ms, label) ->
            val chip = TextView(this).apply {
                text = label
                textSize = 11.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, dp(34f), 1f).apply {
                    if (idx > 0) leftMargin = dp(4f)
                }
                setOnClickListener {
                    BarcodeQueueStore.setFireIntervalMs(this@BarcodeImeService, ms)
                    refreshSpeedChipStyles()
                }
            }
            speedChipViews.add(ms to chip)
            bottomRow.addView(chip)
        }

        val modeBtn = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#93C5FD"))
            background = makeRoundedBg("#1E3258", 8f, "#2563EB")
            setPadding(dp(8f), 0, dp(8f), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34f)
            ).apply { leftMargin = dp(5f) }
            setOnClickListener {
                val nextMode = BarcodeQueueStore.cycleSubmitMode(this@BarcodeImeService)
                statusMessage = when (nextMode) {
                    BarcodeQueueStore.SUBMIT_ACTION -> "Chế độ gửi: Phím Action của bàn phím"
                    BarcodeQueueStore.SUBMIT_NEWLINE -> "Chế độ gửi: Ký tự xuống dòng"
                    else -> "Chế độ gửi: Phím Enter (máy bắn mã vạch)"
                }
                refreshUi()
            }
        }
        submitModeBtn = modeBtn

        val clearBoxBtn = TextView(this).apply {
            text = "⌫"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#FCA5A5"))
            background = makeRoundedBg("#3B1518", 8f, "#7F1D1D")
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(34f)).apply {
                leftMargin = dp(4f)
            }
            setOnClickListener { clearCurrentInputText() }
        }

        val manualEnterBtn = TextView(this).apply {
            text = "↵"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F8FAFC"))
            background = makeRoundedBg("#334155", 8f)
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(34f)).apply {
                leftMargin = dp(4f)
            }
            setOnClickListener {
                val ic = currentInputConnection ?: return@setOnClickListener
                dispatchSubmit(ic, currentInputEditorInfo, BarcodeQueueStore.getSubmitMode(this@BarcodeImeService))
            }
        }

        bottomRow.addView(modeBtn)
        bottomRow.addView(clearBoxBtn)
        bottomRow.addView(manualEnterBtn)
        root.addView(bottomRow)

        reloadQueueFromStore()
        refreshUi()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        reloadQueueFromStore()
        refreshUi()
        if (queue.isEmpty() && !isSyncing && FirebaseSyncClient.getChannelId(this).isNotBlank()) {
            triggerKeyboardSync(silent = true)
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopAutoFire()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        stopAutoFire()
        super.onDestroy()
    }

    private fun reloadQueueFromStore() {
        queue = BarcodeQueueStore.loadExpandedQueue(this)
        cursorIndex = BarcodeQueueStore.getCursor(this).coerceIn(0, queue.size)
    }

    private fun startAutoFire() {
        reloadQueueFromStore()
        if (queue.isEmpty()) {
            statusMessage = "Chưa có mã sản phẩm — bấm ↻ Đồng bộ trước"
            refreshUi()
            return
        }
        if (currentInputConnection == null) {
            statusMessage = "Chạm vào ô nhập mã trước rồi bấm Tự bắn"
            refreshUi()
            return
        }
        if (cursorIndex >= queue.size) {
            cursorIndex = 0
            BarcodeQueueStore.setCursor(this, 0)
        }
        isAutoFiring = true
        statusMessage = "Đang tự bắn chuẩn 100% + Enter..."
        refreshUi()
        handler.removeCallbacks(autoFireRunnable)
        handler.post(autoFireRunnable)
    }

    private fun stopAutoFire() {
        isAutoFiring = false
        handler.removeCallbacks(autoFireRunnable)
    }

    private fun fireNextEntry(fromAutoLoop: Boolean) {
        if (queue.isEmpty()) {
            stopAutoFire()
            refreshUi()
            return
        }
        if (cursorIndex >= queue.size) {
            stopAutoFire()
            statusMessage = "✓ Đã bắn xong toàn bộ ${queue.size} mã!"
            refreshUi()
            return
        }
        val ic = currentInputConnection
        if (ic == null) {
            stopAutoFire()
            statusMessage = "Tạm dừng ở ${cursorIndex}/${queue.size} (ô nhập mất focus)"
            refreshUi()
            return
        }

        val entry = queue[cursorIndex]
        ic.beginBatchEdit()
        ic.commitText(entry.code, 1)
        ic.endBatchEdit()

        val mode = BarcodeQueueStore.getSubmitMode(this)
        val editorInfo = currentInputEditorInfo
        handler.postDelayed({
            val activeIc = currentInputConnection ?: return@postDelayed
            dispatchSubmit(activeIc, editorInfo, mode)
        }, 35L)

        cursorIndex += 1
        BarcodeQueueStore.setCursor(this, cursorIndex)

        if (cursorIndex >= queue.size) {
            stopAutoFire()
            statusMessage = "✓ Đã bắn xong toàn bộ ${queue.size}/${queue.size} mã!"
            refreshUi()
            return
        }

        statusMessage = "Đã bắn: ${entry.code} (${cursorIndex}/${queue.size})"
        refreshUi()

        if (fromAutoLoop && isAutoFiring) {
            val delayMs = BarcodeQueueStore.getFireIntervalMs(this)
            handler.removeCallbacks(autoFireRunnable)
            handler.postDelayed(autoFireRunnable, delayMs)
        }
    }

    private fun dispatchSubmit(ic: InputConnection, editorInfo: EditorInfo?, mode: String) {
        when (mode) {
            BarcodeQueueStore.SUBMIT_ACTION -> {
                val rawAction = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
                val targetAction = when (rawAction) {
                    EditorInfo.IME_ACTION_SEARCH,
                    EditorInfo.IME_ACTION_GO,
                    EditorInfo.IME_ACTION_SEND,
                    EditorInfo.IME_ACTION_NEXT,
                    EditorInfo.IME_ACTION_DONE -> rawAction
                    else -> EditorInfo.IME_ACTION_DONE
                }
                ic.performEditorAction(targetAction)
            }
            BarcodeQueueStore.SUBMIT_NEWLINE -> {
                ic.commitText("\n", 1)
            }
            else -> {
                val now = SystemClock.uptimeMillis()
                ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0))
                ic.sendKeyEvent(KeyEvent(now, now + 15L, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
            }
        }
    }

    private fun clearCurrentInputText() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(200, 0)?.length ?: 0
        val after = ic.getTextAfterCursor(200, 0)?.length ?: 0
        if (before > 0 || after > 0) {
            ic.deleteSurroundingText(before, after)
        } else {
            val now = SystemClock.uptimeMillis()
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL, 0))
            ic.sendKeyEvent(KeyEvent(now, now + 15L, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL, 0))
        }
    }

    private fun triggerKeyboardSync(silent: Boolean = false) {
        if (isSyncing) return
        stopAutoFire()
        isSyncing = true
        statusMessage = "Đang đồng bộ danh sách mã từ Firebase..."
        refreshUi()
        FirebaseSyncClient.fetchLatest(this, forceApply = true) { res ->
            isSyncing = false
            reloadQueueFromStore()
            statusMessage = if (res.success) {
                "Đã tải ${queue.size} mã bắn (${BarcodeQueueStore.getProductCount(this)} SP)"
            } else {
                res.message
            }
            refreshUi()
            if (!silent && res.success) {
                Toast.makeText(
                    this,
                    "Đã tải ${queue.size} mã từ QRBatch Web!",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun switchToPreviousOrPicker() {
        stopAutoFire()
        val switched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                switchToPreviousInputMethod()
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
        if (!switched) {
            try {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
            } catch (_: Exception) {
                // ignore
            }
        }
    }

    private fun refreshUi() {
        val total = queue.size
        val clamped = cursorIndex.coerceIn(0, total)
        val isPausedMid = !isAutoFiring && clamped in 1 until total

        counterText?.text = "$clamped/$total"
        statusDot?.background = makeCircleBg(
            when {
                isAutoFiring -> "#10B981"
                isPausedMid -> "#F59E0B"
                else -> "#64748B"
            }
        )

        if (total == 0) {
            codePreviewText?.text = "Chưa có danh sách mã sản phẩm"
            codePreviewText?.setTextColor(Color.parseColor("#94A3B8"))
            namePreviewText?.text = statusMessage.ifBlank { "Mở QRBatch Web đồng bộ rồi bấm ↻ Đồng bộ" }
        } else if (clamped >= total) {
            codePreviewText?.text = "✓ Hoàn tất $total/$total mã"
            codePreviewText?.setTextColor(Color.parseColor("#6EE7B7"))
            namePreviewText?.text = statusMessage.ifBlank { "Bấm ▶ Tự bắn để chạy lại từ đầu hoặc ↺ 0" }
        } else {
            val nextEntry = queue[clamped]
            val seqSuffix = if (nextEntry.totalForProduct > 1) " (${nextEntry.seq}/${nextEntry.totalForProduct})" else ""
            codePreviewText?.text = "${nextEntry.code}$seqSuffix"
            codePreviewText?.setTextColor(Color.parseColor("#6EE7B7"))
            val defaultSub = if (nextEntry.name.isNotBlank()) {
                nextEntry.name
            } else {
                "Sẵn sàng bắn mã #${clamped + 1}/$total"
            }
            namePreviewText?.text = statusMessage.ifBlank { defaultSub }
        }

        playPauseBtn?.apply {
            text = when {
                isAutoFiring -> "❚❚ Dừng"
                isPausedMid -> "▶ Tiếp"
                else -> "▶ Tự bắn"
            }
            background = makeRoundedBg(if (isAutoFiring) "#D97706" else "#2563EB", 11f)
        }

        val submitLabel = when (BarcodeQueueStore.getSubmitMode(this)) {
            BarcodeQueueStore.SUBMIT_ACTION -> "↵ Action"
            BarcodeQueueStore.SUBMIT_NEWLINE -> "↵ Dòng"
            else -> "↵ Enter"
        }
        submitModeBtn?.text = submitLabel
        refreshSpeedChipStyles()
    }

    private fun refreshSpeedChipStyles() {
        val currentMs = BarcodeQueueStore.getFireIntervalMs(this)
        speedChipViews.forEach { (ms, view) ->
            val selected = ms == currentMs
            view.background = makeRoundedBg(
                colorHex = if (selected) "#2563EB" else "#1E293B",
                radiusDp = 8f,
                strokeHex = if (selected) "#60A5FA" else "#334155"
            )
            view.setTextColor(Color.parseColor(if (selected) "#FFFFFF" else "#CBD5E1"))
        }
    }

    private fun makeSmallChip(label: String, bgHex: String, textHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(textHex))
            background = makeRoundedBg(bgHex, 8f, "#334155")
            setPadding(dp(8f), dp(5f), dp(8f), dp(5f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(5f) }
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

    private fun makeRoundedBg(colorHex: String, radiusDp: Float, strokeHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            cornerRadius = radiusDp * resources.displayMetrics.density
            if (strokeHex != null) {
                setStroke(dp(1f).coerceAtLeast(1), Color.parseColor(strokeHex))
            }
        }
    }

    private fun makeCircleBg(colorHex: String): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(colorHex))
        }
    }
}
