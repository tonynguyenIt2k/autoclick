package com.qrbatch.autoclick

import android.content.Context
import android.content.res.Configuration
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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class BarcodeImeService : InputMethodService() {

    private data class DelayOption(val ms: Long, val shortLabel: String, val fullLabel: String)

    private data class KbPalette(
        val bg: Int,
        val cardBg: Int,
        val pillBg: Int,
        val border: Int,
        val primaryInk: Int,
        val mutedInk: Int,
        val primaryAccent: Int,
        val skuInk: Int,
        val enterActiveBg: Int,
        val enterActiveBorder: Int,
        val enterActiveInk: Int,
        val idleDot: Int,
        val cobalt: Int,
        val syncGreen: Int,
        val syncGreenInk: Int,
        val pinAmber: Int,
        val deleteRed: Int,
        val overlayScrim: Int
    )

    private val delayOptions = listOf(
        DelayOption(150L, "0.15s", "0.15s / mã"),
        DelayOption(250L, "0.25s", "0.25s / mã"),
        DelayOption(400L, "0.4s", "0.4s / mã"),
        DelayOption(600L, "0.6s", "0.6s / mã"),
        DelayOption(1000L, "1.0s", "1.0s / mã"),
        DelayOption(1500L, "1.5s", "1.5s / mã"),
        DelayOption(2000L, "2.0s", "2.0s / mã"),
        DelayOption(3000L, "3.0s", "3.0s / mã"),
        DelayOption(5000L, "5.0s", "5.0s / mã")
    )

    private val handler = Handler(Looper.getMainLooper())
    private var queue: List<ScanStepEntry> = emptyList()
    private var cursorIndex: Int = 0
    private var isAutoFiring: Boolean = false
    private var resumePendingAfterRefocus: Boolean = false
    private var resumePendingSinceMs: Long = 0L
    private var waitingFocusRetries: Int = 0
    private var isSyncing: Boolean = false
    private var statusMessage: String = ""

    // Root & themeable views
    private var deckContainer: LinearLayout? = null
    private var topDivider: View? = null
    private var statusDot: View? = null
    private var progressLabel: TextView? = null
    private var switchKeyBtn: FrameLayout? = null
    private var switchKeyIcon: ImageView? = null

    private var syncPill: LinearLayout? = null
    private var syncPillIcon: ImageView? = null
    private var syncPillText: TextView? = null

    private var resetPill: LinearLayout? = null
    private var resetPillIcon: ImageView? = null
    private var resetPillText: TextView? = null

    private var themePill: LinearLayout? = null
    private var themePillIcon: ImageView? = null
    private var themePillText: TextView? = null

    private var skuCard: LinearLayout? = null
    private var skuCodeText: TextView? = null
    private var skuSeqText: TextView? = null
    private var statusSubText: TextView? = null

    private var prevBtn: FrameLayout? = null
    private var prevIcon: ImageView? = null
    private var playBtn: LinearLayout? = null
    private var playIcon: ImageView? = null
    private var playLabel: TextView? = null
    private var stepOneBtn: LinearLayout? = null
    private var stepOneLabel: TextView? = null
    private var stepOneIcon: ImageView? = null
    private var nextBtn: FrameLayout? = null
    private var nextIcon: ImageView? = null

    private var delayTrigger: LinearLayout? = null
    private var delayClockIcon: ImageView? = null
    private var delayValueText: TextView? = null
    private var delayChevronIcon: ImageView? = null

    private var enterToggleBtn: LinearLayout? = null
    private var enterToggleIcon: ImageView? = null
    private var enterToggleLabel: TextView? = null

    private var backspaceBtn: FrameLayout? = null
    private var backspaceIcon: ImageView? = null

    private var newlineBtn: FrameLayout? = null
    private var newlineIcon: ImageView? = null

    // In-IME Delay Picker Overlay (never uses AlertDialog/Spinner so it never crashes on MIUI/Android IME)
    private var delayOverlay: FrameLayout? = null
    private var delaySheet: LinearLayout? = null
    private var delaySheetTitle: TextView? = null
    private var delaySheetCloseBtn: TextView? = null
    private val delayOptionChips = mutableListOf<Pair<DelayOption, TextView>>()

    private val autoFireRunnable = object : Runnable {
        override fun run() {
            if (!isAutoFiring) return
            fireNextEntry(fromAutoLoop = true)
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshUi()
    }

    override fun onCreateInputView(): View {
        delayOptionChips.clear()

        val rootFrame = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val outerCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1f).coerceAtLeast(1)
            )
        }
        topDivider = divider
        outerCol.addView(divider)

        val deck = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(14f), dp(16f), dp(16f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        deckContainer = deck

        // ── Row 1: Top Status & Utility Bar ─────────────────────────────────
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }

        val leftStatus = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8f), dp(8f)).apply {
                rightMargin = dp(8f)
            }
        }
        statusDot = dot

        val prog = TextView(this).apply {
            text = "0/0"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            maxLines = 1
        }
        progressLabel = prog

        val kbSwitchIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_globe)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(14f), dp(14f), Gravity.CENTER)
        }
        switchKeyIcon = kbSwitchIcon
        val kbSwitch = FrameLayout(this).apply {
            contentDescription = "Đổi bàn phím"
            layoutParams = LinearLayout.LayoutParams(dp(28f), dp(28f)).apply {
                leftMargin = dp(8f)
            }
            addView(kbSwitchIcon)
            setOnClickListener { switchToPreviousOrPicker() }
        }
        switchKeyBtn = kbSwitch

        leftStatus.addView(dot)
        leftStatus.addView(prog)
        leftStatus.addView(kbSwitch)

        val pillsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val syncTriple = buildTopPill(R.drawable.ic_sync, "Đồng bộ", marginLeftDp = 0f) {
            triggerKeyboardSync()
        }
        syncPill = syncTriple.first
        syncPillIcon = syncTriple.second
        syncPillText = syncTriple.third

        val resetTriple = buildTopPill(R.drawable.ic_kb_restart, "0", marginLeftDp = 4f) {
            stopAutoFire()
            cursorIndex = 0
            BarcodeQueueStore.setCursor(this, 0)
            pushProgressToCloud("idle")
            statusMessage = if (queue.isNotEmpty()) {
                "Đã đặt lại về lượt 1/${queue.size}"
            } else {
                "Đã đặt lại về mã đầu tiên"
            }
            refreshUi()
        }
        resetPill = resetTriple.first
        resetPillIcon = resetTriple.second
        resetPillText = resetTriple.third

        val themeTriple = buildTopPill(R.drawable.ic_kb_contrast, "Hệ thống", marginLeftDp = 4f) {
            val nextMode = BarcodeQueueStore.cycleThemeMode(this)
            val modeLabel = when (nextMode) {
                BarcodeQueueStore.THEME_LIGHT -> "Chế độ Sáng"
                BarcodeQueueStore.THEME_DARK -> "Chế độ Tối"
                else -> "Tự động theo hệ thống"
            }
            statusMessage = "Giao diện: $modeLabel"
            refreshUi()
        }
        themePill = themeTriple.first
        themePillIcon = themeTriple.second
        themePillText = themeTriple.third

        pillsRow.addView(syncTriple.first)
        pillsRow.addView(resetTriple.first)
        pillsRow.addView(themeTriple.first)

        topRow.addView(leftStatus)
        topRow.addView(pillsRow)
        deck.addView(topRow)

        // ── Row 2: Active SKU Display Box ───────────────────────────────────
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        skuCard = card

        val skuTopLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val codeTv = TextView(this).apply {
            text = "Chưa có mã sản phẩm"
            textSize = 12.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.MIDDLE
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8f)
            }
        }
        skuCodeText = codeTv

        val seqTv = TextView(this).apply {
            text = ""
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
            visibility = View.GONE
        }
        skuSeqText = seqTv

        skuTopLine.addView(codeTv)
        skuTopLine.addView(seqTv)

        val subTv = TextView(this).apply {
            text = "Bấm Đồng bộ để tải danh sách từ QRBatch Web"
            textSize = 12f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(4f), 0, 0)
        }
        statusSubText = subTv

        card.addView(skuTopLine)
        card.addView(subTv)
        deck.addView(card)

        // ── Row 3: Primary Transport & Action Row (44dp | 1fr | 1fr | 44dp) ─
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44f)
            ).apply { bottomMargin = dp(12f) }
        }

        val pIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_chevron_left)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER)
        }
        prevIcon = pIcon
        val pBtn = FrameLayout(this).apply {
            contentDescription = "Mã trước"
            layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f))
            addView(pIcon)
            setOnClickListener {
                stopAutoFire()
                if (queue.isNotEmpty()) {
                    cursorIndex = (cursorIndex - 1).coerceAtLeast(0)
                    BarcodeQueueStore.setCursor(this@BarcodeImeService, cursorIndex)
                    pushProgressToCloud("paused")
                    statusMessage = "Đã lùi về lượt ${(cursorIndex + 1).coerceAtMost(queue.size)}/${queue.size}"
                    refreshUi()
                }
            }
        }
        prevBtn = pBtn

        val plIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_play)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                rightMargin = dp(4f)
            }
        }
        playIcon = plIcon
        val plLabel = TextView(this).apply {
            text = "Tự bắn"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            maxLines = 1
        }
        playLabel = plLabel
        val plBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(44f), 1f).apply {
                leftMargin = dp(8f)
            }
            addView(plIcon)
            addView(plLabel)
            setOnClickListener {
                if (isAutoFiring) {
                    stopAutoFire()
                    pushProgressToCloud("paused")
                    statusMessage = "Đã tạm dừng ở lượt $cursorIndex/${queue.size} (đã đồng bộ)"
                    refreshUi()
                } else {
                    startAutoFire()
                }
            }
        }
        playBtn = plBtn

        val sLabel = TextView(this).apply {
            text = "+1 Mã"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }
        stepOneLabel = sLabel
        val sIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_return)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(16f), dp(16f)).apply {
                leftMargin = dp(4f)
            }
        }
        stepOneIcon = sIcon
        val sBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(44f), 1f).apply {
                leftMargin = dp(8f)
            }
            addView(sLabel)
            addView(sIcon)
            setOnClickListener {
                stopAutoFire()
                if (queue.isEmpty()) {
                    reloadQueueFromStore()
                }
                if (queue.isEmpty()) {
                    statusMessage = "Chưa có danh sách mã — bấm Đồng bộ"
                    refreshUi()
                    return@setOnClickListener
                }
                if (cursorIndex >= queue.size) {
                    cursorIndex = 0
                }
                fireNextEntry(fromAutoLoop = false)
            }
        }
        stepOneBtn = sBtn

        val nIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_chevron_right)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER)
        }
        nextIcon = nIcon
        val nBtn = FrameLayout(this).apply {
            contentDescription = "Mã tiếp theo"
            layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f)).apply {
                leftMargin = dp(8f)
            }
            addView(nIcon)
            setOnClickListener {
                stopAutoFire()
                if (queue.isNotEmpty()) {
                    cursorIndex = (cursorIndex + 1).coerceAtMost(queue.size)
                    BarcodeQueueStore.setCursor(this@BarcodeImeService, cursorIndex)
                    pushProgressToCloud(if (cursorIndex >= queue.size) "completed" else "paused")
                    statusMessage = if (cursorIndex >= queue.size) {
                        "Đã đến cuối danh sách (${queue.size}/${queue.size})"
                    } else {
                        "Đã chuyển đến lượt ${cursorIndex + 1}/${queue.size}"
                    }
                    refreshUi()
                }
            }
        }
        nextBtn = nBtn

        actionRow.addView(pBtn)
        actionRow.addView(plBtn)
        actionRow.addView(sBtn)
        actionRow.addView(nBtn)
        deck.addView(actionRow)

        // ── Row 4: Bottom Controls (Delay Select + Enter + Backspace + Newline) ─
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(36f)
            )
        }

        val clockIv = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_schedule)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(16f), dp(16f)).apply {
                rightMargin = dp(6f)
            }
        }
        delayClockIcon = clockIv

        val delayTv = TextView(this).apply {
            text = "1.0s / mã"
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        delayValueText = delayTv

        val chevronIv = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_expand_more)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(16f), dp(16f)).apply {
                leftMargin = dp(4f)
            }
        }
        delayChevronIcon = chevronIv

        val delayBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10f), 0, dp(8f), 0)
            layoutParams = LinearLayout.LayoutParams(0, dp(36f), 1f)
            addView(clockIv)
            addView(delayTv)
            addView(chevronIv)
            setOnClickListener { showDelayOverlay() }
        }
        delayTrigger = delayBox

        val eIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_return)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(14f), dp(14f)).apply {
                rightMargin = dp(4f)
            }
        }
        enterToggleIcon = eIcon
        val eLabel = TextView(this).apply {
            text = "Enter"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }
        enterToggleLabel = eLabel
        val eBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(9f), 0, dp(9f), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36f)).apply {
                leftMargin = dp(8f)
            }
            addView(eIcon)
            addView(eLabel)
            setOnClickListener {
                val nextMode = BarcodeQueueStore.toggleEnterEnabled(this@BarcodeImeService)
                statusMessage = if (nextMode == BarcodeQueueStore.SUBMIT_NONE) {
                    "Đã tắt tự nhấn Enter sau khi nhập mã"
                } else {
                    "Đã bật tự nhấn Enter sau khi nhập mã"
                }
                refreshUi()
            }
            setOnLongClickListener {
                val nextMode = BarcodeQueueStore.cycleSubmitMode(this@BarcodeImeService)
                statusMessage = when (nextMode) {
                    BarcodeQueueStore.SUBMIT_ACTION -> "Chế độ gửi: Phím Action của bàn phím"
                    BarcodeQueueStore.SUBMIT_NEWLINE -> "Chế độ gửi: Ký tự xuống dòng"
                    BarcodeQueueStore.SUBMIT_NONE -> "Chế độ gửi: Chỉ nhập mã (không Enter)"
                    else -> "Chế độ gửi: Phím Enter (máy bắn mã vạch)"
                }
                refreshUi()
                true
            }
        }
        enterToggleBtn = eBtn

        val bsIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_backspace)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(16f), dp(16f), Gravity.CENTER)
        }
        backspaceIcon = bsIcon
        val bsBtn = FrameLayout(this).apply {
            contentDescription = "Xóa ký tự"
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(36f)).apply {
                leftMargin = dp(4f)
            }
            addView(bsIcon)
            setOnClickListener {
                sendSingleBackspace()
                statusMessage = "Đã gửi phím Backspace"
                refreshUi()
            }
            setOnLongClickListener {
                clearCurrentInputText()
                statusMessage = "Đã xóa toàn bộ ô nhập"
                refreshUi()
                true
            }
        }
        backspaceBtn = bsBtn

        val nlIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_newline)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(16f), dp(16f), Gravity.CENTER)
        }
        newlineIcon = nlIcon
        val nlBtn = FrameLayout(this).apply {
            contentDescription = "Xuống dòng"
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(36f)).apply {
                leftMargin = dp(4f)
            }
            addView(nlIcon)
            setOnClickListener {
                val ic = currentInputConnection
                if (ic != null) {
                    val mode = BarcodeQueueStore.getSubmitMode(this@BarcodeImeService)
                    val targetMode = if (mode == BarcodeQueueStore.SUBMIT_NONE) {
                        BarcodeQueueStore.SUBMIT_ENTER
                    } else {
                        mode
                    }
                    dispatchSubmit(ic, currentInputEditorInfo, targetMode)
                    statusMessage = "Đã gửi phím Xuống dòng"
                    refreshUi()
                }
            }
        }
        newlineBtn = nlBtn

        bottomRow.addView(delayBox)
        bottomRow.addView(eBtn)
        bottomRow.addView(bsBtn)
        bottomRow.addView(nlBtn)
        deck.addView(bottomRow)

        outerCol.addView(deck)
        rootFrame.addView(outerCol)

        // ── In-IME Delay Picker Overlay (3x3 Apple-style Grid) ──────────────
        val overlay = FrameLayout(this).apply {
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            setOnClickListener { hideDelayOverlay() }
        }
        delayOverlay = overlay

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
        delaySheet = sheet

        val sheetHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8f) }
        }

        val sheetTitle = TextView(this).apply {
            text = "Chọn độ trễ (giây / mã)"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        delaySheetTitle = sheetTitle

        val closeBtn = TextView(this).apply {
            text = "Đóng"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
            setOnClickListener { hideDelayOverlay() }
        }
        delaySheetCloseBtn = closeBtn

        sheetHeader.addView(sheetTitle)
        sheetHeader.addView(closeBtn)
        sheet.addView(sheetHeader)

        for (rowIdx in 0 until 3) {
            val gridRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rowIdx > 0) topMargin = dp(6f)
                }
            }
            for (colIdx in 0 until 3) {
                val opt = delayOptions[rowIdx * 3 + colIdx]
                val chip = TextView(this).apply {
                    text = opt.fullLabel
                    textSize = 11.5f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(0, dp(34f), 1f).apply {
                        if (colIdx > 0) leftMargin = dp(6f)
                    }
                    setOnClickListener {
                        BarcodeQueueStore.setFireIntervalMs(this@BarcodeImeService, opt.ms)
                        statusMessage = "Độ trễ nhập: ${opt.fullLabel}"
                        hideDelayOverlay()
                        refreshUi()
                    }
                }
                delayOptionChips.add(opt to chip)
                gridRow.addView(chip)
            }
            sheet.addView(gridRow)
        }

        overlay.addView(sheet)
        rootFrame.addView(overlay)

        reloadQueueFromStore()
        refreshUi()
        return rootFrame
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        hideDelayOverlay()
        reloadQueueFromStore()
        val now = SystemClock.uptimeMillis()
        if (isAutoFiring && cursorIndex < queue.size) {
            waitingFocusRetries = 0
            refreshUi()
        } else if (
            resumePendingAfterRefocus &&
            (now - resumePendingSinceMs) <= 20_000L &&
            queue.isNotEmpty() &&
            cursorIndex < queue.size
        ) {
            resumePendingAfterRefocus = false
            waitingFocusRetries = 0
            isAutoFiring = true
            statusMessage = "Đang tự động nhập tiếp lượt ${cursorIndex + 1}/${queue.size}..."
            refreshUi()
            val delayMs = BarcodeQueueStore.getFireIntervalMs(this).coerceAtLeast(250L)
            handler.removeCallbacks(autoFireRunnable)
            handler.postDelayed(autoFireRunnable, delayMs)
        } else {
            refreshUi()
            if (queue.isNotEmpty() && !isSyncing && FirebaseSyncClient.getChannelId(this).isNotBlank()) {
                pullRemoteProgress(silent = true)
            }
        }
        if (queue.isEmpty() && !isSyncing && FirebaseSyncClient.getChannelId(this).isNotBlank()) {
            triggerKeyboardSync(silent = true)
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (isAutoFiring && cursorIndex < queue.size) {
            resumePendingAfterRefocus = true
            resumePendingSinceMs = SystemClock.uptimeMillis()
            stopAutoFire(clearResume = false)
            pushProgressToCloud("paused")
        } else {
            stopAutoFire(clearResume = true)
        }
        hideDelayOverlay()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        stopAutoFire(clearResume = true)
        super.onDestroy()
    }

    private fun showDelayOverlay() {
        refreshDelayOptionStyles(resolvePalette())
        delayOverlay?.visibility = View.VISIBLE
    }

    private fun hideDelayOverlay() {
        delayOverlay?.visibility = View.GONE
    }

    private fun isDarkActive(): Boolean {
        return when (BarcodeQueueStore.getThemeMode(this)) {
            BarcodeQueueStore.THEME_DARK -> true
            BarcodeQueueStore.THEME_LIGHT -> false
            else -> {
                val mask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                mask == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    private fun resolvePalette(): KbPalette {
        val dark = isDarkActive()
        return if (dark) {
            KbPalette(
                bg = Color.parseColor("#0F1117"),
                cardBg = Color.parseColor("#181B24"),
                pillBg = Color.parseColor("#181B24"),
                border = Color.parseColor("#2D3240"),
                primaryInk = Color.parseColor("#F9FAFB"),
                mutedInk = Color.parseColor("#9CA3AF"),
                primaryAccent = Color.parseColor("#60A5FA"),
                skuInk = Color.parseColor("#10B981"),
                enterActiveBg = Color.parseColor("#1E3A8A"),
                enterActiveBorder = Color.parseColor("#60A5FA"),
                enterActiveInk = Color.parseColor("#DBEAFE"),
                idleDot = Color.parseColor("#6B7280"),
                cobalt = Color.parseColor("#1D4ED8"),
                syncGreen = Color.parseColor("#10B981"),
                syncGreenInk = Color.parseColor("#0F172A"),
                pinAmber = Color.parseColor("#B45309"),
                deleteRed = Color.parseColor("#DC2626"),
                overlayScrim = Color.parseColor("#D90F1117")
            )
        } else {
            KbPalette(
                bg = Color.parseColor("#FFFFFF"),
                cardBg = Color.parseColor("#F8F9FB"),
                pillBg = Color.parseColor("#F3F4F6"),
                border = Color.parseColor("#E5E7EB"),
                primaryInk = Color.parseColor("#111827"),
                mutedInk = Color.parseColor("#6A707E"),
                primaryAccent = Color.parseColor("#1D4ED8"),
                skuInk = Color.parseColor("#1D4ED8"),
                enterActiveBg = Color.parseColor("#EFF6FF"),
                enterActiveBorder = Color.parseColor("#1D4ED8"),
                enterActiveInk = Color.parseColor("#1E40AF"),
                idleDot = Color.parseColor("#9CA3AF"),
                cobalt = Color.parseColor("#1D4ED8"),
                syncGreen = Color.parseColor("#10B981"),
                syncGreenInk = Color.parseColor("#0F172A"),
                pinAmber = Color.parseColor("#B45309"),
                deleteRed = Color.parseColor("#DC2626"),
                overlayScrim = Color.parseColor("#CC111827")
            )
        }
    }

    private fun applySystemBarTint(dark: Boolean, bgColor: Int) {
        try {
            val win = window?.window ?: return
            win.navigationBarColor = bgColor
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                val flags = win.decorView.systemUiVisibility
                @Suppress("DEPRECATION")
                win.decorView.systemUiVisibility = if (dark) {
                    flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
                } else {
                    flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                }
            }
        } catch (_: Exception) {
            // ignore OEM window restrictions
        }
    }

    private fun reloadQueueFromStore() {
        queue = BarcodeQueueStore.loadExpandedQueue(this)
        cursorIndex = BarcodeQueueStore.getCursor(this).coerceIn(0, queue.size)
    }

    private fun startAutoFire() {
        reloadQueueFromStore()
        if (queue.isEmpty()) {
            statusMessage = "Chưa có mã sản phẩm — bấm Đồng bộ trước"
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
        resumePendingAfterRefocus = false
        waitingFocusRetries = 0
        isAutoFiring = true
        statusMessage = "Đang tự động nhập ở lượt ${(cursorIndex + 1).coerceAtMost(queue.size)}/${queue.size}..."
        refreshUi()
        handler.removeCallbacks(autoFireRunnable)
        handler.post(autoFireRunnable)
    }

    private fun stopAutoFire(clearResume: Boolean = true) {
        isAutoFiring = false
        waitingFocusRetries = 0
        handler.removeCallbacks(autoFireRunnable)
        if (clearResume) {
            resumePendingAfterRefocus = false
        }
    }

    private fun fireNextEntry(fromAutoLoop: Boolean) {
        if (queue.isEmpty()) {
            stopAutoFire(clearResume = true)
            refreshUi()
            return
        }
        if (cursorIndex >= queue.size) {
            stopAutoFire(clearResume = true)
            statusMessage = "✓ Đã nhập xong toàn bộ ${queue.size}/${queue.size} mã"
            refreshUi()
            return
        }
        val ic = currentInputConnection
        if (ic == null) {
            if (fromAutoLoop && isAutoFiring && waitingFocusRetries < 15) {
                waitingFocusRetries += 1
                statusMessage = "Đang chờ ô nhập sẵn sàng ($cursorIndex/${queue.size})..."
                refreshUi()
                handler.removeCallbacks(autoFireRunnable)
                handler.postDelayed(autoFireRunnable, 200L)
                return
            }
            resumePendingAfterRefocus = true
            resumePendingSinceMs = SystemClock.uptimeMillis()
            stopAutoFire(clearResume = false)
            statusMessage = "Chờ chạm lại ô nhập để kiểm tiếp ($cursorIndex/${queue.size})"
            refreshUi()
            return
        }

        waitingFocusRetries = 0
        val entry = queue[cursorIndex]
        ic.beginBatchEdit()
        ic.commitText(entry.code, 1)
        ic.endBatchEdit()

        val mode = BarcodeQueueStore.getSubmitMode(this)
        val editorInfo = currentInputEditorInfo
        val submitDelayMs = if (mode != BarcodeQueueStore.SUBMIT_NONE) 35L else 0L
        if (mode != BarcodeQueueStore.SUBMIT_NONE) {
            handler.postDelayed({
                val activeIc = currentInputConnection ?: return@postDelayed
                dispatchSubmit(activeIc, editorInfo, mode)
            }, submitDelayMs)
        }

        cursorIndex += 1
        BarcodeQueueStore.setCursor(this, cursorIndex)

        if (cursorIndex >= queue.size) {
            stopAutoFire(clearResume = true)
            pushProgressToCloud("completed", entry.code)
            statusMessage = "✓ Đã nhập xong toàn bộ ${queue.size}/${queue.size} mã!"
            refreshUi()
            return
        }

        if (!fromAutoLoop) {
            pushProgressToCloud("paused", entry.code)
        } else if (cursorIndex % 5 == 0) {
            pushProgressToCloud("running", entry.code)
        }

        statusMessage = if (fromAutoLoop) {
            "Đang tự động nhập ở lượt $cursorIndex/${queue.size}..."
        } else {
            "Đã nhập +1 mã ($cursorIndex/${queue.size})"
        }
        refreshUi()

        if (fromAutoLoop && isAutoFiring) {
            val delayMs = BarcodeQueueStore.getFireIntervalMs(this)
            handler.removeCallbacks(autoFireRunnable)
            handler.postDelayed(autoFireRunnable, submitDelayMs + delayMs)
        }
    }

    private fun pushProgressToCloud(status: String, lastCode: String = "") {
        val codeToSend = lastCode.ifBlank {
            if (queue.isNotEmpty() && cursorIndex < queue.size) queue[cursorIndex].code else ""
        }
        FirebaseSyncClient.pushCheckProgress(
            context = this,
            cursorIndex = cursorIndex,
            totalSteps = queue.size,
            status = status,
            lastCode = codeToSend
        )
    }

    private fun pullRemoteProgress(silent: Boolean) {
        FirebaseSyncClient.fetchCheckProgress(this) { remote ->
            if (remote == null || isAutoFiring || queue.isEmpty()) return@fetchCheckProgress
            if (remote.totalSteps > 0 && remote.totalSteps != queue.size && remote.cursorIndex > queue.size) {
                return@fetchCheckProgress
            }
            val clamped = remote.cursorIndex.coerceIn(0, queue.size)
            if (clamped != cursorIndex) {
                cursorIndex = clamped
                BarcodeQueueStore.setCursor(this, cursorIndex)
                statusMessage = if (cursorIndex >= queue.size) {
                    "Đã hoàn tất ${queue.size}/${queue.size} (${remote.updatedByLabel})"
                } else {
                    "Tiếp từ lượt ${cursorIndex + 1}/${queue.size} (${remote.updatedByLabel})"
                }
                refreshUi()
            } else if (!silent && remote.status == "paused" && cursorIndex > 0) {
                statusMessage = "Đang tạm dừng lượt $cursorIndex/${queue.size} (${remote.updatedByLabel})"
                refreshUi()
            }
        }
    }

    private fun dispatchSubmit(ic: InputConnection, editorInfo: EditorInfo?, mode: String) {
        when (mode) {
            BarcodeQueueStore.SUBMIT_NONE -> Unit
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

    private fun sendSingleBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val deleted = ic.deleteSurroundingText(1, 0)
        if (!deleted) {
            val now = SystemClock.uptimeMillis()
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL, 0))
            ic.sendKeyEvent(KeyEvent(now, now + 15L, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL, 0))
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
        statusMessage = "Đang đồng bộ danh sách mã mới nhất..."
        refreshUi()
        FirebaseSyncClient.fetchLatest(this, forceApply = true) { res ->
            isSyncing = false
            reloadQueueFromStore()
            statusMessage = if (res.success) {
                "Đã đồng bộ ${queue.size} mã (${BarcodeQueueStore.getProductCount(this)} SP)"
            } else {
                res.message
            }
            refreshUi()
            if (res.success) {
                pullRemoteProgress(silent = silent)
            }
            if (!silent && res.success) {
                Toast.makeText(
                    this,
                    "Đã đồng bộ ${queue.size} mã từ QRBatch Web!",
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
        val dark = isDarkActive()
        val p = resolvePalette()
        applySystemBarTint(dark, p.bg)

        // Root & divider
        deckContainer?.setBackgroundColor(p.bg)
        topDivider?.setBackgroundColor(p.border)

        val total = queue.size
        val clamped = cursorIndex.coerceIn(0, total)
        val isPausedMid = !isAutoFiring && clamped in 1 until total

        // Row 1: Status dot + counter + switcher + 3 pills
        statusDot?.background = makeCircleBg(
            when {
                isAutoFiring -> p.syncGreen
                isPausedMid -> p.pinAmber
                else -> p.idleDot
            }
        )
        progressLabel?.apply {
            text = "$clamped/$total"
            setTextColor(p.primaryInk)
        }
        switchKeyBtn?.background = makeRoundedBg(p.pillBg, 999f, p.border)
        switchKeyIcon?.setColorFilter(p.mutedInk)

        syncPill?.background = makeRoundedBg(p.pillBg, 999f, p.border)
        syncPillIcon?.setColorFilter(p.mutedInk)
        syncPillText?.apply {
            text = if (isSyncing) "Đang tải..." else "Đồng bộ"
            setTextColor(p.primaryInk)
        }

        resetPill?.background = makeRoundedBg(p.pillBg, 999f, p.border)
        resetPillIcon?.setColorFilter(p.mutedInk)
        resetPillText?.setTextColor(p.primaryInk)

        val themeMode = BarcodeQueueStore.getThemeMode(this)
        themePill?.background = makeRoundedBg(p.pillBg, 999f, p.border)
        themePillIcon?.apply {
            setImageResource(
                when (themeMode) {
                    BarcodeQueueStore.THEME_LIGHT -> R.drawable.ic_sun
                    BarcodeQueueStore.THEME_DARK -> R.drawable.ic_moon
                    else -> R.drawable.ic_kb_contrast
                }
            )
            setColorFilter(p.primaryAccent)
        }
        themePillText?.apply {
            text = when (themeMode) {
                BarcodeQueueStore.THEME_LIGHT -> "Sáng"
                BarcodeQueueStore.THEME_DARK -> "Tối"
                else -> "Hệ thống"
            }
            setTextColor(p.primaryInk)
        }

        // Row 2: Active SKU Display Box
        skuCard?.background = makeRoundedBg(p.cardBg, 14f, p.border)
        if (total == 0) {
            skuCodeText?.apply {
                text = "Chưa có danh sách mã sản phẩm"
                setTextColor(p.mutedInk)
            }
            skuSeqText?.visibility = View.GONE
            statusSubText?.apply {
                text = statusMessage.ifBlank { "Mở QRBatch Web đồng bộ rồi bấm Đồng bộ" }
                setTextColor(p.mutedInk)
            }
        } else if (clamped >= total) {
            skuCodeText?.apply {
                text = "✓ Hoàn tất $total/$total mã"
                setTextColor(p.skuInk)
            }
            skuSeqText?.visibility = View.GONE
            statusSubText?.apply {
                text = statusMessage.ifBlank { "Bấm Tự bắn để chạy lại từ đầu hoặc đặt lại về 0" }
                setTextColor(p.mutedInk)
            }
        } else {
            val nextEntry = queue[clamped]
            skuCodeText?.apply {
                text = nextEntry.code
                setTextColor(p.skuInk)
            }
            if (nextEntry.totalForProduct > 1) {
                skuSeqText?.apply {
                    visibility = View.VISIBLE
                    text = "(${nextEntry.seq}/${nextEntry.totalForProduct})"
                    setTextColor(p.skuInk)
                }
            } else {
                skuSeqText?.visibility = View.GONE
            }
            val defaultSub = when {
                isPausedMid -> "Đã tạm dừng ở lượt $clamped/$total"
                nextEntry.name.isNotBlank() -> nextEntry.name
                else -> "Sẵn sàng nhập mã lượt ${clamped + 1}/$total"
            }
            statusSubText?.apply {
                text = statusMessage.ifBlank { defaultSub }
                setTextColor(p.mutedInk)
            }
        }

        // Row 3: Primary Transport & Action Row
        prevBtn?.background = makeRoundedBg(p.pillBg, 12f, p.border)
        prevIcon?.setColorFilter(p.primaryInk)
        nextBtn?.background = makeRoundedBg(p.pillBg, 12f, p.border)
        nextIcon?.setColorFilter(p.primaryInk)

        playBtn?.background = makeRoundedBg(p.cobalt, 12f)
        playIcon?.apply {
            setImageResource(if (isAutoFiring) R.drawable.ic_kb_pause else R.drawable.ic_kb_play)
            setColorFilter(Color.WHITE)
        }
        playLabel?.text = when {
            isAutoFiring -> "Tạm dừng"
            isPausedMid -> "Tiếp"
            else -> "Tự bắn"
        }

        stepOneBtn?.background = makeRoundedBg(p.syncGreen, 12f)
        stepOneLabel?.setTextColor(p.syncGreenInk)
        stepOneIcon?.setColorFilter(p.syncGreenInk)

        // Row 4: Bottom Controls
        delayTrigger?.background = makeRoundedBg(p.pillBg, 12f, p.border)
        delayClockIcon?.setColorFilter(p.primaryAccent)
        delayChevronIcon?.setColorFilter(p.mutedInk)
        val currentMs = BarcodeQueueStore.getFireIntervalMs(this)
        delayValueText?.apply {
            text = formatDelayLabel(currentMs)
            setTextColor(p.primaryInk)
        }

        val submitMode = BarcodeQueueStore.getSubmitMode(this)
        val enterActive = submitMode != BarcodeQueueStore.SUBMIT_NONE
        enterToggleBtn?.background = if (enterActive) {
            makeRoundedBg(p.enterActiveBg, 8f, p.enterActiveBorder)
        } else {
            makeRoundedBg(p.pillBg, 8f, p.border)
        }
        val enterInk = if (enterActive) p.enterActiveInk else p.mutedInk
        enterToggleIcon?.setColorFilter(enterInk)
        enterToggleLabel?.apply {
            text = when (submitMode) {
                BarcodeQueueStore.SUBMIT_ACTION -> "Action"
                BarcodeQueueStore.SUBMIT_NEWLINE -> "Dòng"
                else -> "Enter"
            }
            setTextColor(enterInk)
        }

        backspaceBtn?.background = makeRoundedBg(p.pillBg, 8f, p.border)
        backspaceIcon?.setColorFilter(p.deleteRed)

        newlineBtn?.background = makeRoundedBg(p.pillBg, 8f, p.border)
        newlineIcon?.setColorFilter(p.mutedInk)

        if (delayOverlay?.visibility == View.VISIBLE) {
            refreshDelayOptionStyles(p)
        }
    }

    private fun refreshDelayOptionStyles(p: KbPalette) {
        delayOverlay?.setBackgroundColor(p.overlayScrim)
        delaySheet?.background = makeRoundedBg(p.bg, 16f, p.border)
        delaySheetTitle?.setTextColor(p.primaryInk)
        delaySheetCloseBtn?.apply {
            background = makeRoundedBg(p.pillBg, 999f, p.border)
            setTextColor(p.primaryInk)
        }
        val currentMs = BarcodeQueueStore.getFireIntervalMs(this)
        delayOptionChips.forEach { (opt, view) ->
            val selected = opt.ms == currentMs
            view.background = if (selected) {
                makeRoundedBg(p.enterActiveBg, 10f, p.enterActiveBorder)
            } else {
                makeRoundedBg(p.pillBg, 10f, p.border)
            }
            view.setTextColor(if (selected) p.enterActiveInk else p.primaryInk)
        }
    }

    private fun formatDelayLabel(ms: Long): String {
        val preset = delayOptions.firstOrNull { it.ms == ms }
        if (preset != null) return preset.fullLabel
        val sec = ms / 1000.0
        val clean = if (ms % 100L == 0L) String.format(Locale.US, "%.1fs", sec) else String.format(Locale.US, "%.2fs", sec)
        return "$clean / mã"
    }

    private fun buildTopPill(
        iconRes: Int,
        label: String,
        marginLeftDp: Float,
        onClick: () -> Unit
    ): Triple<LinearLayout, ImageView, TextView> {
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(14f), dp(14f)).apply {
                rightMargin = dp(4f)
            }
        }
        val tv = TextView(this).apply {
            text = label
            textSize = 11f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
        }
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8f), 0, dp(8f), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(28f)
            ).apply {
                if (marginLeftDp > 0f) leftMargin = dp(marginLeftDp)
            }
            addView(icon)
            addView(tv)
            setOnClickListener { onClick() }
        }
        return Triple(pill, icon, tv)
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

    private fun makeRoundedBg(colorInt: Int, radiusDp: Float, strokeInt: Int? = null): GradientDrawable {
        return GradientDrawable().apply {
            setColor(colorInt)
            cornerRadius = radiusDp * resources.displayMetrics.density
            if (strokeInt != null) {
                setStroke(dp(1f).coerceAtLeast(1), strokeInt)
            }
        }
    }

    private fun makeCircleBg(colorInt: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(colorInt)
        }
    }
}
