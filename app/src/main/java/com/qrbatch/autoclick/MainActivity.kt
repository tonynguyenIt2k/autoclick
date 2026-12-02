package com.qrbatch.autoclick

import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowInsetsControllerCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class MainActivity : AppCompatActivity() {

    private data class Palette(
        val bg: String,
        val cardBg: String,
        val cardBorder: String,
        val inputBg: String,
        val inputBorder: String,
        val textPrimary: String,
        val textSecondary: String,
        val textMuted: String,
        val divider: String,
        val summaryBg: String,
        val summaryBorder: String,
        val summaryAccent: String,
        val pillIdleBg: String,
        val pillIdleText: String,
        val pillActiveBg: String,
        val pillActiveBorder: String,
        val btnSecBg: String,
        val btnSecBorder: String,
        val btnSecText: String,
        val btnSolidDarkBg: String,
        val btnSolidDarkBorder: String,
        val iconBtnBg: String,
        val iconBtnBorder: String,
        val iconBtnText: String,
        val syncOkBg: String,
        val syncOkBorder: String,
        val syncOkText: String,
        val warnBg: String,
        val warnBorder: String,
        val warnTitle: String,
        val warnText: String,
        val updateBg: String,
        val updateBorder: String,
        val updateTitle: String,
        val updateText: String,
        val bottomBarBg: String,
        val bottomBarBorder: String
    )

    private val darkPalette = Palette(
        bg = "#0F172A",
        cardBg = "#1E293B",
        cardBorder = "#334155",
        inputBg = "#0F172A",
        inputBorder = "#334155",
        textPrimary = "#F8FAFC",
        textSecondary = "#94A3B8",
        textMuted = "#64748B",
        divider = "#334155",
        summaryBg = "#172554",
        summaryBorder = "#1E3A8A",
        summaryAccent = "#60A5FA",
        pillIdleBg = "#334155",
        pillIdleText = "#CBD5E1",
        pillActiveBg = "#1D4ED8",
        pillActiveBorder = "#60A5FA",
        btnSecBg = "#334155",
        btnSecBorder = "#475569",
        btnSecText = "#E2E8F0",
        btnSolidDarkBg = "#020617",
        btnSolidDarkBorder = "#334155",
        iconBtnBg = "#1E293B",
        iconBtnBorder = "#334155",
        iconBtnText = "#CBD5E1",
        syncOkBg = "#064E3B",
        syncOkBorder = "#065F46",
        syncOkText = "#34D399",
        warnBg = "#451A03",
        warnBorder = "#92400E",
        warnTitle = "#FDE68A",
        warnText = "#FCD34D",
        updateBg = "#172554",
        updateBorder = "#2563EB",
        updateTitle = "#DBEAFE",
        updateText = "#93C5FD",
        bottomBarBg = "#0F172A",
        bottomBarBorder = "#1E293B"
    )

    private val lightPalette = Palette(
        bg = "#F1F5F9",
        cardBg = "#FFFFFF",
        cardBorder = "#E2E8F0",
        inputBg = "#F8FAFC",
        inputBorder = "#CBD5E1",
        textPrimary = "#0F172A",
        textSecondary = "#64748B",
        textMuted = "#94A3B8",
        divider = "#E2E8F0",
        summaryBg = "#EFF6FF",
        summaryBorder = "#BFDBFE",
        summaryAccent = "#1D4ED8",
        pillIdleBg = "#F1F5F9",
        pillIdleText = "#475569",
        pillActiveBg = "#1D4ED8",
        pillActiveBorder = "#60A5FA",
        btnSecBg = "#F1F5F9",
        btnSecBorder = "#CBD5E1",
        btnSecText = "#334155",
        btnSolidDarkBg = "#0F172A",
        btnSolidDarkBorder = "#0F172A",
        iconBtnBg = "#FFFFFF",
        iconBtnBorder = "#CBD5E1",
        iconBtnText = "#334155",
        syncOkBg = "#ECFDF5",
        syncOkBorder = "#A7F3D0",
        syncOkText = "#059669",
        warnBg = "#FFFBEB",
        warnBorder = "#FDE68A",
        warnTitle = "#92400E",
        warnText = "#78350F",
        updateBg = "#EFF6FF",
        updateBorder = "#93C5FD",
        updateTitle = "#1E3A8A",
        updateText = "#1E40AF",
        bottomBarBg = "#FFFFFF",
        bottomBarBorder = "#E2E8F0"
    )

    private lateinit var pal: Palette
    private var isDarkTheme = true

    private lateinit var headerSyncBadge: TextView
    private lateinit var permSummaryBadge: TextView
    private lateinit var permToggleText: TextView
    private lateinit var permDetailsContainer: LinearLayout
    private lateinit var overlayBadge: TextView
    private lateinit var accBadge: TextView

    private lateinit var summaryTimeValue: TextView
    private lateinit var summaryCountValue: TextView
    private lateinit var summaryPointValue: TextView
    private lateinit var pointsCountNumber: TextView

    private lateinit var firebaseStatusText: TextView
    private lateinit var rootFrame: FrameLayout
    private lateinit var mainDashboardContainer: LinearLayout
    private lateinit var autoClickScrollView: ScrollView
    private lateinit var accountSyncScrollView: ScrollView
    private lateinit var launchCtaWrapper: LinearLayout
    private lateinit var navAutoClickTab: LinearLayout
    private lateinit var navAccountTab: LinearLayout
    private lateinit var navAutoClickIcon: TextView
    private lateinit var navAutoClickLabel: TextView
    private lateinit var navAccountIcon: TextView
    private lateinit var navAccountLabel: TextView
    private var activeTabIndex = 0
    private var gateOverlay: FrameLayout? = null
    private var welcomeOverlay: LinearLayout? = null
    private lateinit var qrAccountStatusText: TextView
    private lateinit var scanQrLoginBtn: TextView
    private lateinit var logoutQrBtn: TextView
    private lateinit var launchBtn: TextView

    private lateinit var updateBannerCard: LinearLayout
    private lateinit var updateTitleText: TextView
    private lateinit var updateNotesText: TextView
    private lateinit var updateActionBtn: TextView

    private lateinit var intervalInput: EditText
    private lateinit var totalInput: EditText
    private lateinit var delayInput: EditText
    private lateinit var offsetInput: EditText
    private lateinit var channelInput: EditText
    private lateinit var jsonPayloadInput: EditText
    private lateinit var autoSyncCheck: CheckBox
    private lateinit var keepPointsCheck: CheckBox

    private val speedPresetViews = mutableListOf<Pair<Long, TextView>>()
    private val pollHandler = Handler(Looper.getMainLooper())
    private var isProgrammaticUpdate = false
    private var permExpanded = false
    private var userToggledPerm = false
    private var pendingUpdate: AppUpdater.UpdateInfo? = null
    private var isDownloadingUpdate = false
    private var promptedVersionName: String = ""

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val raw = result.contents?.trim().orEmpty()
        if (raw.isEmpty()) return@registerForActivityResult

        // Mobile app uses its square QR camera strictly to approve Web Login QR (qrbatch://weblogin?s=qrs_...)
        val webSessionId = QrAuthHelper.parseWebLoginSessionId(raw)
        if (webSessionId == null) {
            Toast.makeText(
                this,
                "Mã QR không phải mã đăng nhập Web QRBatch. Hãy mở tab Mã QR App trên trình duyệt máy tính.",
                Toast.LENGTH_LONG
            ).show()
            return@registerForActivityResult
        }

        if (!QrAuthHelper.isLoggedIn(this)) {
            AlertDialog.Builder(this)
                .setTitle("App điện thoại chưa đăng nhập")
                .setMessage(
                    "Vui lòng đăng nhập trên ứng dụng bằng Email/Mật khẩu hoặc Google trước khi quét mã QR cho Web."
                )
                .setPositiveButton("Đã hiểu", null)
                .show()
            return@registerForActivityResult
        }

        promptConfirmWebQrLogin(webSessionId)
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (FirebaseSyncClient.isAutoSyncEnabled(this@MainActivity)) {
                triggerFirebaseSync(forceApply = false, showToast = false)
            }
            pollHandler.postDelayed(this, 4000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uiPrefs = getSharedPreferences("qrbatch_ui_prefs", MODE_PRIVATE)
        isDarkTheme = uiPrefs.getBoolean("is_dark_mode", true)
        pal = if (isDarkTheme) darkPalette else lightPalette

        window.statusBarColor = Color.parseColor(pal.bg)
        window.navigationBarColor = Color.parseColor(pal.bottomBarBg)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }

        rootFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor(pal.bg))
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(pal.bg))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        mainDashboardContainer = rootLayout

        val pageHost = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        autoClickScrollView = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(16f), dp(16f), dp(22f))
        }

        // ============================================================
        // HEADER SECTION (Matches pasted dark/light mobile mockup)
        // ============================================================
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16f) }
        }

        val headerLeft = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(10f)
            }
        }

        val titleLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleLine.addView(TextView(this).apply {
            text = "QRBatch Auto Click"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
        })

        headerSyncBadge = TextView(this).apply {
            text = "● Đang chờ đồng bộ"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textSecondary))
            background = makeRoundedBg(pal.cardBg, 99f, pal.cardBorder)
            setPadding(dp(8f), dp(3f), dp(8f), dp(3f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6f)
            }
            setOnClickListener { switchMainTab(1) }
        }

        val subtitleLine = TextView(this).apply {
            text = "Tự động chạm đồng bộ theo nhịp và số lượng của web QRBatch"
            textSize = 12f
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, dp(4f), 0, 0)
            setLineSpacing(dp(2f).toFloat(), 1f)
        }

        val metaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        metaRow.addView(headerSyncBadge)
        metaRow.addView(TextView(this).apply {
            text = "v${AppUpdater.CURRENT_VERSION_NAME} · Cập nhật"
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(pal.summaryAccent))
            background = makeRoundedBg(pal.summaryBg, 99f, pal.summaryBorder)
            setPadding(dp(8f), dp(3f), dp(8f), dp(3f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                leftMargin = dp(6f)
                topMargin = dp(6f)
            }
            setOnClickListener { checkAppUpdate(manual = true) }
        })

        headerLeft.addView(titleLine)
        headerLeft.addView(subtitleLine)
        headerLeft.addView(metaRow)

        val headerActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }

        val themeBtn = makeHeaderIconBtn(if (isDarkTheme) "☀" else "☾") {
            saveInputsToConfig()
            uiPrefs.edit().putBoolean("is_dark_mode", !isDarkTheme).apply()
            recreate()
        }
        val helpBtn = makeHeaderIconBtn("?") {
            showHelpDialog()
        }.apply {
            val lp = layoutParams as LinearLayout.LayoutParams
            lp.leftMargin = dp(8f)
            layoutParams = lp
        }

        headerActions.addView(themeBtn)
        headerActions.addView(helpBtn)
        headerRow.addView(headerLeft)
        headerRow.addView(headerActions)
        content.addView(headerRow)

        // ============================================================
        // DYNAMIC UPDATE BANNER CARD (Hidden unless newer APK exists)
        // ============================================================
        updateBannerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(pal.updateBg, 16f, pal.updateBorder)
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }
        updateTitleText = TextView(this).apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.updateTitle))
        }
        updateNotesText = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(pal.updateText))
            setPadding(0, dp(4f), 0, dp(10f))
        }
        updateActionBtn = TextView(this).apply {
            text = "Tải & Cập nhật ngay"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg("#2563EB", 12f)
            setPadding(dp(14f), dp(11f), dp(14f), dp(11f))
            setOnClickListener { startApkUpdateDownload() }
        }
        updateBannerCard.addView(updateTitleText)
        updateBannerCard.addView(updateNotesText)
        updateBannerCard.addView(updateActionBtn)
        content.addView(updateBannerCard)

        // ============================================================
        // CARD 1: PERMISSIONS (Auto-collapses when both granted!)
        // ============================================================
        val permCard = makeCardContainer()
        val permHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                userToggledPerm = true
                permExpanded = !permExpanded
                applyPermExpandedState()
            }
        }
        permHeaderRow.addView(TextView(this).apply {
            text = "1. Quyền hệ thống"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        permSummaryBadge = TextView(this).apply {
            text = "Cần cấp quyền"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8f), dp(3f), dp(8f), dp(3f))
        }
        permToggleText = TextView(this).apply {
            text = "▾"
            textSize = 14f
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(dp(8f), 0, 0, 0)
        }
        permHeaderRow.addView(permSummaryBadge)
        permHeaderRow.addView(permToggleText)
        permCard.addView(permHeaderRow)

        permDetailsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10f), 0, 0)
        }
        overlayBadge = makeStatusText()
        accBadge = makeStatusText()

        permDetailsContainer.addView(
            makePermissionRow("Hiển thị trên ứng dụng khác", overlayBadge, "Cấp quyền") {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        )
        permDetailsContainer.addView(makeDivider())
        permDetailsContainer.addView(
            makePermissionRow("Dịch vụ Trợ năng (Accessibility)", accBadge, "Bật ngay") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        )
        permDetailsContainer.addView(makeDivider())

        val restrictedBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(pal.warnBg, 12f, pal.warnBorder)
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
            setTextColor(Color.parseColor(pal.warnTitle))
        })
        restrictedBox.addView(TextView(this).apply {
            text = "Bấm nút dưới → mở Thông tin ứng dụng → chạm (⋮) góc phải hoặc cuộn xuống cuối → bật “Cho phép cài đặt bị hạn chế”, rồi quay lại bật Trợ năng."
            textSize = 11.5f
            setTextColor(Color.parseColor(pal.warnText))
            setPadding(0, dp(4f), 0, dp(8f))
            setLineSpacing(dp(2f).toFloat(), 1f)
        })
        restrictedBox.addView(
            makeSecondaryButton("Mở Thông tin ứng dụng để mở khóa") {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        )
        permDetailsContainer.addView(restrictedBox)
        permCard.addView(permDetailsContainer)
        content.addView(permCard)

        // ============================================================
        // CARD 2: RHYTHM & CLICKS (Exact match to Section2_RhythmAndClicks)
        // ============================================================
        val timingCard = makeCardContainer()

        val timingHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        timingHeader.addView(TextView(this).apply {
            text = "2. Nhịp chạy & số lượt chạm"
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        timingHeader.addView(TextView(this).apply {
            text = "Tự động tính"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.summaryAccent))
            background = makeRoundedBg(pal.summaryBg, 99f, pal.summaryBorder)
            setPadding(dp(9f), dp(3f), dp(9f), dp(3f))
        })
        timingCard.addView(timingHeader)

        // 3-Column Summary Metric Strip
        val summaryStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBg(pal.summaryBg, 13f, pal.summaryBorder)
            setPadding(dp(8f), dp(10f), dp(8f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }
        summaryTimeValue = makeSummaryMetricValue("21,0s")
        summaryCountValue = makeSummaryMetricValue("15 lượt")
        summaryPointValue = makeSummaryMetricValue("1 điểm")

        summaryStrip.addView(makeSummaryMetricCell("Ước tính", summaryTimeValue))
        summaryStrip.addView(makeVerticalDivider(pal.summaryBorder))
        summaryStrip.addView(makeSummaryMetricCell("Số lượt", summaryCountValue))
        summaryStrip.addView(makeVerticalDivider(pal.summaryBorder))
        summaryStrip.addView(makeSummaryMetricCell("Mục tiêu", summaryPointValue))
        timingCard.addView(summaryStrip)

        // Primary 2-column inputs (48dp height, bold 16sp)
        intervalInput = makeNumberInput(AutoClickConfig.current.intervalMs.toString(), large = true)
        totalInput = makeNumberInput(AutoClickConfig.current.totalCycles.toString(), large = true)
        delayInput = makeNumberInput(AutoClickConfig.current.startDelayMs.toString(), large = false)
        offsetInput = makeNumberInput(AutoClickConfig.current.offsetAfterQrMs.toString(), large = false)

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!isProgrammaticUpdate) {
                    saveInputsToConfig()
                }
                updateSummaryPreview()
            }
        }
        intervalInput.addTextChangedListener(watcher)
        totalInput.addTextChangedListener(watcher)
        delayInput.addTextChangedListener(watcher)
        offsetInput.addTextChangedListener(watcher)

        timingCard.addView(
            makeTwoColRow(
                makeFieldColumn("Chu kỳ chạm (ms)", intervalInput),
                makeFieldColumn("Tổng lượt chạm", totalInput)
            )
        )

        // 5 Quick Interval Pills (0.5s, 1s, 1.2s, 2s, 3s)
        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10f)
                bottomMargin = dp(12f)
            }
        }
        listOf(500L, 1000L, 1200L, 2000L, 3000L).forEachIndexed { idx, ms ->
            val chip = TextView(this).apply {
                text = if (ms % 1000L == 0L) "${ms / 1000}s" else "${ms / 1000.0}s"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(4f), dp(8f), dp(4f), dp(8f))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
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

        // Secondary 2-column inputs (Trễ khởi động & Lệch sau đổi QR)
        timingCard.addView(
            makeTwoColRow(
                makeFieldColumn("Trễ khởi động (ms)", delayInput),
                makeFieldColumn("Lệch sau đổi QR (ms)", offsetInput)
            )
        )

        timingCard.addView(makeDivider(topDp = 14f, bottomDp = 12f))

        // Target points stepper row
        val pointRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val pointLeft = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val pointTitleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pointTitleRow.addView(TextView(this).apply {
            text = "Số điểm chạm trên màn hình: "
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
        })
        pointsCountNumber = TextView(this).apply {
            text = AutoClickConfig.current.points.size.toString()
            textSize = 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(pal.summaryAccent))
        }
        pointTitleRow.addView(pointsCountNumber)
        pointLeft.addView(pointTitleRow)
        pointLeft.addView(TextView(this).apply {
            text = "Mục tiêu gắn trực tiếp lên màn hình"
            textSize = 11f
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, dp(2f), 0, 0)
        })

        val minusPtBtn = makeStepperBtn("−") {
            if (AutoClickConfig.current.points.size > 1) {
                AutoClickConfig.current.points.removeAt(AutoClickConfig.current.points.lastIndex)
                updateSummaryPreview()
            }
        }
        val plusPtBtn = makeStepperBtn("+") {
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

        pointRow.addView(pointLeft)
        pointRow.addView(minusPtBtn)
        pointRow.addView(plusPtBtn)
        timingCard.addView(pointRow)
        content.addView(timingCard)

        autoClickScrollView.addView(content)
        pageHost.addView(autoClickScrollView)

        // ============================================================
        // PAGE 2: DEDICATED ACCOUNT & WEB SYNC PAGE
        // ============================================================
        accountSyncScrollView = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            visibility = View.GONE
        }

        val accountContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(16f), dp(16f), dp(24f))
        }

        val accHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16f) }
        }
        val accHeaderLeft = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(10f)
            }
        }
        accHeaderLeft.addView(TextView(this).apply {
            text = "Tài khoản & Đồng bộ"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
        })
        accHeaderLeft.addView(TextView(this).apply {
            text = "Quét QR đăng nhập cho Web và quản lý đồng bộ Firebase"
            textSize = 12f
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, dp(4f), 0, 0)
            setLineSpacing(dp(2f).toFloat(), 1f)
        })
        val accHeaderActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }
        val accThemeBtn = makeHeaderIconBtn(if (isDarkTheme) "☀" else "☾") {
            saveInputsToConfig()
            uiPrefs.edit().putBoolean("is_dark_mode", !isDarkTheme).apply()
            recreate()
        }
        val accHelpBtn = makeHeaderIconBtn("?") {
            showHelpDialog()
        }.apply {
            val lp = layoutParams as LinearLayout.LayoutParams
            lp.leftMargin = dp(8f)
            layoutParams = lp
        }
        accHeaderActions.addView(accThemeBtn)
        accHeaderActions.addView(accHelpBtn)
        accHeaderRow.addView(accHeaderLeft)
        accHeaderRow.addView(accHeaderActions)
        accountContent.addView(accHeaderRow)

        // Card A: Account & Web QR Login Approval
        val accountCard = makeCardContainer()
        accountCard.addView(TextView(this).apply {
            text = "1. Tài khoản & Đăng nhập Web"
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
            setPadding(0, 0, 0, dp(4f))
        })

        qrAccountStatusText = TextView(this).apply {
            text = "Chưa đăng nhập tài khoản"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.summaryAccent))
            setPadding(0, 0, 0, dp(12f))
        }
        accountCard.addView(qrAccountStatusText)

        scanQrLoginBtn = TextView(this).apply {
            text = "Quét QR đăng nhập cho Web"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#1D4ED8"))
            ).apply { cornerRadius = dp(12f).toFloat() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply { bottomMargin = dp(10f) }
            setOnClickListener { launchQrLoginScanner() }
        }
        accountCard.addView(scanQrLoginBtn)

        val googleCardBtn = makeGoogleSignInButton("Đổi sang tài khoản Google") {
            launchGoogleSignIn()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46f)
            ).apply { bottomMargin = dp(10f) }
        }
        accountCard.addView(googleCardBtn)

        logoutQrBtn = TextView(this).apply {
            text = "Đăng xuất tài khoản"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F87171"))
            background = makeRoundedBg(pal.inputBg, 10f, "#7F1D1D")
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            visibility = View.GONE
            setOnClickListener {
                if (FloatingControlService.isOverlayActive) {
                    stopService(Intent(this@MainActivity, FloatingControlService::class.java))
                }
                QrAuthHelper.clearAccount(this@MainActivity)
                channelInput.setText("")
                refreshQrAccountUi()
                updateAccessGates()
                Toast.makeText(this@MainActivity, "Đã đăng xuất tài khoản.", Toast.LENGTH_SHORT).show()
            }
        }
        accountCard.addView(logoutQrBtn)
        accountContent.addView(accountCard)

        // Card B: Live Firebase Cloud Sync
        val firebaseCard = makeCardContainer()
        firebaseCard.addView(TextView(this).apply {
            text = "2. Đồng bộ Firebase với Web"
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
            setPadding(0, 0, 0, dp(4f))
        })

        firebaseStatusText = TextView(this).apply {
            text = "Đang chờ đồng bộ từ Firebase..."
            textSize = 12f
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, 0, 0, dp(10f))
        }
        firebaseCard.addView(firebaseStatusText)

        firebaseCard.addView(TextView(this).apply {
            text = "Mã kênh đồng bộ Firebase (tự gắn theo tài khoản)"
            textSize = 11.5f
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, 0, 0, dp(5f))
        })

        channelInput = EditText(this).apply {
            setText(FirebaseSyncClient.getChannelId(this@MainActivity))
            hint = "qrb_xxxxxxxxxxxxxxxxxxxx"
            textSize = 13f
            typeface = Typeface.MONOSPACE
            isSingleLine = true
            setTextColor(Color.parseColor(pal.textPrimary))
            setHintTextColor(Color.parseColor(pal.textMuted))
            background = makeRoundedBg(pal.inputBg, 12f, pal.inputBorder)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    FirebaseSyncClient.saveChannelId(this@MainActivity, s?.toString().orEmpty())
                }
            })
        }
        firebaseCard.addView(channelInput)

        val checkTint = ColorStateList.valueOf(Color.parseColor("#3B82F6"))

        autoSyncCheck = CheckBox(this).apply {
            text = "Tự động lấy dữ liệu Firebase (mỗi 4 giây)"
            textSize = 12.5f
            setTextColor(Color.parseColor(pal.textPrimary))
            buttonTintList = checkTint
            isChecked = FirebaseSyncClient.isAutoSyncEnabled(this@MainActivity)
            setPadding(dp(4f), dp(8f), 0, dp(2f))
            setOnCheckedChangeListener { _, checked ->
                FirebaseSyncClient.setAutoSyncEnabled(this@MainActivity, checked)
                if (checked) {
                    triggerFirebaseSync(forceApply = false, showToast = false)
                }
            }
        }
        firebaseCard.addView(autoSyncCheck)

        keepPointsCheck = CheckBox(this).apply {
            text = "Giữ nguyên vị trí điểm chạm đã kéo trên máy"
            textSize = 12.5f
            setTextColor(Color.parseColor(pal.textSecondary))
            buttonTintList = checkTint
            isChecked = FirebaseSyncClient.isKeepLocalPoints(this@MainActivity)
            setPadding(dp(4f), dp(2f), 0, dp(8f))
            setOnCheckedChangeListener { _, checked ->
                FirebaseSyncClient.setKeepLocalPoints(this@MainActivity, checked)
            }
        }
        firebaseCard.addView(keepPointsCheck)

        val fetchFirebaseBtn = TextView(this).apply {
            text = "Lấy dữ liệu từ Firebase ngay"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg("#2563EB", 12f)
            setPadding(dp(12f), dp(11f), dp(12f), dp(11f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4f) }
            setOnClickListener {
                FirebaseSyncClient.saveChannelId(this@MainActivity, channelInput.text.toString())
                triggerFirebaseSync(forceApply = true, showToast = true)
            }
        }
        firebaseCard.addView(fetchFirebaseBtn)
        accountContent.addView(firebaseCard)

        // Card C: Offline JSON Fallback Import
        val jsonCard = makeCardContainer()
        jsonCard.addView(TextView(this).apply {
            text = "3. Nhập cấu hình JSON dự phòng"
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
            setPadding(0, 0, 0, dp(4f))
        })

        jsonCard.addView(TextView(this).apply {
            text = "Khi không có mạng, bấm “Chép JSON” trên trang Tài khoản & Đồng bộ của web QRBatch rồi dán vào đây để cập nhật ngay nhịp chạy và tổng lượt chạm."
            textSize = 12f
            setTextColor(Color.parseColor(pal.textSecondary))
            setLineSpacing(dp(2f).toFloat(), 1f)
            setPadding(0, 0, 0, dp(8f))
        })

        jsonPayloadInput = EditText(this).apply {
            hint = "{\"i\":1200,\"n\":15,...}"
            minLines = 3
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(pal.textPrimary))
            setHintTextColor(Color.parseColor(pal.textMuted))
            background = makeRoundedBg(pal.inputBg, 12f, pal.inputBorder)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        }
        jsonCard.addView(jsonPayloadInput)

        val jsonBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10f) }
        }

        val pasteBtn = makeSecondaryButton("Dán từ bộ nhớ tạm") {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (clipText.isBlank()) {
                Toast.makeText(this, "Bộ nhớ tạm đang trống.", Toast.LENGTH_SHORT).show()
            } else {
                jsonPayloadInput.setText(clipText)
                Toast.makeText(this, "Đã dán JSON. Bấm “Áp dụng” để nạp.", Toast.LENGTH_SHORT).show()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(44f), 1.15f)
        }

        val applyJsonBtn = TextView(this).apply {
            text = "Áp dụng"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg(pal.btnSolidDarkBg, 12f, pal.btnSolidDarkBorder)
            layoutParams = LinearLayout.LayoutParams(0, dp(44f), 0.85f).apply {
                leftMargin = dp(10f)
            }
            setOnClickListener {
                val raw = jsonPayloadInput.text.toString().trim()
                if (raw.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Hãy dán chuỗi JSON trước.", Toast.LENGTH_SHORT).show()
                } else if (AutoClickConfig.applyFromJson(raw, keepPointsCheck.isChecked)) {
                    applyConfigToInputs()
                    Toast.makeText(
                        this@MainActivity,
                        "Đã nạp ${AutoClickConfig.current.totalCycles} lượt, nhịp ${AutoClickConfig.current.intervalMs}ms!",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(this@MainActivity, "Lỗi định dạng JSON QRBatch.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        jsonBtnRow.addView(pasteBtn)
        jsonBtnRow.addView(applyJsonBtn)
        jsonCard.addView(jsonBtnRow)
        accountContent.addView(jsonCard)

        accountSyncScrollView.addView(accountContent)
        pageHost.addView(accountSyncScrollView)

        // ============================================================
        // STICKY LAUNCH CTA (Shown on Auto Click page)
        // ============================================================
        launchCtaWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(pal.bg))
            setPadding(dp(16f), dp(8f), dp(16f), dp(10f))
        }
        launchBtn = TextView(this).apply {
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            minimumHeight = dp(50f)
            setPadding(dp(16f), dp(13f), dp(16f), dp(13f))
            setOnClickListener { handleBottomCtaClick() }
        }
        launchCtaWrapper.addView(launchBtn)

        // ============================================================
        // 2-TAB BOTTOM NAVIGATION BAR (Auto Click | Tài khoản & Đồng bộ)
        // ============================================================
        val bottomNavContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(pal.bottomBarBg))
            elevation = dp(10f).toFloat()
        }
        bottomNavContainer.addView(View(this).apply {
            setBackgroundColor(Color.parseColor(pal.bottomBarBorder))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1f).coerceAtLeast(1)
            )
        })

        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8f), dp(6f), dp(8f), dp(10f))
        }

        navAutoClickIcon = TextView(this).apply {
            text = "⚡"
            textSize = 17f
            gravity = Gravity.CENTER
        }
        navAutoClickLabel = TextView(this).apply {
            text = "Auto Click"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(2f), 0, 0)
        }
        navAutoClickTab = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = dp(48f)
            setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(4f)
            }
            addView(navAutoClickIcon)
            addView(navAutoClickLabel)
            setOnClickListener { switchMainTab(0) }
        }

        navAccountIcon = TextView(this).apply {
            text = "☁"
            textSize = 17f
            gravity = Gravity.CENTER
        }
        navAccountLabel = TextView(this).apply {
            text = "Tài khoản & Đồng bộ"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(2f), 0, 0)
        }
        navAccountTab = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = dp(48f)
            setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(4f)
            }
            addView(navAccountIcon)
            addView(navAccountLabel)
            setOnClickListener { switchMainTab(1) }
        }

        navRow.addView(navAutoClickTab)
        navRow.addView(navAccountTab)
        bottomNavContainer.addView(navRow)

        rootLayout.addView(pageHost)
        rootLayout.addView(launchCtaWrapper)
        rootLayout.addView(bottomNavContainer)
        rootFrame.addView(rootLayout)
        setContentView(rootFrame)

        activeTabIndex = uiPrefs.getInt("active_tab_idx", 0)
        switchMainTab(activeTabIndex)

        updateSummaryPreview()
        refreshPermissionBadges()
        refreshOverlayButtonState()
        refreshQrAccountUi()
        updateAccessGates()
        handleIncomingAuthIntent(intent)
        checkAppUpdate(manual = false)

        val hasSeenWelcome = uiPrefs.getBoolean("has_seen_welcome", false)
        if (!hasSeenWelcome && !QrAuthHelper.isLoggedIn(this)) {
            showWelcomeScreen()
        }
    }

    private fun switchMainTab(tabIndex: Int) {
        activeTabIndex = if (tabIndex == 1) 1 else 0
        getSharedPreferences("qrbatch_ui_prefs", MODE_PRIVATE)
            .edit()
            .putInt("active_tab_idx", activeTabIndex)
            .apply()

        val isAutoClick = activeTabIndex == 0
        autoClickScrollView.visibility = if (isAutoClick) View.VISIBLE else View.GONE
        accountSyncScrollView.visibility = if (isAutoClick) View.GONE else View.VISIBLE
        launchCtaWrapper.visibility = if (isAutoClick) View.VISIBLE else View.GONE

        if (isAutoClick) {
            navAutoClickTab.background = makeRoundedBg(pal.summaryBg, 12f, pal.summaryBorder)
            navAutoClickIcon.setTextColor(Color.parseColor(pal.summaryAccent))
            navAutoClickLabel.setTextColor(Color.parseColor(pal.summaryAccent))

            navAccountTab.background = null
            navAccountIcon.setTextColor(Color.parseColor(pal.textMuted))
            navAccountLabel.setTextColor(Color.parseColor(pal.textSecondary))
        } else {
            navAutoClickTab.background = null
            navAutoClickIcon.setTextColor(Color.parseColor(pal.textMuted))
            navAutoClickLabel.setTextColor(Color.parseColor(pal.textSecondary))

            navAccountTab.background = makeRoundedBg(pal.summaryBg, 12f, pal.summaryBorder)
            navAccountIcon.setTextColor(Color.parseColor(pal.summaryAccent))
            navAccountLabel.setTextColor(Color.parseColor(pal.summaryAccent))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingAuthIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionBadges()
        refreshOverlayButtonState()
        refreshQrAccountUi()
        updateSummaryPreview()
        updateAccessGates()
        pollHandler.removeCallbacks(pollRunnable)
        if (QrAuthHelper.isLoggedIn(this) && FirebaseSyncClient.isAutoSyncEnabled(this)) {
            triggerFirebaseSync(forceApply = false, showToast = false)
            pollHandler.postDelayed(pollRunnable, 4000L)
        }
    }

    override fun onPause() {
        pollHandler.removeCallbacks(pollRunnable)
        super.onPause()
    }

    private fun handleIncomingAuthIntent(incomingIntent: Intent?) {
        val rawUri = incomingIntent?.data?.toString()?.trim().orEmpty()
        if (rawUri.isEmpty() || !rawUri.startsWith("qrbatch://pair")) return

        val parsed = QrAuthHelper.parseQrPayload(rawUri) ?: return
        QrAuthHelper.saveAccount(this, parsed)
        channelInput.setText(parsed.channelId)
        refreshQrAccountUi()
        dismissWelcomeScreen()
        updateAccessGates()

        val label = QrAuthHelper.getAccountLabel(this)
        val method = if (parsed.provider == "google") "Google" else "QR"
        Toast.makeText(
            this,
            "Đăng nhập $method thành công ($label)! Đang đồng bộ Firebase...",
            Toast.LENGTH_LONG
        ).show()
        triggerFirebaseSync(forceApply = true, showToast = false)

        // Clear consumed data so rotation/recreate doesn't re-trigger toast
        incomingIntent?.data = null
    }

    private fun launchGoogleSignIn() {
        try {
            val authUrl = QrAuthHelper.buildGoogleAuthUrl()
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl))
            startActivity(browserIntent)
            Toast.makeText(
                this,
                "Đang mở trình duyệt để đăng nhập Google...",
                Toast.LENGTH_SHORT
            ).show()
        } catch (_: Exception) {
            Toast.makeText(
                this,
                "Không tìm thấy trình duyệt trên máy để mở đăng nhập Google.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun launchQrLoginScanner() {
        val options = ScanOptions().apply {
            setCaptureActivity(QrScanActivity::class.java)
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Đưa mã QR vào khung hình vuông")
            setBeepEnabled(true)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(options)
    }

    private fun updateAccessGates() {
        val loggedIn = QrAuthHelper.isLoggedIn(this)
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = isAccessibilityEnabled()

        if (loggedIn && hasOverlay && hasAcc) {
            gateOverlay?.let {
                rootFrame.removeView(it)
                gateOverlay = null
            }
            mainDashboardContainer.visibility = View.VISIBLE
            return
        }

        mainDashboardContainer.visibility = View.GONE
        val nextGate = if (!loggedIn) {
            buildLoginGateOverlay()
        } else {
            buildPermissionGateOverlay(hasOverlay, hasAcc)
        }

        gateOverlay?.let { rootFrame.removeView(it) }
        gateOverlay = nextGate

        // Keep welcomeOverlay on top if it is currently visible
        val welcomeIdx = welcomeOverlay?.let { rootFrame.indexOfChild(it) } ?: -1
        if (welcomeIdx >= 0) {
            rootFrame.addView(nextGate, welcomeIdx)
        } else {
            rootFrame.addView(nextGate)
        }
    }

    private fun buildLoginGateOverlay(): FrameLayout {
        val wrapper = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor(pal.bg))
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22f), dp(30f), dp(22f), dp(30f))
        }

        // Top Step Header + Theme toggle
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(20f) }
        }
        topRow.addView(TextView(this).apply {
            text = "BƯỚC 1 / 2 · ĐĂNG NHẬP BẮT BUỘC"
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(pal.summaryAccent))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topRow.addView(TextView(this).apply {
            text = "Giới thiệu"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(dp(8f), dp(4f), dp(4f), dp(4f))
            setOnClickListener { showWelcomeScreen() }
        })
        col.addView(topRow)

        val card = makeCardContainer()

        val iconBadge = TextView(this).apply {
            text = "⊞"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.BL_TR,
                intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#4F46E5"))
            ).apply { cornerRadius = dp(16f).toFloat() }
            layoutParams = LinearLayout.LayoutParams(dp(58f), dp(58f)).apply {
                bottomMargin = dp(16f)
            }
        }
        card.addView(iconBadge)

        card.addView(TextView(this).apply {
            text = "Đăng nhập QRBatch"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
        })

        card.addView(TextView(this).apply {
            text = "Đăng nhập bằng tài khoản Email & Mật khẩu hoặc Google để đồng bộ dữ liệu và sử dụng QRBatch Auto Click."
            textSize = 13f
            setTextColor(Color.parseColor(pal.textSecondary))
            setLineSpacing(dp(4f).toFloat(), 1f)
            setPadding(0, dp(8f), 0, dp(16f))
        })

        var isSignUpMode = false
        var isSubmitting = false

        // Segmented toggle: Đăng nhập / Đăng ký mới
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = makeRoundedBg(pal.inputBg, 12f, pal.inputBorder)
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }
        val signInTabBtn = TextView(this).apply {
            text = "Đăng nhập"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(9f), dp(8f), dp(9f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val signUpTabBtn = TextView(this).apply {
            text = "Đăng ký mới"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(9f), dp(8f), dp(9f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        modeRow.addView(signInTabBtn)
        modeRow.addView(signUpTabBtn)
        card.addView(modeRow)

        card.addView(TextView(this).apply {
            text = "Email"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, 0, 0, dp(6f))
        })

        val emailInput = EditText(this).apply {
            hint = "name@example.com"
            textSize = 14f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setTextColor(Color.parseColor(pal.textPrimary))
            setHintTextColor(Color.parseColor(pal.textMuted))
            background = makeRoundedBg(pal.inputBg, 12f, pal.inputBorder)
            setPadding(dp(12f), dp(11f), dp(12f), dp(11f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10f) }
        }
        card.addView(emailInput)

        card.addView(TextView(this).apply {
            text = "Mật khẩu"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, 0, 0, dp(6f))
        })

        val passwordInput = EditText(this).apply {
            hint = "Nhập mật khẩu (tối thiểu 6 ký tự)"
            textSize = 14f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.parseColor(pal.textPrimary))
            setHintTextColor(Color.parseColor(pal.textMuted))
            background = makeRoundedBg(pal.inputBg, 12f, pal.inputBorder)
            setPadding(dp(12f), dp(11f), dp(12f), dp(11f))
        }
        card.addView(passwordInput)

        val loginStatusText = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#F87171"))
            setPadding(0, dp(8f), 0, 0)
            visibility = View.GONE
        }
        card.addView(loginStatusText)

        val emailSubmitBtn = TextView(this).apply {
            text = "Đăng nhập bằng Mật khẩu"
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            minimumHeight = dp(50f)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#1D4ED8"))
            ).apply { cornerRadius = dp(14f).toFloat() }
            setPadding(dp(16f), dp(13f), dp(16f), dp(13f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50f)
            ).apply { topMargin = dp(12f) }
        }
        card.addView(emailSubmitBtn)

        fun applyAuthModeUi() {
            if (isSignUpMode) {
                signInTabBtn.background = null
                signInTabBtn.setTextColor(Color.parseColor(pal.textSecondary))
                signUpTabBtn.background = makeRoundedBg("#2563EB", 9f)
                signUpTabBtn.setTextColor(Color.WHITE)
                emailSubmitBtn.text = if (isSubmitting) "Đang tạo tài khoản..." else "Tạo tài khoản & Đăng nhập"
            } else {
                signUpTabBtn.background = null
                signUpTabBtn.setTextColor(Color.parseColor(pal.textSecondary))
                signInTabBtn.background = makeRoundedBg("#2563EB", 9f)
                signInTabBtn.setTextColor(Color.WHITE)
                emailSubmitBtn.text = if (isSubmitting) "Đang xác thực..." else "Đăng nhập bằng Mật khẩu"
            }
        }
        applyAuthModeUi()

        signInTabBtn.setOnClickListener {
            if (isSubmitting) return@setOnClickListener
            isSignUpMode = false
            loginStatusText.visibility = View.GONE
            applyAuthModeUi()
        }
        signUpTabBtn.setOnClickListener {
            if (isSubmitting) return@setOnClickListener
            isSignUpMode = true
            loginStatusText.visibility = View.GONE
            applyAuthModeUi()
        }

        emailSubmitBtn.setOnClickListener {
            if (isSubmitting) return@setOnClickListener
            val emailVal = emailInput.text?.toString().orEmpty().trim()
            val passVal = passwordInput.text?.toString().orEmpty()
            if (emailVal.isEmpty() || !emailVal.contains("@") || !emailVal.contains(".")) {
                loginStatusText.text = "Vui lòng nhập địa chỉ email hợp lệ."
                loginStatusText.setTextColor(Color.parseColor("#F87171"))
                loginStatusText.visibility = View.VISIBLE
                return@setOnClickListener
            }
            if (passVal.length < 6) {
                loginStatusText.text = "Mật khẩu cần tối thiểu 6 ký tự."
                loginStatusText.setTextColor(Color.parseColor("#F87171"))
                loginStatusText.visibility = View.VISIBLE
                return@setOnClickListener
            }

            isSubmitting = true
            emailSubmitBtn.alpha = 0.7f
            applyAuthModeUi()
            loginStatusText.text = if (isSignUpMode) "Đang tạo tài khoản trên Firebase..." else "Đang xác thực tài khoản..."
            loginStatusText.setTextColor(Color.parseColor(pal.summaryAccent))
            loginStatusText.visibility = View.VISIBLE

            FirebaseSyncClient.authenticateWithEmailPassword(
                context = this@MainActivity,
                email = emailVal,
                password = passVal,
                isSignUp = isSignUpMode
            ) { res ->
                isSubmitting = false
                emailSubmitBtn.alpha = 1f
                applyAuthModeUi()
                if (res.success && QrAuthHelper.isValidChannelId(res.channelId)) {
                    QrAuthHelper.saveAccount(
                        this@MainActivity,
                        QrAuthHelper.QrAccountData(
                            channelId = res.channelId,
                            apkRepo = res.apkRepo,
                            accountLabel = res.email.ifBlank { emailVal },
                            provider = "password"
                        )
                    )
                    channelInput.setText(res.channelId)
                    refreshQrAccountUi()
                    updateAccessGates()
                    Toast.makeText(
                        this@MainActivity,
                        "Đăng nhập thành công!",
                        Toast.LENGTH_SHORT
                    ).show()
                    triggerFirebaseSync(forceApply = true, showToast = false)
                } else {
                    loginStatusText.text = res.message
                    loginStatusText.setTextColor(Color.parseColor("#F87171"))
                    loginStatusText.visibility = View.VISIBLE
                }
            }
        }

        // Divider between Email/Password and Google
        val orRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18f)
                bottomMargin = dp(14f)
            }
        }
        orRow.addView(View(this).apply {
            setBackgroundColor(Color.parseColor(pal.divider))
            layoutParams = LinearLayout.LayoutParams(0, dp(1f), 1f)
        })
        orRow.addView(TextView(this).apply {
            text = "Hoặc"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textMuted))
            setPadding(dp(12f), 0, dp(12f), 0)
        })
        orRow.addView(View(this).apply {
            setBackgroundColor(Color.parseColor(pal.divider))
            layoutParams = LinearLayout.LayoutParams(0, dp(1f), 1f)
        })
        card.addView(orRow)

        val googleBtn = makeGoogleSignInButton("Đăng nhập bằng Google") {
            launchGoogleSignIn()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50f)
            )
        }
        card.addView(googleBtn)

        col.addView(card)
        scroll.addView(col)
        wrapper.addView(scroll)
        return wrapper
    }

    private fun buildPermissionGateOverlay(hasOverlay: Boolean, hasAcc: Boolean): FrameLayout {
        val wrapper = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor(pal.bg))
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22f), dp(28f), dp(22f), dp(28f))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16f) }
        }
        topRow.addView(TextView(this).apply {
            text = "BƯỚC 2 / 2 · CẤP QUYỀN BẮT BUỘC"
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(pal.summaryAccent))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topRow.addView(TextView(this).apply {
            text = "Đăng xuất"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F87171"))
            setPadding(dp(8f), dp(4f), dp(4f), dp(4f))
            setOnClickListener {
                QrAuthHelper.clearAccount(this@MainActivity)
                channelInput.setText("")
                refreshQrAccountUi()
                updateAccessGates()
            }
        })
        col.addView(topRow)

        val card = makeCardContainer()

        val accLabel = QrAuthHelper.getAccountLabel(this)
        card.addView(TextView(this).apply {
            text = "Đã đăng nhập: $accLabel"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.syncOkText))
            setPadding(0, 0, 0, dp(6f))
        })

        card.addView(TextView(this).apply {
            text = "Cấp đủ 2 quyền để vào ứng dụng"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textPrimary))
        })

        card.addView(TextView(this).apply {
            text = "QRBatch Auto Click cần 2 quyền hệ thống bên dưới để vẽ bảng điều khiển nổi và thực hiện thao tác chạm tự động. Sau khi bật đủ 2 quyền, ứng dụng sẽ tự động mở khóa."
            textSize = 12.5f
            setTextColor(Color.parseColor(pal.textSecondary))
            setLineSpacing(dp(4f).toFloat(), 1f)
            setPadding(0, dp(8f), 0, dp(16f))
        })

        // Permission 1: Overlay
        val ovBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(
                if (hasOverlay) pal.syncOkBg else pal.inputBg,
                12f,
                if (hasOverlay) pal.syncOkBorder else pal.inputBorder
            )
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10f) }
        }
        ovBox.addView(TextView(this).apply {
            text = if (hasOverlay) "1. Hiển thị trên ứng dụng khác · Đã cấp ✓" else "1. Hiển thị trên ứng dụng khác · Chưa cấp"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(if (hasOverlay) pal.syncOkText else pal.textPrimary))
        })
        ovBox.addView(TextView(this).apply {
            text = "Cho phép hiển thị thanh HUD nổi và các điểm chạm trên màn hình."
            textSize = 11.5f
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, dp(3f), 0, if (hasOverlay) 0 else dp(10f))
        })
        if (!hasOverlay) {
            ovBox.addView(TextView(this).apply {
                text = "Mở cài đặt cấp quyền nổi →"
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = makeRoundedBg("#2563EB", 10f)
                setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
                setOnClickListener {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                }
            })
        }
        card.addView(ovBox)

        // Permission 2: Accessibility
        val accBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(
                if (hasAcc) pal.syncOkBg else pal.inputBg,
                12f,
                if (hasAcc) pal.syncOkBorder else pal.inputBorder
            )
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        accBox.addView(TextView(this).apply {
            text = if (hasAcc) "2. Dịch vụ Trợ năng (Accessibility) · Đã cấp ✓" else "2. Dịch vụ Trợ năng (Accessibility) · Chưa cấp"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(if (hasAcc) pal.syncOkText else pal.textPrimary))
        })
        accBox.addView(TextView(this).apply {
            text = "Cho phép thực hiện chạm tự động không cần root máy."
            textSize = 11.5f
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(0, dp(3f), 0, if (hasAcc) 0 else dp(10f))
        })
        if (!hasAcc) {
            accBox.addView(TextView(this).apply {
                text = "Mở cài đặt Trợ năng →"
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = makeRoundedBg("#2563EB", 10f)
                setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
                setOnClickListener {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            })
        }
        card.addView(accBox)

        // HyperOS / Android 13+ Restricted Settings Help Card
        val tipBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(pal.warnBg, 12f, pal.warnBorder)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        tipBox.addView(TextView(this).apply {
            text = "Nếu Android báo “Quyền bị hạn chế” (Xiaomi/HyperOS):"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.warnTitle))
        })
        tipBox.addView(TextView(this).apply {
            text = "Bấm nút bên dưới để mở Thông tin ứng dụng → kéo xuống hoặc bấm dấu ⋮ góc trên phải → chọn “Cho phép cài đặt bị hạn chế”, sau đó quay lại bật Trợ năng."
            textSize = 11f
            setTextColor(Color.parseColor(pal.warnText))
            setLineSpacing(dp(3f).toFloat(), 1f)
            setPadding(0, dp(4f), 0, dp(8f))
        })
        tipBox.addView(makeSecondaryButton("Mở Thông tin ứng dụng") {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        })
        card.addView(tipBox)

        val recheckBtn = makeSecondaryButton("Kiểm tra lại quyền & Vào ứng dụng") {
            updateAccessGates()
            if (!Settings.canDrawOverlays(this@MainActivity) || !isAccessibilityEnabled()) {
                Toast.makeText(
                    this@MainActivity,
                    "Vui lòng bật đủ cả 2 quyền trên để tiếp tục.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        card.addView(recheckBtn)

        col.addView(card)
        scroll.addView(col)
        wrapper.addView(scroll)
        return wrapper
    }

    private fun promptConfirmWebQrLogin(sessionId: String) {
        val label = QrAuthHelper.getAccountLabel(this).ifBlank { "QRBatch Mobile" }
        val channel = FirebaseSyncClient.getChannelId(this)
        val repo = AppUpdater.getGithubRepo(this)

        AlertDialog.Builder(this)
            .setTitle("Xác nhận đăng nhập Web?")
            .setMessage(
                "Cho phép trình duyệt máy tính đăng nhập vào phiên QRBatch của bạn?\n\n" +
                    "Tài khoản: $label\n" +
                    "Kênh: $channel"
            )
            .setPositiveButton("Xác nhận đăng nhập") { _, _ ->
                firebaseStatusText.text = "Đang xác nhận đăng nhập cho trình duyệt Web..."
                FirebaseSyncClient.approveWebQrLogin(
                    context = this,
                    sessionId = sessionId,
                    accountLabel = label,
                    apkRepo = repo
                ) { success, msg ->
                    firebaseStatusText.text = msg
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun refreshQrAccountUi() {
        val loggedIn = QrAuthHelper.isLoggedIn(this)
        val label = QrAuthHelper.getAccountLabel(this)
        val provider = QrAuthHelper.getAuthProvider(this)
        if (loggedIn && label.isNotBlank()) {
            val methodPrefix = when (provider) {
                "google" -> "Đã đăng nhập Google"
                "password" -> "Đã đăng nhập Email"
                else -> "Đã đăng nhập"
            }
            qrAccountStatusText.text = "$methodPrefix: $label — sẵn sàng quét QR đăng nhập cho Web"
            qrAccountStatusText.setTextColor(Color.parseColor(pal.syncOkText))
            scanQrLoginBtn.text = "Quét QR đăng nhập cho Web"
            logoutQrBtn.visibility = View.VISIBLE
        } else {
            qrAccountStatusText.text = "Chưa đăng nhập — vui lòng đăng nhập bằng Email/Mật khẩu hoặc Google"
            qrAccountStatusText.setTextColor(Color.parseColor(pal.summaryAccent))
            scanQrLoginBtn.text = "Quét QR đăng nhập cho Web"
            logoutQrBtn.visibility = View.GONE
        }
    }

    private fun showWelcomeScreen() {
        welcomeOverlay?.let { rootFrame.removeView(it) }

        class Slide(val step: String, val icon: String, val title: String, val desc: String)
        val slides = listOf(
            Slide(
                step = "01 / 04",
                icon = "⚡",
                title = "Chào mừng đến với\nQRBatch Auto Click",
                desc = "Tự động chạm đồng bộ theo nhịp chạy mã QR và số lượng sản phẩm từ hệ thống web QRBatch, giúp kiểm kho và nhập hàng nhanh gấp nhiều lần."
            ),
            Slide(
                step = "02 / 04",
                icon = "⊞",
                title = "Quét QR trên App để\nĐăng nhập Web ngay",
                desc = "Khi app điện thoại đã đăng nhập, bạn chỉ cần mở camera quét mã QR hiển thị trên trình duyệt Web và bấm Xác nhận — Web tự động đăng nhập tức thì."
            ),
            Slide(
                step = "03 / 04",
                icon = "◎",
                title = "Bảng nổi HUD &\nBong bóng thông minh",
                desc = "Đặt nhiều điểm chạm trực tiếp lên màn hình, điều chỉnh chu kỳ theo mili-giây và thu gọn thanh điều khiển thành bong bóng nổi ⚡ gọn gàng."
            ),
            Slide(
                step = "04 / 04",
                icon = "↻",
                title = "Đồng bộ Firebase &\nTự động cập nhật APK",
                desc = "Mọi thay đổi bảng Excel trên máy tính được đồng bộ thời gian thực về điện thoại, kèm thông báo tải và cài đặt phiên bản mới ngay trong app."
            )
        )

        var currentIdx = 0

        val overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(pal.bg))
            setPadding(dp(22f), dp(22f), dp(22f), dp(24f))
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Top Skip Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val stepLabel = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(pal.summaryAccent))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val skipBtn = TextView(this).apply {
            text = "Bỏ qua"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.textSecondary))
            setPadding(dp(10f), dp(6f), dp(4f), dp(6f))
            setOnClickListener { dismissWelcomeScreen() }
        }
        topBar.addView(stepLabel)
        topBar.addView(skipBtn)
        overlay.addView(topBar)

        // Center Feature Card
        val centerArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val iconCircle = TextView(this).apply {
            textSize = 36f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.BL_TR,
                intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#4F46E5"))
            ).apply {
                shape = GradientDrawable.OVAL
            }
            layoutParams = LinearLayout.LayoutParams(dp(84f), dp(84f)).apply {
                bottomMargin = dp(24f)
            }
        }

        val slideTitle = TextView(this).apply {
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(pal.textPrimary))
            setLineSpacing(dp(4f).toFloat(), 1f)
        }

        val slideDesc = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(pal.textSecondary))
            setLineSpacing(dp(5f).toFloat(), 1f)
            setPadding(dp(8f), dp(14f), dp(8f), 0)
        }

        val dotsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(28f) }
        }
        val dotViews = List(slides.size) {
            View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(8f), dp(8f)).apply {
                    leftMargin = dp(4f)
                    rightMargin = dp(4f)
                }
            }.also { dotsRow.addView(it) }
        }

        centerArea.addView(iconCircle)
        centerArea.addView(slideTitle)
        centerArea.addView(slideDesc)
        centerArea.addView(dotsRow)
        overlay.addView(centerArea)

        // Bottom Controls
        val bottomArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val primaryCta = TextView(this).apply {
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            minimumHeight = dp(50f)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#1D4ED8"))
            ).apply { cornerRadius = dp(14f).toFloat() }
            setPadding(dp(16f), dp(13f), dp(16f), dp(13f))
        }

        val secondaryCta = makeSecondaryButton("Tiếp tục đến màn hình Đăng nhập") {
            dismissWelcomeScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46f)
            ).apply { topMargin = dp(10f) }
        }

        fun renderSlide() {
            val s = slides[currentIdx]
            stepLabel.text = s.step
            iconCircle.text = s.icon
            slideTitle.text = s.title
            slideDesc.text = s.desc

            dotViews.forEachIndexed { idx, v ->
                val active = idx == currentIdx
                v.layoutParams = LinearLayout.LayoutParams(
                    dp(if (active) 24f else 8f),
                    dp(8f)
                ).apply {
                    leftMargin = dp(4f)
                    rightMargin = dp(4f)
                }
                v.background = makeRoundedBg(
                    if (active) "#2563EB" else pal.cardBorder,
                    99f
                )
            }

            if (currentIdx < slides.lastIndex) {
                primaryCta.text = "Tiếp theo →"
                primaryCta.setOnClickListener {
                    currentIdx++
                    renderSlide()
                }
                secondaryCta.visibility = View.GONE
            } else {
                val alreadyUnlocked = QrAuthHelper.isLoggedIn(this@MainActivity) &&
                    Settings.canDrawOverlays(this@MainActivity) &&
                    isAccessibilityEnabled()
                if (alreadyUnlocked) {
                    primaryCta.text = "Quay lại ứng dụng"
                    primaryCta.setOnClickListener { dismissWelcomeScreen() }
                    secondaryCta.visibility = View.GONE
                } else {
                    primaryCta.text = "Đăng nhập bằng Mật khẩu / Google"
                    primaryCta.setOnClickListener {
                        dismissWelcomeScreen()
                    }
                    secondaryCta.text = "Đăng nhập nhanh bằng Google"
                    secondaryCta.setOnClickListener {
                        dismissWelcomeScreen()
                        launchGoogleSignIn()
                    }
                    secondaryCta.visibility = View.VISIBLE
                }
            }
        }

        bottomArea.addView(primaryCta)
        bottomArea.addView(secondaryCta)
        overlay.addView(bottomArea)

        renderSlide()
        welcomeOverlay = overlay
        rootFrame.addView(overlay)
    }

    private fun dismissWelcomeScreen() {
        getSharedPreferences("qrbatch_ui_prefs", MODE_PRIVATE)
            .edit()
            .putBoolean("has_seen_welcome", true)
            .apply()
        welcomeOverlay?.let {
            rootFrame.removeView(it)
            welcomeOverlay = null
        }
        updateAccessGates()
    }

    private fun showHelpDialog() {
        AlertDialog.Builder(this)
            .setTitle("Hướng dẫn nhanh QRBatch")
            .setMessage(
                "1. Đăng nhập tài khoản bằng Email/Mật khẩu hoặc Google và bật đủ 2 quyền (Hiển thị trên ứng dụng khác + Trợ năng).\n\n" +
                    "2. Sau khi đăng nhập, bạn có thể bấm “Quét QR đăng nhập cho Web” để quét mã QR trên trình duyệt máy tính và đăng nhập Web tức thì.\n\n" +
                    "3. Bấm “Bật bảng điều khiển nổi”, kéo chấm xanh vào nút cần bấm rồi nhấn ▶ Chạy. Bấm “Ẩn” trên thanh nổi để thu gọn thành bong bóng."
            )
            .setPositiveButton("Đã hiểu", null)
            .setNegativeButton("Xem lại giới thiệu") { _, _ ->
                showWelcomeScreen()
            }
            .setNeutralButton("Thông tin ứng dụng") { _, _ ->
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
            .show()
    }

    private fun handleBottomCtaClick() {
        if (FloatingControlService.isOverlayActive) {
            AlertDialog.Builder(this)
                .setTitle("Tắt bảng điều khiển nổi?")
                .setMessage("Bảng điều khiển nổi và các điểm nhấp tự động trên màn hình sẽ tạm dừng hoạt động.")
                .setNegativeButton("Hủy bỏ", null)
                .setPositiveButton("Tắt ngay") { _, _ ->
                    stopService(Intent(this, FloatingControlService::class.java))
                    launchBtn.postDelayed({ refreshOverlayButtonState() }, 160)
                    Toast.makeText(this, "Đã tắt bảng điều khiển nổi.", Toast.LENGTH_SHORT).show()
                }
                .show()
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            permExpanded = true
            applyPermExpandedState()
            Toast.makeText(this, "Vui lòng bật quyền Hiển thị trên ứng dụng khác trước.", Toast.LENGTH_SHORT).show()
            return
        }

        saveInputsToConfig()

        val serviceIntent = Intent(this, FloatingControlService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        Toast.makeText(this, "Đã mở bảng nổi! Kéo tâm ngắm vào nút cần chạm.", Toast.LENGTH_SHORT).show()
        launchBtn.postDelayed({ refreshOverlayButtonState() }, 200)
    }

    private fun checkAppUpdate(
        manual: Boolean,
        fbVersionName: String = "",
        fbVersionCode: Int = 0,
        fbDownloadUrl: String = ""
    ) {
        if (manual) {
            Toast.makeText(this, "Đang kiểm tra phiên bản mới...", Toast.LENGTH_SHORT).show()
        }
        AppUpdater.checkForUpdate(
            context = this,
            fbVersionName = fbVersionName,
            fbVersionCode = fbVersionCode,
            fbDownloadUrl = fbDownloadUrl
        ) { info ->
            if (info.hasUpdate && info.downloadUrl.isNotBlank()) {
                pendingUpdate = info
                updateTitleText.text = "Có phiên bản mới v${info.latestVersion} (hiện tại v${AppUpdater.CURRENT_VERSION_NAME})"
                updateNotesText.text = info.releaseNotes.ifBlank {
                    "Đã có bản APK mới trên GitHub Releases. Bấm nút dưới để tải và cài đặt trực tiếp."
                }
                updateBannerCard.visibility = View.VISIBLE

                if (manual || promptedVersionName != info.latestVersion) {
                    promptedVersionName = info.latestVersion
                    AlertDialog.Builder(this)
                        .setTitle("Có bản cập nhật mới v${info.latestVersion}")
                        .setMessage(updateNotesText.text)
                        .setPositiveButton("Cập nhật ngay") { _, _ ->
                            startApkUpdateDownload()
                        }
                        .setNegativeButton("Để sau", null)
                        .show()
                }
            } else if (manual) {
                Toast.makeText(this, info.statusMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startApkUpdateDownload() {
        val info = pendingUpdate ?: return
        if (isDownloadingUpdate) return
        isDownloadingUpdate = true
        updateActionBtn.text = "Đang tải bản v${info.latestVersion}..."

        AppUpdater.downloadAndInstallApk(
            activity = this,
            apkUrl = info.downloadUrl,
            onProgress = { pct ->
                updateActionBtn.text = "Đang tải bản cập nhật... $pct%"
            },
            onFinished = { ok, msg ->
                isDownloadingUpdate = false
                updateActionBtn.text = if (ok) "Mở cài đặt lại" else "Thử tải lại"
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                if (!ok && !isFinishing) {
                    AlertDialog.Builder(this)
                        .setTitle("Cập nhật trong app gặp lỗi")
                        .setMessage(
                            "$msg\n\nMẹo: Nếu bạn đang nâng cấp từ bản cũ (< v1.8.1) bị khác chữ ký APK, hãy gỡ bản cũ 1 lần rồi tải cài bản mới bằng trình duyệt. Từ v1.8.1 trở đi chữ ký đã được cố định."
                        )
                        .setPositiveButton("Tải bằng trình duyệt") { _, _ ->
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                            } catch (_: Exception) {
                                Toast.makeText(this, "Không mở được trình duyệt.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .setNeutralButton("Thử lại") { _, _ ->
                            startApkUpdateDownload()
                        }
                        .setNegativeButton("Đóng", null)
                        .show()
                }
            }
        )
    }

    private fun triggerFirebaseSync(forceApply: Boolean, showToast: Boolean) {
        if (forceApply) {
            firebaseStatusText.text = "Đang lấy dữ liệu từ Firebase..."
            firebaseStatusText.setTextColor(Color.parseColor(pal.summaryAccent))
        }
        FirebaseSyncClient.fetchLatest(this, forceApply) { res ->
            if (res.success) {
                if (res.changed) {
                    applyConfigToInputs()
                }
                val prodInfo = if (res.productCount > 0) " · ${res.productCount} mã SP" else ""
                firebaseStatusText.text = "${res.message}$prodInfo"
                firebaseStatusText.setTextColor(Color.parseColor(pal.syncOkText))

                headerSyncBadge.text = "● Đã đồng bộ hóa"
                headerSyncBadge.setTextColor(Color.parseColor(pal.syncOkText))
                headerSyncBadge.background = makeRoundedBg(pal.syncOkBg, 99f, pal.syncOkBorder)

                val fbHasNewer = if (res.apkVersionName.isNotBlank()) {
                    AppUpdater.compareVersions(res.apkVersionName, AppUpdater.CURRENT_VERSION_NAME) > 0
                } else {
                    res.apkVersionCode > AppUpdater.CURRENT_VERSION_CODE
                }
                if (res.apkDownloadUrl.startsWith("https://") && fbHasNewer) {
                    checkAppUpdate(
                        manual = false,
                        fbVersionName = res.apkVersionName,
                        fbVersionCode = res.apkVersionCode,
                        fbDownloadUrl = res.apkDownloadUrl
                    )
                }
                if (showToast) {
                    Toast.makeText(
                        this,
                        "Đã cập nhật: ${AutoClickConfig.current.intervalMs}ms · ${AutoClickConfig.current.totalCycles} lượt",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                firebaseStatusText.text = res.message
                firebaseStatusText.setTextColor(Color.parseColor(pal.warnTitle))

                headerSyncBadge.text = "● Chờ đồng bộ"
                headerSyncBadge.setTextColor(Color.parseColor(pal.textSecondary))
                headerSyncBadge.background = makeRoundedBg(pal.cardBg, 99f, pal.cardBorder)

                if (showToast) {
                    Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun applyConfigToInputs() {
        isProgrammaticUpdate = true
        intervalInput.setText(AutoClickConfig.current.intervalMs.toString())
        totalInput.setText(AutoClickConfig.current.totalCycles.toString())
        delayInput.setText(AutoClickConfig.current.startDelayMs.toString())
        offsetInput.setText(AutoClickConfig.current.offsetAfterQrMs.toString())
        isProgrammaticUpdate = false
        updateSummaryPreview()
    }

    private fun saveInputsToConfig() {
        AutoClickConfig.current.intervalMs =
            intervalInput.text.toString().toLongOrNull()?.coerceAtLeast(200L) ?: AutoClickConfig.current.intervalMs
        AutoClickConfig.current.totalCycles =
            totalInput.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: AutoClickConfig.current.totalCycles
        AutoClickConfig.current.startDelayMs =
            delayInput.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: AutoClickConfig.current.startDelayMs
        AutoClickConfig.current.offsetAfterQrMs =
            offsetInput.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: AutoClickConfig.current.offsetAfterQrMs
    }

    private fun applyPermExpandedState() {
        permDetailsContainer.visibility = if (permExpanded) View.VISIBLE else View.GONE
        permToggleText.text = if (permExpanded) "▴" else "▾"
    }

    private fun isAccessibilityEnabled(): Boolean {
        if (AutoClickAccessibilityService.instance != null) return true
        return try {
            val enabledServices = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val fullName = "$packageName/${AutoClickAccessibilityService::class.java.name}"
            val shortName = "$packageName/.AutoClickAccessibilityService"
            enabledServices.split(':').any {
                it.equals(fullName, ignoreCase = true) || it.equals(shortName, ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun refreshPermissionBadges() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = isAccessibilityEnabled()
        val allGranted = hasOverlay && hasAcc

        overlayBadge.text = if (hasOverlay) "Đã bật" else "Chưa bật"
        overlayBadge.setTextColor(Color.parseColor(if (hasOverlay) pal.syncOkText else pal.warnTitle))

        accBadge.text = if (hasAcc) "Đã bật" else "Chưa bật"
        accBadge.setTextColor(Color.parseColor(if (hasAcc) pal.syncOkText else pal.warnTitle))

        if (allGranted) {
            permSummaryBadge.text = "Đã sẵn sàng"
            permSummaryBadge.setTextColor(Color.parseColor(pal.syncOkText))
            permSummaryBadge.background = makeRoundedBg(pal.syncOkBg, 99f, pal.syncOkBorder)
        } else {
            permSummaryBadge.text = "Cần cấp quyền"
            permSummaryBadge.setTextColor(Color.parseColor(pal.warnTitle))
            permSummaryBadge.background = makeRoundedBg(pal.warnBg, 99f, pal.warnBorder)
        }

        if (!userToggledPerm) {
            permExpanded = !allGranted
        }
        applyPermExpandedState()
    }

    private fun refreshOverlayButtonState() {
        val active = FloatingControlService.isOverlayActive
        launchBtn.text = if (active) "⏻  Tắt bảng điều khiển nổi" else "▶  Bật bảng điều khiển nổi"
        val colors = if (active) {
            intArrayOf(Color.parseColor("#DC2626"), Color.parseColor("#E11D48"))
        } else {
            intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#1D4ED8"))
        }
        launchBtn.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors).apply {
            cornerRadius = dp(16f).toFloat()
        }
    }

    private fun updateSummaryPreview() {
        val interval = intervalInput.text.toString().toLongOrNull()?.coerceAtLeast(200L) ?: AutoClickConfig.current.intervalMs
        val total = totalInput.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: AutoClickConfig.current.totalCycles
        val delay = delayInput.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: AutoClickConfig.current.startDelayMs
        val estSec = (interval * total + delay) / 1000.0
        val ptCount = AutoClickConfig.current.points.size

        summaryTimeValue.text = String.format("%.1fs", estSec).replace('.', ',')
        summaryCountValue.text = "$total lượt"
        summaryPointValue.text = "$ptCount điểm"
        pointsCountNumber.text = ptCount.toString()
        refreshPresetStyles(interval)
    }

    private fun refreshPresetStyles(selectedMs: Long) {
        speedPresetViews.forEach { (ms, view) ->
            val isSelected = ms == selectedMs
            view.background = makeRoundedBg(
                colorHex = if (isSelected) pal.pillActiveBg else pal.pillIdleBg,
                radiusDp = 11f,
                strokeHex = if (isSelected) pal.pillActiveBorder else null,
                strokeWidthDp = if (isSelected) 1.5f else 1f
            )
            view.setTextColor(Color.parseColor(if (isSelected) "#FFFFFF" else pal.pillIdleText))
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

    private fun makeCardContainer(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(pal.cardBg, 16f, pal.cardBorder)
            setPadding(dp(16f), dp(15f), dp(16f), dp(16f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }
    }

    private fun makeHeaderIconBtn(symbol: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = symbol
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(pal.iconBtnText))
            background = makeRoundedBg(pal.iconBtnBg, 12f, pal.iconBtnBorder)
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f))
            setOnClickListener { onClick() }
        }
    }

    private fun makeSummaryMetricValue(initial: String): TextView {
        return TextView(this).apply {
            text = initial
            textSize = 13.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(pal.summaryAccent))
        }
    }

    private fun makeSummaryMetricCell(label: String, valueView: TextView): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 10.5f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(pal.textSecondary))
                setPadding(0, 0, 0, dp(2f))
            })
            addView(valueView)
        }
    }

    private fun makeVerticalDivider(colorHex: String): View {
        return View(this).apply {
            setBackgroundColor(Color.parseColor(colorHex))
            layoutParams = LinearLayout.LayoutParams(dp(1f).coerceAtLeast(1), dp(26f))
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
            setPadding(0, dp(5f), 0, dp(5f))
        }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 13f
                setTextColor(Color.parseColor(pal.textPrimary))
            })
            addView(badge)
        }
        val actionBtn = TextView(this).apply {
            text = actionLabel
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.summaryAccent))
            background = makeRoundedBg(pal.summaryBg, 10f, pal.summaryBorder)
            setPadding(dp(12f), dp(7f), dp(12f), dp(7f))
            setOnClickListener { onClick() }
        }
        row.addView(left)
        row.addView(actionBtn)
        return row
    }

    private fun makeDivider(topDp: Float = 6f, bottomDp: Float = 6f): View {
        return View(this).apply {
            setBackgroundColor(Color.parseColor(pal.divider))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1f).coerceAtLeast(1)
            ).apply {
                topMargin = dp(topDp)
                bottomMargin = dp(bottomDp)
            }
        }
    }

    private fun makeNumberInput(initial: String, large: Boolean): EditText {
        return EditText(this).apply {
            setText(initial)
            inputType = InputType.TYPE_CLASS_NUMBER
            textSize = if (large) 16f else 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(pal.textPrimary))
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            background = makeRoundedBg(pal.inputBg, 12f, pal.inputBorder)
            minimumHeight = dp(if (large) 48f else 42f)
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
        }
    }

    private fun makeFieldColumn(label: String, input: EditText): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 11.5f
                setTextColor(Color.parseColor(pal.textSecondary))
                setPadding(0, 0, 0, dp(5f))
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

    private fun makeStepperBtn(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(pal.btnSecText))
            background = makeRoundedBg(pal.btnSecBg, 12f, pal.btnSecBorder)
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f)).apply {
                leftMargin = dp(8f)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeSecondaryButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(pal.btnSecText))
            background = makeRoundedBg(pal.btnSecBg, 12f, pal.btnSecBorder)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            setOnClickListener { onClick() }
        }
    }

    private fun makeGoogleSignInButton(label: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRoundedBg("#FFFFFF", 14f, "#CBD5E1", 1.2f)
            setPadding(dp(16f), dp(10f), dp(16f), dp(10f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }

            addView(TextView(this@MainActivity).apply {
                text = "G"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#4285F4"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(26f), dp(26f)).apply {
                    rightMargin = dp(10f)
                }
            })

            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
            })
        }
    }
}
