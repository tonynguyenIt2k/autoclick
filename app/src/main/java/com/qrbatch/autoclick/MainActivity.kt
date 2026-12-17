package com.qrbatch.autoclick

import android.app.AlertDialog
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox
import java.io.File
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class MainActivity : AppCompatActivity() {

    // Stitch Light / Obsidian Dark Cobalt Design System Tokens
    private var isDarkMode = false
    private var colBg = "#FAF8FF"
    private var colSurfaceLow = "#F2F3FF"
    private var colSurfaceCard = "#FFFFFF"
    private var colOutline = "#C3C6D7"
    private var colDivider = "#E2E7FF"
    private var colInk = "#131B2E"
    private var colInkMuted = "#434655"
    private var colInkSubtle = "#737686"
    private var colPrimary = "#004AC6"
    private var colPrimaryBtn = "#2563EB"
    private var colPrimaryFixed = "#DBE1FF"
    private var colEmeraldBg = "#D8FCEB"
    private var colEmeraldBorder = "#8EE5BE"
    private var colEmeraldText = "#005236"
    private var colEmeraldDot = "#006C49"
    private var colAmberBg = "#FFF3DB"
    private var colAmberBorder = "#F5D08A"
    private var colAmberText = "#653E00"
    private var colError = "#BA1A1A"
    private var colErrorBg = "#FFDAD6"
    private var colScannerDark = "#283044"
    private var colInverseBtnBg = "#131B2E"

    private fun applyThemePalette(dark: Boolean) {
        isDarkMode = dark
        if (dark) {
            colBg = "#0B1120"
            colSurfaceLow = "#172033"
            colSurfaceCard = "#111827"
            colOutline = "#2A364F"
            colDivider = "#1F2A40"
            colInk = "#F1F5F9"
            colInkMuted = "#B6C2D9"
            colInkSubtle = "#8494B2"
            colPrimary = "#60A5FA"
            colPrimaryBtn = "#3B82F6"
            colPrimaryFixed = "#1E3258"
            colEmeraldBg = "#0D2B22"
            colEmeraldBorder = "#1B5E46"
            colEmeraldText = "#6EE7B7"
            colEmeraldDot = "#10B981"
            colAmberBg = "#2C200E"
            colAmberBorder = "#6B4A14"
            colAmberText = "#FCD34D"
            colError = "#F87171"
            colErrorBg = "#3B1518"
            colScannerDark = "#070B14"
            colInverseBtnBg = "#2563EB"
        } else {
            colBg = "#FAF8FF"
            colSurfaceLow = "#F2F3FF"
            colSurfaceCard = "#FFFFFF"
            colOutline = "#C3C6D7"
            colDivider = "#E2E7FF"
            colInk = "#131B2E"
            colInkMuted = "#434655"
            colInkSubtle = "#737686"
            colPrimary = "#004AC6"
            colPrimaryBtn = "#2563EB"
            colPrimaryFixed = "#DBE1FF"
            colEmeraldBg = "#D8FCEB"
            colEmeraldBorder = "#8EE5BE"
            colEmeraldText = "#005236"
            colEmeraldDot = "#006C49"
            colAmberBg = "#FFF3DB"
            colAmberBorder = "#F5D08A"
            colAmberText = "#653E00"
            colError = "#BA1A1A"
            colErrorBg = "#FFDAD6"
            colScannerDark = "#283044"
            colInverseBtnBg = "#131B2E"
        }
    }

    private fun toggleThemeMode() {
        val nextDark = !isDarkMode
        getSharedPreferences("qrbatch_ui_prefs", MODE_PRIVATE)
            .edit()
            .putString("theme_mode", if (nextDark) "dark" else "light")
            .apply()
        AppCompatDelegate.setDefaultNightMode(
            if (nextDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        recreate()
    }

    private lateinit var rootFrame: FrameLayout
    private lateinit var mainWorkspaceFrame: FrameLayout
    private lateinit var dashboardTabContainer: LinearLayout
    private lateinit var sessionsTabContainer: LinearLayout
    private lateinit var qrAccountTabContainer: LinearLayout

    // Dashboard Views
    private lateinit var dashStatusDot: View
    private lateinit var dashSyncAccountText: TextView
    private lateinit var dashSyncPill: LinearLayout
    private lateinit var systemStatusBadge: TextView
    private lateinit var accStatusSubtitle: TextView
    private lateinit var accSwitch: SwitchCompat
    private lateinit var overlayStatusSubtitle: TextView
    private lateinit var overlaySwitch: SwitchCompat
    private lateinit var bankingSafeBox: LinearLayout
    private lateinit var autoDisableAccCheck: CheckBox
    private lateinit var restrictedHelpBox: LinearLayout
    private lateinit var barcodeImeBadge: TextView
    private lateinit var barcodeImeQueueSummary: TextView

    private lateinit var lastSyncTimeLabel: TextView
    private lateinit var metricIntervalValue: TextView
    private lateinit var metricTotalValue: TextView
    private lateinit var metricPointsValue: TextView
    private lateinit var pointsCountNumber: TextView
    private lateinit var manualTuningContainer: LinearLayout
    private lateinit var manualTuningArrow: TextView
    private lateinit var dashSyncNowBtn: LinearLayout

    // Update Banner Views
    private lateinit var updateBannerCard: LinearLayout
    private lateinit var updateTitleText: TextView
    private lateinit var updateNotesText: TextView
    private lateinit var updateActionBtn: TextView

    // Joined Check Session Banner Views
    private lateinit var joinedSessionBanner: LinearLayout
    private lateinit var joinedSessionTitleText: TextView
    private lateinit var joinedSessionSubText: TextView

    // Floating Launch CTA (Tab 0) & Liquid Glass Dock
    private lateinit var floatingLaunchBtn: LinearLayout
    private lateinit var floatingLaunchIcon: ImageView
    private lateinit var floatingLaunchLabel: TextView
    private lateinit var dockTabDashboard: LinearLayout
    private lateinit var dockTabDashboardIcon: ImageView
    private lateinit var dockTabDashboardText: TextView
    private lateinit var dockTabSessions: LinearLayout
    private lateinit var dockTabSessionsIcon: ImageView
    private lateinit var dockTabSessionsText: TextView
    private lateinit var dockTabQr: LinearLayout
    private lateinit var dockTabQrIcon: ImageView
    private lateinit var dockTabQrText: TextView

    // Tab 1 (Check Sessions) Views
    private lateinit var sessionsSummaryBadge: TextView
    private lateinit var sessionsCreateBtn: TextView
    private lateinit var sessionsListContainer: LinearLayout
    private lateinit var sessionsFilterAllBtn: TextView
    private lateinit var sessionsFilterActiveBtn: TextView
    private lateinit var sessionsFilterEndedBtn: TextView
    private var sessionsFilterMode: String = "all"
    private var cachedCheckSessions: List<FirebaseSyncClient.CheckSessionItem> = emptyList()
    private var isLoadingSessions: Boolean = false

    // Tab 2 (QR & Account) Views
    private lateinit var profileAvatarInitial: TextView
    private lateinit var profileAccountName: TextView
    private lateinit var profileProviderSubtitle: TextView
    private lateinit var profileSyncBadge: TextView
    private lateinit var channelCodePreview: TextView
    private lateinit var firebaseStatusText: TextView
    private lateinit var apkVersionStatusPill: TextView
    private lateinit var advancedSectionBody: LinearLayout
    private lateinit var advancedSectionArrow: TextView

    // Inputs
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
    private var isSwitchSyncing = false
    private var activeTabIndex = 0
    private var manualTuningExpanded = false
    private var advancedExpanded = false
    private var gateOverlay: FrameLayout? = null
    private var welcomeOverlay: LinearLayout? = null
    private var pendingUpdate: AppUpdater.UpdateInfo? = null
    private var isDownloadingUpdate = false
    private var promptedVersionName: String = ""

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val raw = result.contents?.trim().orEmpty()
        if (raw.isEmpty()) return@registerForActivityResult

        // 1. Scan QR to join a check session (qrbatch://join?c=...&s=...&o=...)
        val joinSession = QrAuthHelper.parseSessionJoinPayload(raw)
        if (joinSession != null) {
            handleJoinCheckSession(joinSession)
            return@registerForActivityResult
        }

        // 2. Scan QR to approve Web login (qrbatch://weblogin?s=...)
        val webSessionId = QrAuthHelper.parseWebLoginSessionId(raw)
        if (webSessionId != null) {
            if (!QrAuthHelper.isLoggedIn(this)) {
                AlertDialog.Builder(this)
                    .setTitle("App điện thoại chưa đăng nhập")
                    .setMessage(
                        "Vui lòng đăng nhập trên ứng dụng bằng Email/Mật khẩu hoặc Google trước khi phê duyệt QR cho Web."
                    )
                    .setPositiveButton("Đã hiểu", null)
                    .show()
                return@registerForActivityResult
            }
            promptConfirmWebQrLogin(webSessionId)
            return@registerForActivityResult
        }

        // 3. Scan QR to pair/sign in directly (qrbatch://pair?c=...&k=own_... or raw qrb_...)
        val pairPayload = QrAuthHelper.parseQrPayload(raw)
        if (pairPayload != null) {
            QrAuthHelper.saveAccount(this, pairPayload)
            channelInput.setText(pairPayload.channelId)
            refreshQrAccountUi()
            dismissWelcomeScreen()
            updateAccessGates()
            Toast.makeText(
                this,
                "Đăng nhập bằng mã QR thành công! Đang đồng bộ dữ liệu...",
                Toast.LENGTH_SHORT
            ).show()
            triggerFirebaseSync(forceApply = true, showToast = false)
            refreshCheckSessions()
            return@registerForActivityResult
        }

        Toast.makeText(
            this,
            "Mã QR không phải mã tham gia phiên kiểm hoặc mã đăng nhập Web QRBatch.",
            Toast.LENGTH_LONG
        ).show()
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
        val initialUiPrefs = getSharedPreferences("qrbatch_ui_prefs", MODE_PRIVATE)
        val savedDark = initialUiPrefs.getString("theme_mode", "light") == "dark"
        applyThemePalette(savedDark)
        val desiredNightMode = if (savedDark) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        if (AppCompatDelegate.getDefaultNightMode() != desiredNightMode) {
            AppCompatDelegate.setDefaultNightMode(desiredNightMode)
        }
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor(colSurfaceCard)
        window.navigationBarColor = Color.parseColor(colBg)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkMode
            isAppearanceLightNavigationBars = !isDarkMode
        }

        rootFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor(colBg))
        }

        mainWorkspaceFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor(colBg))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Build Tab 0 (Dashboard), Tab 1 (Check Sessions) & Tab 2 (QR & Account)
        dashboardTabContainer = buildDashboardTab()
        sessionsTabContainer = buildSessionsTab()
        sessionsTabContainer.visibility = View.GONE
        qrAccountTabContainer = buildQrAccountTab()
        qrAccountTabContainer.visibility = View.GONE

        mainWorkspaceFrame.addView(dashboardTabContainer)
        mainWorkspaceFrame.addView(sessionsTabContainer)
        mainWorkspaceFrame.addView(qrAccountTabContainer)

        // Floating Primary Action Button (above Liquid Glass Dock on Tab 0)
        floatingLaunchBtn = buildFloatingLaunchCta()
        mainWorkspaceFrame.addView(floatingLaunchBtn)

        // Liquid Glass Floating Bottom Navigation Dock (centered capsule)
        val liquidGlassDock = buildLiquidGlassFloatingDock()
        mainWorkspaceFrame.addView(liquidGlassDock)

        rootFrame.addView(mainWorkspaceFrame)
        setContentView(rootFrame)

        val uiPrefs = getSharedPreferences("qrbatch_ui_prefs", MODE_PRIVATE)
        activeTabIndex = uiPrefs.getInt("active_tab_idx", 0)
        switchMainTab(activeTabIndex)

        updateSummaryPreview()
        refreshSystemStatusUi()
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

    // =========================================================================
    // TAB 0: DASHBOARD (STITCH SCREEN 2)
    // =========================================================================
    private fun buildDashboardTab(): LinearLayout {
        val tabRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(colBg))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Sticky TopAppBar (56dp)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor(colSurfaceCard))
            setPadding(dp(16f), dp(8f), dp(12f), dp(8f))
            elevation = dp(2f).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(58f)
            )
        }

        val logoTile = FrameLayout(this).apply {
            background = makeRoundedBg(colPrimaryFixed, 10f)
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(36f)).apply {
                rightMargin = dp(10f)
            }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_qr_logo)
                setColorFilter(Color.parseColor(colPrimary))
                layoutParams = FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER)
            })
        }
        topBar.addView(logoTile)

        topBar.addView(TextView(this).apply {
            text = "QRBatch Auto Click"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })

        topBar.addView(makeThemeToggleBtn(marginRightDp = 8f))

        val quickQrBtn = FrameLayout(this).apply {
            background = makeRoundedBg(colSurfaceLow, 12f, colDivider)
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(42f))
            isClickable = true
            isFocusable = true
            contentDescription = "Quét mã QR đăng nhập Web"
            setOnClickListener { launchQrLoginScanner() }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_qr_scanner)
                setColorFilter(Color.parseColor(colPrimary))
                layoutParams = FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER)
            })
        }
        topBar.addView(quickQrBtn)

        tabRoot.addView(topBar)
        tabRoot.addView(makeHairline(colOutline))

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Generous bottom padding so cards scroll cleanly behind Floating CTA + Liquid Glass Dock
            setPadding(dp(16f), dp(14f), dp(16f), dp(164f))
        }

        // Synced Account Strip + Version
        val statusStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }

        dashSyncPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBg(colSurfaceLow, 99f, colOutline)
            setPadding(dp(10f), dp(5f), dp(12f), dp(5f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8f)
            }
            setOnClickListener { switchMainTab(2) }
        }
        dashStatusDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(colInkSubtle))
            }
            layoutParams = LinearLayout.LayoutParams(dp(7f), dp(7f)).apply {
                rightMargin = dp(7f)
            }
        }
        dashSyncAccountText = TextView(this).apply {
            text = "Đang chờ đồng bộ..."
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInkMuted))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        dashSyncPill.addView(dashStatusDot)
        dashSyncPill.addView(dashSyncAccountText)

        val versionChip = TextView(this).apply {
            text = "v${AppUpdater.CURRENT_VERSION_NAME}"
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(colPrimary))
            background = makeRoundedBg(colPrimaryFixed, 99f)
            setPadding(dp(10f), dp(5f), dp(10f), dp(5f))
            setOnClickListener { checkAppUpdate(manual = true) }
        }

        statusStrip.addView(dashSyncPill)
        statusStrip.addView(versionChip)
        content.addView(statusStrip)

        // Joined Check Session Banner (Visible when participating in a shared session via QR)
        joinedSessionBanner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBg(colEmeraldBg, 14f, colEmeraldBorder, 1.2f)
            setPadding(dp(14f), dp(12f), dp(12f), dp(12f))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }
        val joinedTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(10f)
            }
        }
        joinedSessionTitleText = TextView(this).apply {
            text = "Đang kiểm chung"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colEmeraldText))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        joinedSessionSubText = TextView(this).apply {
            text = "Đồng bộ trực tiếp tiến độ & bảng mã"
            textSize = 11.5f
            setTextColor(Color.parseColor(colEmeraldText))
            setPadding(0, dp(2f), 0, 0)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        joinedTextCol.addView(joinedSessionTitleText)
        joinedTextCol.addView(joinedSessionSubText)
        val leaveSessionBtn = TextView(this).apply {
            text = "Rời phiên"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colError))
            background = makeRoundedBg(colSurfaceCard, 10f, colError, 1f)
            setPadding(dp(11f), dp(7f), dp(11f), dp(7f))
            setOnClickListener { leaveJoinedSessionAndSync() }
        }
        joinedSessionBanner.addView(joinedTextCol)
        joinedSessionBanner.addView(leaveSessionBtn)
        content.addView(joinedSessionBanner)

        // Update Banner (Visible only when newer release exists)
        updateBannerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colPrimaryFixed, 16f, colPrimaryBtn)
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
            setTextColor(Color.parseColor(colInk))
        }
        updateNotesText = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(4f), 0, dp(10f))
        }
        updateActionBtn = TextView(this).apply {
            text = "Xem & Cập nhật ngay"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg(colPrimaryBtn, 14f)
            setPadding(dp(14f), dp(11f), dp(14f), dp(11f))
            setOnClickListener {
                val info = pendingUpdate ?: return@setOnClickListener
                showUpdateModal(info)
            }
        }
        updateBannerCard.addView(updateTitleText)
        updateBannerCard.addView(updateNotesText)
        updateBannerCard.addView(updateActionBtn)
        content.addView(updateBannerCard)

        // CARD 0: BÀN PHÍM BẮN MÃ VẠCH 100% CHUẨN (KHÔNG CẦN TRỢ NĂNG)
        val imeCard = makeCardContainer()
        val imeHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8f) }
        }
        imeHeader.addView(TextView(this).apply {
            text = "Bàn phím bắn mã vạch (100% chuẩn)"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        barcodeImeBadge = TextView(this).apply {
            text = "Chưa bật"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
        }
        imeHeader.addView(barcodeImeBadge)
        imeCard.addView(imeHeader)

        imeCard.addView(TextView(this).apply {
            text = "Tự dán từng mã sản phẩm + nhấn Enter chuẩn như máy bắn mã vạch. Không cần bật Trợ năng nên Ngân hàng & MoMo hoạt động bình thường."
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, 0, 0, dp(10f))
        })

        barcodeImeQueueSummary = TextView(this).apply {
            text = "Đang tải danh sách mã..."
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(colPrimary))
            background = makeRoundedBg(colSurfaceLow, 10f, colOutline)
            setPadding(dp(11f), dp(8f), dp(11f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10f) }
        }
        imeCard.addView(barcodeImeQueueSummary)

        val imeBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val enableImeBtn = TextView(this).apply {
            text = "1. Bật bàn phím"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInk))
            background = makeRoundedBg(colSurfaceLow, 11f, colOutline)
            setPadding(dp(10f), dp(11f), dp(10f), dp(11f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }
        val selectImeBtn = TextView(this).apply {
            text = "2. Chọn bàn phím"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg(colPrimaryBtn, 11f)
            setPadding(dp(10f), dp(11f), dp(10f), dp(11f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(8f)
            }
            setOnClickListener {
                if (!isBarcodeImeEnabled()) {
                    Toast.makeText(
                        this@MainActivity,
                        "Hãy bấm '1. Bật bàn phím' và bật 'QRBatch Máy bắn mã vạch' trước.",
                        Toast.LENGTH_LONG
                    ).show()
                    startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    return@setOnClickListener
                }
                val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
            }
        }
        imeBtnRow.addView(enableImeBtn)
        imeBtnRow.addView(selectImeBtn)
        imeCard.addView(imeBtnRow)

        val joinSessionQrBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRoundedBg(colPrimaryFixed, 11f, colPrimaryBtn, 1f)
            isClickable = true
            isFocusable = true
            setPadding(dp(12f), dp(11f), dp(12f), dp(11f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10f) }
            setOnClickListener {
                launchQrLoginScanner("Đưa mã QR tham gia phiên kiểm vào khung vuông")
            }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_qr_scanner)
                setColorFilter(Color.parseColor(colPrimary))
                layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                    rightMargin = dp(8f)
                }
            })
            addView(TextView(this@MainActivity).apply {
                text = "Quét QR tham gia phiên kiểm"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colPrimary))
            })
        }
        imeCard.addView(joinSessionQrBtn)
        content.addView(imeCard)

        // CARD 1: TRẠNG THÁI HỆ THỐNG
        val sysCard = makeCardContainer()
        val sysHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        sysHeader.addView(TextView(this).apply {
            text = "Trạng thái hệ thống"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        systemStatusBadge = TextView(this).apply {
            text = "Sẵn sàng"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
        }
        sysHeader.addView(systemStatusBadge)
        sysCard.addView(sysHeader)

        // Row 1: Accessibility Service
        accStatusSubtitle = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(2f), 0, 0)
        }
        accSwitch = makeStyledSwitch()
        accSwitch.setOnCheckedChangeListener { _, checked ->
            if (isSwitchSyncing) return@setOnCheckedChangeListener
            if (!checked && isAccessibilityEnabled()) {
                disableAccessibilityForBanking()
            } else {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                refreshSystemStatusUi()
            }
        }
        sysCard.addView(
            makeSystemToggleRow(
                iconRes = R.drawable.ic_accessibility,
                title = "Dịch vụ Trợ năng (Accessibility)",
                subtitleView = accStatusSubtitle,
                toggle = accSwitch
            ) {
                if (isAccessibilityEnabled()) {
                    disableAccessibilityForBanking()
                } else {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
        )

        sysCard.addView(makeDivider(topDp = 10f, bottomDp = 10f))

        // Row 2: Floating Overlay Control
        overlayStatusSubtitle = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(2f), 0, 0)
        }
        overlaySwitch = makeStyledSwitch()
        overlaySwitch.setOnCheckedChangeListener { _, checked ->
            if (isSwitchSyncing) return@setOnCheckedChangeListener
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                refreshSystemStatusUi()
            } else if (checked && !FloatingControlService.isOverlayActive) {
                if (!isAccessibilityEnabled()) {
                    refreshSystemStatusUi()
                    promptEnableAccessibilityBeforeOverlay()
                } else {
                    startFloatingOverlayNow()
                }
            } else if (!checked && FloatingControlService.isOverlayActive) {
                stopService(Intent(this, FloatingControlService::class.java))
                overlaySwitch.postDelayed({
                    refreshOverlayButtonState()
                    refreshSystemStatusUi()
                }, 260)
            }
        }
        sysCard.addView(
            makeSystemToggleRow(
                iconRes = R.drawable.ic_layers,
                title = "Bảng điều khiển nổi (Overlay)",
                subtitleView = overlayStatusSubtitle,
                toggle = overlaySwitch
            ) {
                if (!Settings.canDrawOverlays(this)) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                } else {
                    handleBottomCtaClick()
                }
            }
        )

        // Banking / MoMo Safe Mode toggle: auto-disable Accessibility when closing floating HUD
        autoDisableAccCheck = CheckBox(this).apply {
            text = "Tự tắt Trợ năng khi đóng bảng nổi (mở khóa Ngân hàng / MoMo)"
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            buttonTintList = ColorStateList.valueOf(Color.parseColor(colPrimaryBtn))
            isChecked = AutoClickAccessibilityService.isAutoDisableForBankingEnabled(this@MainActivity)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10f) }
            setOnCheckedChangeListener { _, checked ->
                AutoClickAccessibilityService.setAutoDisableForBankingEnabled(this@MainActivity, checked)
            }
        }
        sysCard.addView(autoDisableAccCheck)

        // 1-tap Banking / MoMo unlock card (visible whenever Accessibility is ON)
        bankingSafeBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colEmeraldBg, 12f, colEmeraldBorder)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10f) }
            addView(TextView(this@MainActivity).apply {
                text = "Đang bật Trợ năng · Ngân hàng / MoMo có thể tạm chặn giao dịch"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colEmeraldText))
            })
            addView(TextView(this@MainActivity).apply {
                text = "Các app ngân hàng & MoMo chặn giao dịch khi có dịch vụ Trợ năng đang mở. Bấm nút dưới để tắt nhanh trong 1 chạm."
                textSize = 11.5f
                setTextColor(Color.parseColor(colEmeraldText))
                setPadding(0, dp(3f), 0, dp(8f))
            })
            addView(TextView(this@MainActivity).apply {
                text = "Tắt nhanh Trợ năng để dùng Ngân hàng / MoMo"
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = makeRoundedBg(colEmeraldDot, 10f)
                setPadding(dp(12f), dp(9f), dp(12f), dp(9f))
                setOnClickListener { disableAccessibilityForBanking() }
            })
        }
        sysCard.addView(bankingSafeBox)

        // Compact Xiaomi/Android 13+ helper (only visible when Accessibility not enabled)
        restrictedHelpBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colAmberBg, 12f, colAmberBorder)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10f) }
            addView(TextView(this@MainActivity).apply {
                text = "Bị chặn quyền Trợ năng trên Android 13+ / Xiaomi?"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colAmberText))
            })
            addView(TextView(this@MainActivity).apply {
                text = "Mở Thông tin ứng dụng → bấm (⋮) góc phải → bật “Cho phép cài đặt bị hạn chế”, rồi quay lại bật Trợ năng."
                textSize = 11.5f
                setTextColor(Color.parseColor(colAmberText))
                setPadding(0, dp(3f), 0, dp(8f))
            })
            addView(makeOutlineButton("Mở Thông tin ứng dụng") {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            })
        }
        sysCard.addView(restrictedHelpBox)
        content.addView(sysCard)

        // CARD 2: CẤU HÌNH ĐỒNG BỘ TỪ WEB
        val configCard = makeCardContainer()

        val cfgHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        cfgHeader.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_sync)
            setColorFilter(Color.parseColor(colPrimary))
            layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                rightMargin = dp(8f)
            }
        })
        cfgHeader.addView(TextView(this).apply {
            text = "Cấu hình đồng bộ từ Web"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        lastSyncTimeLabel = TextView(this).apply {
            text = "--:--:--"
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(colInkSubtle))
        }
        cfgHeader.addView(lastSyncTimeLabel)
        configCard.addView(cfgHeader)

        // 3-Column Metric Tiles (#F2F3FF)
        val metricsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }
        metricIntervalValue = makeMetricTileValue("1200 ms", colInk)
        metricTotalValue = makeMetricTileValue("15 lượt", colPrimary)
        metricPointsValue = makeMetricTileValue("1 điểm", colInk)

        metricsRow.addView(makeMetricTile("Chu kỳ chạm", metricIntervalValue, isFirst = true))
        metricsRow.addView(makeMetricTile("Tổng lượt chạm", metricTotalValue, isFirst = false))
        metricsRow.addView(makeMetricTile("Số điểm chạm", metricPointsValue, isFirst = false))
        configCard.addView(metricsRow)

        // Full-width Outlined Sync Now Button (48dp)
        dashSyncNowBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRoundedBg(colSurfaceCard, 12f, colOutline, 1.2f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            )
            setOnClickListener {
                triggerFirebaseSync(forceApply = true, showToast = true)
            }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_sync)
                setColorFilter(Color.parseColor(colPrimary))
                layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                    rightMargin = dp(8f)
                }
            })
            addView(TextView(this@MainActivity).apply {
                text = "Đồng bộ ngay"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colPrimary))
            })
        }
        configCard.addView(dashSyncNowBtn)

        // Expandable Manual Rhythm & Tap Point Tuning (Preserves full manual control cleanly)
        val tuneToggleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2f), dp(12f), dp(2f), dp(2f))
            setOnClickListener {
                manualTuningExpanded = !manualTuningExpanded
                manualTuningContainer.visibility = if (manualTuningExpanded) View.VISIBLE else View.GONE
                manualTuningArrow.text = if (manualTuningExpanded) "▴" else "▾"
            }
        }
        tuneToggleRow.addView(TextView(this).apply {
            text = "Tùy chỉnh nhịp chạy & điểm chạm"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInkMuted))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        manualTuningArrow = TextView(this).apply {
            text = "▾"
            textSize = 14f
            setTextColor(Color.parseColor(colInkSubtle))
        }
        tuneToggleRow.addView(manualTuningArrow)
        configCard.addView(tuneToggleRow)

        manualTuningContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, dp(10f), 0, 0)
        }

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

        manualTuningContainer.addView(
            makeTwoColRow(
                makeFieldColumn("Chu kỳ chạm (ms)", intervalInput),
                makeFieldColumn("Tổng lượt chạm", totalInput)
            )
        )

        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10f)
                bottomMargin = dp(10f)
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
        manualTuningContainer.addView(presetRow)

        manualTuningContainer.addView(
            makeTwoColRow(
                makeFieldColumn("Trễ khởi động (ms)", delayInput),
                makeFieldColumn("Lệch sau đổi QR (ms)", offsetInput)
            )
        )

        manualTuningContainer.addView(makeDivider(topDp = 12f, bottomDp = 10f))

        val pointRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val pointLeft = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        pointLeft.addView(TextView(this).apply {
            text = "Số điểm chạm: "
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
        })
        pointsCountNumber = TextView(this).apply {
            text = AutoClickConfig.current.points.size.toString()
            textSize = 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(colPrimary))
        }
        pointLeft.addView(pointsCountNumber)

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
        manualTuningContainer.addView(pointRow)

        configCard.addView(manualTuningContainer)
        content.addView(configCard)

        scroll.addView(content)
        tabRoot.addView(scroll)
        return tabRoot
    }

    // =========================================================================
    // TAB 1: QUÉT QR & TÀI KHOẢN (STITCH SCREEN 3)
    // =========================================================================
    private fun buildQrAccountTab(): LinearLayout {
        val tabRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(colBg))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Sticky TopAppBar (56dp)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor(colSurfaceCard))
            setPadding(dp(16f), dp(8f), dp(12f), dp(8f))
            elevation = dp(2f).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(58f)
            )
        }
        topBar.addView(TextView(this).apply {
            text = "Quét QR & Tài khoản"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(makeThemeToggleBtn(marginRightDp = 8f))

        val flashQuickBtn = FrameLayout(this).apply {
            background = makeRoundedBg(colSurfaceLow, 12f, colDivider)
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(42f))
            isClickable = true
            isFocusable = true
            contentDescription = "Mở camera quét QR"
            setOnClickListener { launchQrLoginScanner() }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_flash)
                setColorFilter(Color.parseColor(colPrimary))
                layoutParams = FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER)
            })
        }
        topBar.addView(flashQuickBtn)
        tabRoot.addView(topBar)
        tabRoot.addView(makeHairline(colOutline))

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(14f), dp(16f), dp(104f))
        }

        // CARD 1: PHÊ DUYỆT ĐĂNG NHẬP WEB (Dark Viewfinder Preview)
        val qrCard = makeCardContainer()
        val qrHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        qrHeader.addView(TextView(this).apply {
            text = "Quét QR · Phiên kiểm / Web"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        qrHeader.addView(TextView(this).apply {
            text = "Camera sẵn sàng"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colEmeraldText))
            background = makeRoundedBg(colEmeraldBg, 99f)
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
        })
        qrCard.addView(qrHeader)

        qrCard.addView(TextView(this).apply {
            text = "Quét mã QR tham gia phiên kiểm của đồng đội để dùng chung danh sách & tiến độ, hoặc quét QR phê duyệt đăng nhập Web."
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, 0, 0, dp(10f))
        })

        // Dark Scanner Preview Box (#283044) with Corner Brackets
        val scannerBox = FrameLayout(this).apply {
            background = makeRoundedBg(colScannerDark, 16f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(192f)
            )
            setOnClickListener { launchQrLoginScanner() }
        }

        val reticleFrame = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(132f), dp(132f), Gravity.CENTER).apply {
                bottomMargin = dp(14f)
            }
        }
        addCornerBracket(reticleFrame, Gravity.TOP or Gravity.START, "#6CF8BB")
        addCornerBracket(reticleFrame, Gravity.TOP or Gravity.END, "#6CF8BB")
        addCornerBracket(reticleFrame, Gravity.BOTTOM or Gravity.START, "#6CF8BB")
        addCornerBracket(reticleFrame, Gravity.BOTTOM or Gravity.END, "#6CF8BB")

        reticleFrame.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_qr_scanner)
            setColorFilter(Color.parseColor("#DBE1FF"))
            alpha = 0.9f
            layoutParams = FrameLayout.LayoutParams(dp(40f), dp(40f), Gravity.CENTER)
        })
        scannerBox.addView(reticleFrame)

        scannerBox.addView(TextView(this).apply {
            text = "Đặt mã QR vào trong khung · Chạm để quét"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#EEF0FF"))
            gravity = Gravity.CENTER
            background = makeRoundedBg("#4D131B2E", 99f)
            setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(14f) }
        })
        qrCard.addView(scannerBox)
        content.addView(qrCard)

        // CARD 2: THÔNG TIN TÀI KHOẢN & SYNC CHANNEL ID
        val profileCard = makeCardContainer()
        val profileTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        profileAvatarInitial = TextView(this).apply {
            text = "Q"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colPrimary))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(colPrimaryFixed))
            }
            layoutParams = LinearLayout.LayoutParams(dp(46f), dp(46f)).apply {
                rightMargin = dp(12f)
            }
        }

        val profileInfoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8f)
            }
        }
        profileAccountName = TextView(this).apply {
            text = "Tài khoản QRBatch"
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        profileProviderSubtitle = TextView(this).apply {
            text = "Đã đăng nhập"
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(2f), 0, 0)
        }
        profileInfoCol.addView(profileAccountName)
        profileInfoCol.addView(profileProviderSubtitle)

        profileSyncBadge = TextView(this).apply {
            text = "Đang đồng bộ"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colEmeraldText))
            background = makeRoundedBg(colEmeraldBg, 99f)
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
        }

        profileTop.addView(profileAvatarInitial)
        profileTop.addView(profileInfoCol)
        profileTop.addView(profileSyncBadge)
        profileCard.addView(profileTop)

        profileCard.addView(makeDivider(topDp = 14f, bottomDp = 12f))

        // Sync Channel ID Box (#F2F3FF)
        val chBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBg(colSurfaceLow, 12f, colDivider)
            setPadding(dp(12f), dp(10f), dp(10f), dp(10f))
        }
        val chTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8f)
            }
        }
        chTextCol.addView(TextView(this).apply {
            text = "Sync Channel ID"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInkSubtle))
        })
        channelCodePreview = TextView(this).apply {
            text = FirebaseSyncClient.getChannelId(this@MainActivity).ifBlank { "Chưa có mã kênh" }
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(colInk))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.MIDDLE
            setPadding(0, dp(2f), 0, 0)
        }
        chTextCol.addView(channelCodePreview)

        val copyChannelBtn = FrameLayout(this).apply {
            background = makeRoundedBg(colSurfaceCard, 10f, colOutline)
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                val ch = FirebaseSyncClient.getChannelId(this@MainActivity)
                if (ch.isNotBlank()) {
                    val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Sync Channel ID", ch))
                    Toast.makeText(this@MainActivity, "Đã sao chép mã kênh đồng bộ.", Toast.LENGTH_SHORT).show()
                }
            }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_copy)
                setColorFilter(Color.parseColor(colPrimary))
                layoutParams = FrameLayout.LayoutParams(dp(17f), dp(17f), Gravity.CENTER)
            })
        }
        chBox.addView(chTextCol)
        chBox.addView(copyChannelBtn)
        profileCard.addView(chBox)

        firebaseStatusText = TextView(this).apply {
            text = "Đang đồng bộ thời gian thực với Firebase..."
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(10f), 0, dp(6f))
        }
        profileCard.addView(firebaseStatusText)

        val checkTint = ColorStateList.valueOf(Color.parseColor(colPrimaryBtn))
        autoSyncCheck = CheckBox(this).apply {
            text = "Tự động đồng bộ từ Web (mỗi 4 giây)"
            textSize = 12.5f
            setTextColor(Color.parseColor(colInk))
            buttonTintList = checkTint
            isChecked = FirebaseSyncClient.isAutoSyncEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                FirebaseSyncClient.setAutoSyncEnabled(this@MainActivity, checked)
                if (checked) triggerFirebaseSync(forceApply = false, showToast = false)
            }
        }
        keepPointsCheck = CheckBox(this).apply {
            text = "Giữ nguyên vị trí điểm chạm đã kéo trên máy"
            textSize = 12.5f
            setTextColor(Color.parseColor(colInkMuted))
            buttonTintList = checkTint
            isChecked = FirebaseSyncClient.isKeepLocalPoints(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                FirebaseSyncClient.setKeepLocalPoints(this@MainActivity, checked)
            }
        }
        profileCard.addView(autoSyncCheck)
        profileCard.addView(keepPointsCheck)
        content.addView(profileCard)

        // CARD 3: GIAO DIỆN, PHIÊN BẢN APK & HÀNH ĐỘNG
        val apkCard = makeCardContainer()

        val themeSubtitle = TextView(this).apply {
            text = if (isDarkMode) "Đang bật chế độ tối (Dark Mode)" else "Đang dùng chế độ sáng (Light Mode)"
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(2f), 0, 0)
        }
        val darkModeSwitch = makeStyledSwitch().apply {
            isChecked = isDarkMode
            setOnCheckedChangeListener { _, checked ->
                if (checked != isDarkMode) {
                    toggleThemeMode()
                }
            }
        }
        apkCard.addView(
            makeSystemToggleRow(
                iconRes = if (isDarkMode) R.drawable.ic_moon else R.drawable.ic_sun,
                title = "Chế độ tối (Dark Mode)",
                subtitleView = themeSubtitle,
                toggle = darkModeSwitch
            ) {
                toggleThemeMode()
            }
        )
        apkCard.addView(makeDivider(topDp = 12f, bottomDp = 12f))

        val apkRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        apkRow.addView(TextView(this).apply {
            text = "Phiên bản APK: v${AppUpdater.CURRENT_VERSION_NAME}"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        apkVersionStatusPill = TextView(this).apply {
            text = "Mới nhất"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colEmeraldText))
            background = makeRoundedBg(colEmeraldBg, 99f)
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
        }
        apkRow.addView(apkVersionStatusPill)
        apkCard.addView(apkRow)

        val checkUpdateBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRoundedBg(colPrimaryBtn, 12f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply { bottomMargin = dp(10f) }
            setOnClickListener { checkAppUpdate(manual = true) }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_update)
                setColorFilter(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                    rightMargin = dp(8f)
                }
            })
            addView(TextView(this@MainActivity).apply {
                text = "Kiểm tra cập nhật APK"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
        }
        apkCard.addView(checkUpdateBtn)

        val switchGoogleBtn = makeGoogleSignInButton("Đổi sang tài khoản Google") {
            launchGoogleSignIn()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply { bottomMargin = dp(10f) }
        }
        apkCard.addView(switchGoogleBtn)

        val logoutBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRoundedBg(colSurfaceCard, 12f, colError, 1.2f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            )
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
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_logout)
                setColorFilter(Color.parseColor(colError))
                layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                    rightMargin = dp(8f)
                }
            })
            addView(TextView(this@MainActivity).apply {
                text = "Đăng xuất"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colError))
            })
        }
        apkCard.addView(logoutBtn)
        content.addView(apkCard)

        // CARD 4: EXPANDABLE ADVANCED / OFFLINE JSON FALLBACK
        val advCard = makeCardContainer()
        val advHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                advancedExpanded = !advancedExpanded
                advancedSectionBody.visibility = if (advancedExpanded) View.VISIBLE else View.GONE
                advancedSectionArrow.text = if (advancedExpanded) "▴" else "▾"
            }
        }
        advHeader.addView(TextView(this).apply {
            text = "Nhập JSON ngoại tuyến & Mã kênh thủ công"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInkMuted))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        advancedSectionArrow = TextView(this).apply {
            text = "▾"
            textSize = 14f
            setTextColor(Color.parseColor(colInkSubtle))
        }
        advHeader.addView(advancedSectionArrow)
        advCard.addView(advHeader)

        advancedSectionBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, dp(12f), 0, 0)
        }

        advancedSectionBody.addView(TextView(this).apply {
            text = "Mã kênh đồng bộ (chỉnh sửa thủ công)"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, 0, 0, dp(5f))
        })
        channelInput = EditText(this).apply {
            setText(FirebaseSyncClient.getChannelId(this@MainActivity))
            hint = "qrb_xxxxxxxxxxxxxxxxxxxx"
            textSize = 13f
            typeface = Typeface.MONOSPACE
            isSingleLine = true
            setTextColor(Color.parseColor(colInk))
            setHintTextColor(Color.parseColor(colInkSubtle))
            background = makeRoundedBg(colSurfaceLow, 12f, colOutline)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val v = s?.toString().orEmpty()
                    FirebaseSyncClient.saveChannelId(this@MainActivity, v)
                    channelCodePreview.text = v.ifBlank { "Chưa có mã kênh" }
                }
            })
        }
        advancedSectionBody.addView(channelInput)

        advancedSectionBody.addView(TextView(this).apply {
            text = "Chuỗi JSON dự phòng từ Web"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(12f), 0, dp(5f))
        })
        jsonPayloadInput = EditText(this).apply {
            hint = "{\"i\":1200,\"n\":15,...}"
            minLines = 3
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(colInk))
            setHintTextColor(Color.parseColor(colInkSubtle))
            background = makeRoundedBg(colSurfaceLow, 12f, colOutline)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        }
        advancedSectionBody.addView(jsonPayloadInput)

        val jsonBtns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10f) }
        }
        val pasteBtn = makeOutlineButton("Dán bộ nhớ tạm") {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (clipText.isBlank()) {
                Toast.makeText(this, "Bộ nhớ tạm đang trống.", Toast.LENGTH_SHORT).show()
            } else {
                jsonPayloadInput.setText(clipText)
                Toast.makeText(this, "Đã dán JSON. Bấm Áp dụng để nạp.", Toast.LENGTH_SHORT).show()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(42f), 1.1f)
        }
        val applyJsonBtn = TextView(this).apply {
            text = "Áp dụng"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg(colInverseBtnBg, 12f)
            layoutParams = LinearLayout.LayoutParams(0, dp(42f), 0.9f).apply {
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
                        "Đã nạp ${AutoClickConfig.current.totalCycles} lượt · ${AutoClickConfig.current.intervalMs}ms!",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(this@MainActivity, "Lỗi định dạng JSON QRBatch.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        jsonBtns.addView(pasteBtn)
        jsonBtns.addView(applyJsonBtn)
        advancedSectionBody.addView(jsonBtns)

        advCard.addView(advancedSectionBody)
        content.addView(advCard)

        scroll.addView(content)
        tabRoot.addView(scroll)
        return tabRoot
    }

    // =========================================================================
    // TAB 1: CHECK SESSIONS (ĐANG KIỂM / ĐÃ KẾT THÚC / THÀNH VIÊN / TẠO PHIÊN)
    // =========================================================================
    private fun buildSessionsTab(): LinearLayout {
        val tabRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(colBg))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(16f), dp(16f), dp(112f))
        }

        // Header Card
        val headerCard = makeCardContainer()
        val headerTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "Phiên kiểm hàng"
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
        })
        sessionsSummaryBadge = TextView(this).apply {
            text = "Đang tải danh sách phiên kiểm..."
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2f) }
        }
        titleCol.addView(sessionsSummaryBadge)
        headerTop.addView(titleCol)

        val refreshBtn = TextView(this).apply {
            text = "Làm mới"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colPrimary))
            background = makeRoundedBg(colSurfaceLow, 10f, colOutline)
            setPadding(dp(11f), dp(7f), dp(11f), dp(7f))
            isClickable = true
            isFocusable = true
            setOnClickListener { refreshCheckSessions(showLoadingState = true) }
        }
        headerTop.addView(refreshBtn)
        headerCard.addView(headerTop)

        // Action Buttons Row: Create Session + Scan QR Join
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12f) }
        }
        sessionsCreateBtn = TextView(this).apply {
            text = "+ Tạo phiên kiểm"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = makeRoundedBg(colPrimaryBtn, 12f)
            setPadding(dp(12f), dp(11f), dp(12f), dp(11f))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8f)
            }
            setOnClickListener { showCreateCheckSessionDialog() }
        }
        val scanJoinBtn = TextView(this).apply {
            text = "Quét QR tham gia"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            gravity = Gravity.CENTER
            background = makeRoundedBg(colSurfaceLow, 12f, colOutline)
            setPadding(dp(12f), dp(11f), dp(12f), dp(11f))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { launchQrLoginScanner("Quét mã QR để tham gia phiên kiểm") }
        }
        actionsRow.addView(sessionsCreateBtn)
        actionsRow.addView(scanJoinBtn)
        headerCard.addView(actionsRow)

        content.addView(headerCard)

        // Filter Pills Row (Tất cả / Đang kiểm / Đã kết thúc)
        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        sessionsFilterAllBtn = buildSessionFilterChip("Tất cả", "all")
        sessionsFilterActiveBtn = buildSessionFilterChip("Đang kiểm", "active")
        sessionsFilterEndedBtn = buildSessionFilterChip("Đã kết thúc", "completed")
        filterRow.addView(sessionsFilterAllBtn)
        filterRow.addView(sessionsFilterActiveBtn)
        filterRow.addView(sessionsFilterEndedBtn)
        content.addView(filterRow)

        sessionsListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        content.addView(sessionsListContainer)

        updateSessionFilterButtons()
        renderCheckSessionsList()

        scroll.addView(content)
        tabRoot.addView(scroll)
        return tabRoot
    }

    private fun buildSessionFilterChip(label: String, mode: String): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (mode != "completed") rightMargin = dp(6f)
            }
            setOnClickListener {
                sessionsFilterMode = mode
                updateSessionFilterButtons()
                renderCheckSessionsList()
            }
        }
    }

    private fun updateSessionFilterButtons() {
        val activeCount = cachedCheckSessions.count { it.status == "active" }
        val endedCount = cachedCheckSessions.count { it.status == "completed" }
        sessionsFilterAllBtn.text = "Tất cả (${cachedCheckSessions.size})"
        sessionsFilterActiveBtn.text = "Đang kiểm ($activeCount)"
        sessionsFilterEndedBtn.text = "Kết thúc ($endedCount)"

        val pairs = listOf(
            Pair("all", sessionsFilterAllBtn),
            Pair("active", sessionsFilterActiveBtn),
            Pair("completed", sessionsFilterEndedBtn)
        )
        for ((mode, btn) in pairs) {
            val selected = sessionsFilterMode == mode
            if (selected) {
                btn.background = makeRoundedBg(colPrimaryBtn, 10f)
                btn.setTextColor(Color.WHITE)
            } else {
                btn.background = makeRoundedBg(colSurfaceCard, 10f, colOutline)
                btn.setTextColor(Color.parseColor(colInkMuted))
            }
        }
    }

    private fun refreshCheckSessions(showLoadingState: Boolean = false) {
        if (!QrAuthHelper.isLoggedIn(this)) {
            cachedCheckSessions = emptyList()
            isLoadingSessions = false
            sessionsSummaryBadge.text = "Đăng nhập để xem và tạo phiên kiểm."
            updateSessionFilterButtons()
            renderCheckSessionsList()
            return
        }
        if (showLoadingState) {
            isLoadingSessions = true
            sessionsSummaryBadge.text = "Đang tải phiên kiểm..."
            renderCheckSessionsList()
        }
        FirebaseSyncClient.fetchCheckSessions(this) { list, err ->
            isLoadingSessions = false
            if (err != null) {
                sessionsSummaryBadge.text = err
            } else {
                cachedCheckSessions = list
                val activeCnt = list.count { it.status == "active" }
                val endedCnt = list.count { it.status == "completed" }
                sessionsSummaryBadge.text = "$activeCnt đang kiểm · $endedCnt đã kết thúc"
            }
            updateSessionFilterButtons()
            renderCheckSessionsList()
        }
    }

    private fun formatIsoDateShort(iso: String): String {
        if (iso.length < 16) return ""
        val month = iso.substring(5, 7)
        val day = iso.substring(8, 10)
        val hhmm = iso.substring(11, 16)
        return "$day/$month $hhmm"
    }

    private fun renderCheckSessionsList() {
        sessionsListContainer.removeAllViews()
        val isJoinedMember = QrAuthHelper.isInJoinedSession(this)
        if (::sessionsCreateBtn.isInitialized) {
            sessionsCreateBtn.visibility = if (isJoinedMember) View.GONE else View.VISIBLE
        }

        if (isLoadingSessions && cachedCheckSessions.isEmpty()) {
            val loadingCard = makeCardContainer()
            loadingCard.addView(TextView(this).apply {
                text = "Đang tải danh sách phiên kiểm từ đám mây..."
                textSize = 13f
                setTextColor(Color.parseColor(colInkMuted))
                gravity = Gravity.CENTER
                setPadding(dp(8f), dp(14f), dp(8f), dp(14f))
            })
            sessionsListContainer.addView(loadingCard)
            return
        }

        val filtered = when (sessionsFilterMode) {
            "active" -> cachedCheckSessions.filter { it.status == "active" }
            "completed" -> cachedCheckSessions.filter { it.status == "completed" }
            else -> cachedCheckSessions
        }

        if (filtered.isEmpty()) {
            val emptyCard = makeCardContainer()
            emptyCard.addView(TextView(this).apply {
                text = when (sessionsFilterMode) {
                    "active" -> "Chưa có phiên nào đang kiểm"
                    "completed" -> "Chưa có phiên nào kết thúc"
                    else -> "Chưa có phiên kiểm nào"
                }
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colInk))
                gravity = Gravity.CENTER
            })
            emptyCard.addView(TextView(this).apply {
                text = if (isJoinedMember) {
                    "Bạn chỉ nhìn thấy phiên kiểm mà người mở đã mời bạn tham gia."
                } else {
                    "Chỉ người mở và thành viên được thêm mới nhìn thấy phiên kiểm. Nhấn '+ Tạo phiên kiểm' để mở phiên mới."
                }
                textSize = 12.5f
                setTextColor(Color.parseColor(colInkMuted))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4f) }
            })
            sessionsListContainer.addView(emptyCard)
            return
        }

        for (session in filtered) {
            val isActive = session.status == "active"
            val canManageSession = !isJoinedMember
            val card = makeCardContainer().apply {
                if (isActive) {
                    background = makeRoundedBg(colSurfaceCard, 16f, colPrimary, 1.4f)
                }
            }

            // Title + Status Badge Row
            val topRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            topRow.addView(TextView(this).apply {
                text = session.name
                textSize = 15.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colInk))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = dp(8f)
                }
            })
            topRow.addView(TextView(this).apply {
                text = if (isActive) "Đang kiểm" else "Đã kết thúc"
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(if (isActive) colEmeraldText else colInkMuted))
                background = makeRoundedBg(
                    if (isActive) colEmeraldBg else colSurfaceLow,
                    8f,
                    if (isActive) colEmeraldBorder else colOutline
                )
                setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
            })
            card.addView(topRow)

            // Optional Description
            if (session.description.isNotBlank()) {
                card.addView(TextView(this).apply {
                    text = session.description
                    textSize = 13f
                    setTextColor(Color.parseColor(colInkMuted))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(5f) }
                })
            }

            // Metadata line
            val createdShort = formatIsoDateShort(session.createdAtIso)
            val endedShort = formatIsoDateShort(session.endedAtIso)
            val srcName = when (session.createdBySource) {
                "android" -> "Android"
                "ios" -> "iOS"
                else -> "Web"
            }
            val metaParts = mutableListOf<String>()
            metaParts.add(if (canManageSession) "Bạn là người mở ($srcName)" else "Người mở: ${session.createdByLabel} ($srcName)")
            if (createdShort.isNotEmpty()) metaParts.add(createdShort)
            if (!isActive && endedShort.isNotEmpty()) metaParts.add("Kết thúc: $endedShort")
            if (session.totalSteps > 0) metaParts.add("Tiến độ: ${session.completedSteps}/${session.totalSteps}")

            card.addView(TextView(this).apply {
                text = metaParts.joinToString(" · ")
                textSize = 11.5f
                setTextColor(Color.parseColor(colInkSubtle))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6f) }
            })

            // Members Section
            card.addView(TextView(this).apply {
                text = "Thành viên trong phiên (${session.members.size}):"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colInkMuted))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10f); bottomMargin = dp(6f) }
            })

            // Render member chips in clean rows of 2-3
            var currentChipRow: LinearLayout? = null
            var rowCharLen = 0
            for (member in session.members) {
                if (currentChipRow == null || rowCharLen + member.length > 28) {
                    currentChipRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(5f) }
                    }
                    card.addView(currentChipRow)
                    rowCharLen = 0
                }
                val chip = TextView(this).apply {
                    text = "• $member"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor(colInk))
                    background = makeRoundedBg(colSurfaceLow, 8f, colOutline)
                    setPadding(dp(9f), dp(4f), dp(9f), dp(4f))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { rightMargin = dp(6f) }
                }
                currentChipRow.addView(chip)
                rowCharLen += member.length + 4
            }

            // Active Session Actions: ONLY Opener can invite via QR or end session
            if (isActive) {
                if (canManageSession) {
                    val btnRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8f) }
                    }
                    val qrInviteBtn = TextView(this).apply {
                        text = "QR mời kiểm"
                        textSize = 12.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.parseColor(colPrimary))
                        gravity = Gravity.CENTER
                        background = makeRoundedBg(colSurfaceLow, 10f, colOutline)
                        setPadding(dp(10f), dp(9f), dp(10f), dp(9f))
                        isClickable = true
                        isFocusable = true
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            rightMargin = dp(8f)
                        }
                        setOnClickListener { showSessionInviteQrDialog(session) }
                    }
                    val endBtn = TextView(this).apply {
                        text = "Kết thúc phiên"
                        textSize = 12.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.parseColor(colEmeraldText))
                        gravity = Gravity.CENTER
                        background = makeRoundedBg(colEmeraldBg, 10f, colEmeraldBorder)
                        setPadding(dp(10f), dp(9f), dp(10f), dp(9f))
                        isClickable = true
                        isFocusable = true
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        setOnClickListener { confirmEndCheckSession(session) }
                    }
                    btnRow.addView(qrInviteBtn)
                    btnRow.addView(endBtn)
                    card.addView(btnRow)
                } else {
                    card.addView(TextView(this).apply {
                        text = "Thành viên được thêm · Chỉ người mở mới có thể kết thúc phiên này."
                        textSize = 11.5f
                        setTextColor(Color.parseColor(colInkMuted))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8f) }
                    })
                }
            }

            sessionsListContainer.addView(card)
        }
    }

    private fun showCreateCheckSessionDialog() {
        if (!QrAuthHelper.isLoggedIn(this)) {
            Toast.makeText(this, "Vui lòng đăng nhập tài khoản trước khi tạo phiên kiểm.", Toast.LENGTH_SHORT).show()
            return
        }
        if (QrAuthHelper.isInJoinedSession(this)) {
            Toast.makeText(this, "Hãy rời phiên chung trước khi tạo phiên kiểm riêng của bạn.", Toast.LENGTH_SHORT).show()
            return
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(14f), dp(20f), dp(6f))
        }
        val nameLabel = TextView(this).apply {
            text = "Tên phiên kiểm *"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
        }
        val nameInput = EditText(this).apply {
            hint = "VD: Kiểm kho sáng - Kệ A"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4f); bottomMargin = dp(12f) }
        }
        val descLabel = TextView(this).apply {
            text = "Mô tả (không bắt buộc)"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
        }
        val descInput = EditText(this).apply {
            hint = "Ghi chú ca kiểm, khu vực, lô hàng..."
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
            maxLines = 4
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4f); bottomMargin = dp(12f) }
        }
        val emailsLabel = TextView(this).apply {
            text = "Email thành viên được xem (tùy chọn)"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
        }
        val emailsInput = EditText(this).apply {
            hint = "email1@gmail.com, email2@gmail.com"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4f) }
        }
        box.addView(nameLabel)
        box.addView(nameInput)
        box.addView(descLabel)
        box.addView(descInput)
        box.addView(emailsLabel)
        box.addView(emailsInput)

        AlertDialog.Builder(this)
            .setTitle("Tạo phiên kiểm mới")
            .setView(box)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Tạo phiên") { _, _ ->
                val cleanName = nameInput.text.toString().trim()
                val cleanDesc = descInput.text.toString().trim()
                val rawEmails = emailsInput.text.toString().trim()
                if (cleanName.isEmpty()) {
                    Toast.makeText(this, "Vui lòng nhập tên phiên kiểm.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val queueSize = BarcodeQueueStore.loadExpandedQueue(this).size
                Toast.makeText(this, "Đang tạo phiên kiểm...", Toast.LENGTH_SHORT).show()
                FirebaseSyncClient.createCheckSession(
                    context = this,
                    name = cleanName,
                    description = cleanDesc,
                    totalSteps = queueSize,
                    allowedEmailsRaw = rawEmails
                ) { ok, msg ->
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    if (ok) {
                        sessionsFilterMode = "active"
                        refreshCheckSessions(showLoadingState = false)
                    }
                }
            }
            .show()
    }

    private fun showSessionInviteQrDialog(session: FirebaseSyncClient.CheckSessionItem) {
        if (QrAuthHelper.isInJoinedSession(this)) return
        val ch = FirebaseSyncClient.getChannelId(this).trim()
        if (!QrAuthHelper.isValidChannelId(ch)) return
        val owner = QrAuthHelper.getAccountLabel(this).trim().ifBlank { session.createdByLabel }
        val joinUri = Uri.Builder()
            .scheme("qrbatch")
            .authority("join")
            .appendQueryParameter("c", ch)
            .appendQueryParameter("sid", session.id)
            .appendQueryParameter("s", session.name.take(60))
            .appendQueryParameter("o", owner.take(60))
            .build()
            .toString()

        val qrBmp = QrAuthHelper.generateQrBitmap(joinUri, dp(220f))
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20f), dp(16f), dp(20f), dp(10f))
        }
        if (qrBmp != null) {
            val qrView = ImageView(this).apply {
                setImageBitmap(qrBmp)
                setBackgroundColor(Color.WHITE)
                setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
                layoutParams = LinearLayout.LayoutParams(dp(220f), dp(220f))
            }
            container.addView(qrView)
        }
        container.addView(TextView(this).apply {
            text = "Thành viên quét mã QR này sẽ chỉ thấy đúng phiên '${session.name}' và không thể kết thúc phiên thay bạn."
            textSize = 12.5f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInkMuted))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12f) }
        })

        AlertDialog.Builder(this)
            .setTitle("QR mời tham gia phiên")
            .setView(container)
            .setPositiveButton("Đóng", null)
            .show()
    }

    private fun confirmEndCheckSession(session: FirebaseSyncClient.CheckSessionItem) {
        if (QrAuthHelper.isInJoinedSession(this)) {
            Toast.makeText(this, "Chỉ người mở phiên mới có thể kết thúc phiên này.", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Kết thúc phiên kiểm?")
            .setMessage("Chuyển phiên '${session.name}' sang trạng thái Đã kết thúc?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Kết thúc") { _, _ ->
                val queueSize = BarcodeQueueStore.loadExpandedQueue(this).size
                val cursorNow = BarcodeQueueStore.getCursor(this)
                val finalDone = maxOf(session.completedSteps, cursorNow)
                val finalTotal = maxOf(session.totalSteps, queueSize)
                FirebaseSyncClient.endCheckSession(this, session.id, finalDone, finalTotal) { ok, msg ->
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    if (ok) {
                        refreshCheckSessions(showLoadingState = false)
                    }
                }
            }
            .show()
    }

    // =========================================================================
    // FLOATING LAUNCH CTA & LIQUID GLASS FLOATING BOTTOM NAVIGATION DOCK
    // =========================================================================
    private fun buildFloatingLaunchCta(): LinearLayout {
        val btn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            elevation = dp(8f).toFloat()
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(50f),
                Gravity.BOTTOM
            ).apply {
                leftMargin = dp(16f)
                rightMargin = dp(16f)
                bottomMargin = dp(90f)
            }
            setOnClickListener { handleBottomCtaClick() }
        }

        floatingLaunchIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_layers)
            setColorFilter(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(dp(19f), dp(19f)).apply {
                rightMargin = dp(8f)
            }
        }
        floatingLaunchLabel = TextView(this).apply {
            text = "Bật bảng điều khiển nổi"
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        btn.addView(floatingLaunchIcon)
        btn.addView(floatingLaunchLabel)
        return btn
    }

    private fun buildLiquidGlassFloatingDock(): LinearLayout {
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeLiquidGlassCapsuleBg()
            setPadding(dp(7f), dp(7f), dp(7f), dp(7f))
            elevation = dp(16f).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                dp(60f),
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = dp(16f)
            }
        }

        dockTabDashboardIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_dashboard)
            layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                rightMargin = dp(5f)
            }
        }
        dockTabDashboardText = TextView(this).apply {
            text = "Điều khiển"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
        }
        dockTabDashboard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            ).apply { rightMargin = dp(3f) }
            addView(dockTabDashboardIcon)
            addView(dockTabDashboardText)
            setOnClickListener { switchMainTab(0) }
        }

        dockTabSessionsIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_sessions)
            layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                rightMargin = dp(5f)
            }
        }
        dockTabSessionsText = TextView(this).apply {
            text = "Phiên kiểm"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
        }
        dockTabSessions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            ).apply { rightMargin = dp(3f) }
            addView(dockTabSessionsIcon)
            addView(dockTabSessionsText)
            setOnClickListener { switchMainTab(1) }
        }

        dockTabQrIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_qr_scanner)
            layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                rightMargin = dp(5f)
            }
        }
        dockTabQrText = TextView(this).apply {
            text = "Quét QR"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
        }
        dockTabQr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            addView(dockTabQrIcon)
            addView(dockTabQrText)
            setOnClickListener { switchMainTab(2) }
        }

        dock.addView(dockTabDashboard)
        dock.addView(dockTabSessions)
        dock.addView(dockTabQr)
        return dock
    }

    private fun makeLiquidGlassCapsuleBg(): Drawable {
        val radius = dp(999f).toFloat()
        val baseGlass = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#D616213B"),
                Color.parseColor("#C4131B2E")
            )
        ).apply {
            cornerRadius = radius
            setStroke(dp(1.2f).coerceAtLeast(1), Color.parseColor("#4DFFFFFF"))
        }

        val specularSheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#2BFFFFFF"),
                Color.parseColor("#08FFFFFF"),
                Color.parseColor("#00FFFFFF")
            )
        ).apply {
            cornerRadius = radius
        }

        val layer = LayerDrawable(arrayOf(baseGlass, specularSheen))
        val inset = dp(1f).coerceAtLeast(1)
        layer.setLayerInset(1, inset, inset, inset, dp(24f))
        return layer
    }

    private fun makeLiquidGlassActivePill(): Drawable {
        val radius = dp(999f).toFloat()
        val fill = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#42FFFFFF"),
                Color.parseColor("#26FFFFFF")
            )
        ).apply {
            cornerRadius = radius
            setStroke(dp(1f).coerceAtLeast(1), Color.parseColor("#59FFFFFF"))
        }
        return fill
    }

    private fun switchMainTab(tabIndex: Int) {
        activeTabIndex = tabIndex.coerceIn(0, 2)
        getSharedPreferences("qrbatch_ui_prefs", MODE_PRIVATE)
            .edit()
            .putInt("active_tab_idx", activeTabIndex)
            .apply()

        val isDashboard = activeTabIndex == 0
        val isSessions = activeTabIndex == 1
        val isQr = activeTabIndex == 2

        dashboardTabContainer.visibility = if (isDashboard) View.VISIBLE else View.GONE
        sessionsTabContainer.visibility = if (isSessions) View.VISIBLE else View.GONE
        qrAccountTabContainer.visibility = if (isQr) View.VISIBLE else View.GONE
        floatingLaunchBtn.visibility = if (isDashboard) View.VISIBLE else View.GONE

        val inactiveTint = Color.parseColor("#B8DBE1FF")
        val tabs = listOf(
            Triple(isDashboard, dockTabDashboard, Pair(dockTabDashboardIcon, dockTabDashboardText)),
            Triple(isSessions, dockTabSessions, Pair(dockTabSessionsIcon, dockTabSessionsText)),
            Triple(isQr, dockTabQr, Pair(dockTabQrIcon, dockTabQrText))
        )
        for ((active, container, iconText) in tabs) {
            if (active) {
                container.background = makeLiquidGlassActivePill()
                iconText.first.setColorFilter(Color.WHITE)
                iconText.second.setTextColor(Color.WHITE)
            } else {
                container.background = null
                iconText.first.setColorFilter(inactiveTint)
                iconText.second.setTextColor(inactiveTint)
            }
        }

        if (isSessions) {
            refreshCheckSessions(showLoadingState = cachedCheckSessions.isEmpty())
        }
    }

    // =========================================================================
    // LIFECYCLE & ACCESS GATES
    // =========================================================================
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingAuthIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshSystemStatusUi()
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
        if (rawUri.isEmpty()) return

        if (rawUri.startsWith("qrbatch://join", ignoreCase = true)) {
            val joinInfo = QrAuthHelper.parseSessionJoinPayload(rawUri) ?: return
            handleJoinCheckSession(joinInfo)
            incomingIntent?.data = null
            return
        }

        if (!rawUri.startsWith("qrbatch://pair", ignoreCase = true)) return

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
        incomingIntent?.data = null
    }

    private fun handleJoinCheckSession(info: QrAuthHelper.JoinedSessionData) {
        val myMemberLabel = QrAuthHelper.getAccountLabel(this).trim().ifBlank { "Android" }
        QrAuthHelper.enterJoinedSession(this, info)
        channelInput.setText(info.channelId)
        refreshQrAccountUi()
        dismissWelcomeScreen()
        updateAccessGates()
        if (QrAuthHelper.isValidCheckSessionId(info.sessionId)) {
            FirebaseSyncClient.appendMemberToSpecificSession(this, info.sessionId, myMemberLabel)
        }

        Toast.makeText(
            this,
            "Đang tham gia phiên kiểm: ${info.sessionName}...",
            Toast.LENGTH_SHORT
        ).show()

        FirebaseSyncClient.fetchLatest(this, true) { res ->
            if (res.success) {
                if (res.changed) {
                    applyConfigToInputs()
                }
                FirebaseSyncClient.fetchCheckProgress(this) { remote ->
                    val queueSize = BarcodeQueueStore.loadExpandedQueue(this).size
                    if (remote != null && queueSize > 0) {
                        val clamped = remote.cursorIndex.coerceIn(0, queueSize)
                        BarcodeQueueStore.setCursor(this, clamped)
                    }
                    refreshBarcodeImeUi()
                    refreshQrAccountUi()
                    if (activeTabIndex == 1) {
                        refreshCheckSessions(showLoadingState = false)
                    }
                    val cursorNow = BarcodeQueueStore.getCursor(this)
                    val progressMsg = if (queueSize > 0) " · Tiến độ $cursorNow/$queueSize" else ""
                    Toast.makeText(
                        this,
                        "Đã tham gia phiên: ${info.sessionName}$progressMsg",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                refreshBarcodeImeUi()
                refreshQrAccountUi()
                Toast.makeText(this, res.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun leaveJoinedSessionAndSync() {
        val stayedLoggedIn = QrAuthHelper.leaveJoinedSession(this)
        channelInput.setText(FirebaseSyncClient.getChannelId(this))
        refreshQrAccountUi()
        updateAccessGates()
        if (stayedLoggedIn) {
            Toast.makeText(this, "Đã rời phiên chung và quay về tài khoản cá nhân.", Toast.LENGTH_SHORT).show()
            triggerFirebaseSync(forceApply = true, showToast = false)
        } else {
            Toast.makeText(this, "Đã rời phiên kiểm.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchGoogleSignIn() {
        try {
            val authUrl = QrAuthHelper.buildGoogleAuthUrl()
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)))
            Toast.makeText(this, "Đang mở trình duyệt để đăng nhập Google...", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Không tìm thấy trình duyệt trên máy để mở đăng nhập Google.", Toast.LENGTH_LONG).show()
        }
    }

    private fun launchQrLoginScanner(promptText: String = "Đưa mã QR phiên kiểm hoặc QR Web vào khung vuông") {
        val options = ScanOptions().apply {
            setCaptureActivity(QrScanActivity::class.java)
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt(promptText)
            setBeepEnabled(true)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(options)
    }

    private fun updateAccessGates() {
        val loggedIn = QrAuthHelper.isLoggedIn(this)

        // Only require login to enter the workspace.
        // Do NOT force Accessibility ON at launch so banking apps & MoMo stay unlocked
        // whenever the user only needs QR login, Firebase sync, or settings.
        if (loggedIn) {
            gateOverlay?.let {
                rootFrame.removeView(it)
                gateOverlay = null
            }
            mainWorkspaceFrame.visibility = View.VISIBLE
            return
        }

        mainWorkspaceFrame.visibility = View.GONE
        val nextGate = buildLoginGateOverlay()

        gateOverlay?.let { rootFrame.removeView(it) }
        gateOverlay = nextGate

        val welcomeIdx = welcomeOverlay?.let { rootFrame.indexOfChild(it) } ?: -1
        if (welcomeIdx >= 0) {
            rootFrame.addView(nextGate, welcomeIdx)
        } else {
            rootFrame.addView(nextGate)
        }
    }

    // =========================================================================
    // SCREEN 1: ĐĂNG NHẬP (STITCH SCREEN 1)
    // =========================================================================
    private fun buildLoginGateOverlay(): FrameLayout {
        val wrapper = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor(colSurfaceLow))
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22f), dp(32f), dp(22f), dp(32f))
        }

        // Minimal Centered Brand Logo Lockup (Cobalt QR tile + small emerald bolt badge)
        val brandLockup = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64f), dp(64f)).apply {
                bottomMargin = dp(14f)
            }
        }
        val mainLogoTile = FrameLayout(this).apply {
            background = makeRoundedBg(colPrimaryBtn, 16f)
            elevation = dp(4f).toFloat()
            layoutParams = FrameLayout.LayoutParams(dp(56f), dp(56f), Gravity.TOP or Gravity.START)
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_qr_logo)
                setColorFilter(Color.WHITE)
                layoutParams = FrameLayout.LayoutParams(dp(30f), dp(30f), Gravity.CENTER)
            })
        }
        val boltBadge = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(colEmeraldDot))
                setStroke(dp(2f), Color.parseColor(colSurfaceLow))
            }
            layoutParams = FrameLayout.LayoutParams(dp(24f), dp(24f), Gravity.BOTTOM or Gravity.END)
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_bolt)
                setColorFilter(Color.WHITE)
                layoutParams = FrameLayout.LayoutParams(dp(13f), dp(13f), Gravity.CENTER)
            })
        }
        brandLockup.addView(mainLogoTile)
        brandLockup.addView(boltBadge)
        col.addView(brandLockup)

        col.addView(TextView(this).apply {
            text = "QRBatch Auto Click"
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInk))
        })

        col.addView(TextView(this).apply {
            text = "Đồng bộ cấu hình tự động & phê duyệt đăng nhập Web"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(4f), 0, dp(22f))
        })

        // Pure White Login Card (#FFFFFF, 18dp radius, 1dp #C3C6D7 border)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colSurfaceCard, 18f, colOutline)
            setPadding(dp(20f), dp(20f), dp(20f), dp(20f))
            elevation = dp(2f).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        var isSignUpMode = false
        var isSubmitting = false
        var isPasswordVisible = false

        // Segmented toggle: Đăng nhập / Đăng ký mới
        val modeTrack = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = makeRoundedBg(colSurfaceLow, 12f, colDivider)
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16f) }
        }
        val signInTabBtn = TextView(this).apply {
            text = "Đăng nhập"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(9f), dp(8f), dp(9f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val signUpTabBtn = TextView(this).apply {
            text = "Đăng ký mới"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(9f), dp(8f), dp(9f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        modeTrack.addView(signInTabBtn)
        modeTrack.addView(signUpTabBtn)
        card.addView(modeTrack)

        card.addView(TextView(this).apply {
            text = "Email"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            setPadding(0, 0, 0, dp(6f))
        })

        val emailInput = EditText(this).apply {
            hint = "name@example.com"
            textSize = 14f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setTextColor(Color.parseColor(colInk))
            setHintTextColor(Color.parseColor(colInkSubtle))
            background = makeRoundedBg(colSurfaceLow, 12f, colOutline)
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply { bottomMargin = dp(14f) }
        }
        card.addView(emailInput)

        card.addView(TextView(this).apply {
            text = "Mật khẩu"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
            setPadding(0, 0, 0, dp(6f))
        })

        // Password Field Container with Show/Hide Eye Icon
        val passRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBg(colSurfaceLow, 12f, colOutline)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            )
        }
        val passwordInput = EditText(this).apply {
            hint = "Nhập mật khẩu (tối thiểu 6 ký tự)"
            textSize = 14f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.parseColor(colInk))
            setHintTextColor(Color.parseColor(colInkSubtle))
            background = null
            setPadding(dp(14f), dp(10f), dp(8f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        val eyeToggle = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44f), LinearLayout.LayoutParams.MATCH_PARENT)
            isClickable = true
            isFocusable = true
        }
        val eyeIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_eye)
            setColorFilter(Color.parseColor(colInkSubtle))
            layoutParams = FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER)
        }
        eyeToggle.addView(eyeIcon)
        eyeToggle.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            val cursorPos = passwordInput.selectionEnd.coerceAtLeast(0)
            passwordInput.inputType = if (isPasswordVisible) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            passwordInput.typeface = Typeface.DEFAULT
            passwordInput.setSelection(cursorPos.coerceAtMost(passwordInput.text.length))
            eyeIcon.setImageResource(if (isPasswordVisible) R.drawable.ic_eye_off else R.drawable.ic_eye)
        }
        passRow.addView(passwordInput)
        passRow.addView(eyeToggle)
        card.addView(passRow)

        val loginStatusText = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(colError))
            setPadding(0, dp(10f), 0, 0)
            visibility = View.GONE
        }
        card.addView(loginStatusText)

        val emailSubmitBtn = TextView(this).apply {
            text = "Đăng nhập"
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg(colPrimaryBtn, 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply { topMargin = dp(16f) }
        }
        card.addView(emailSubmitBtn)

        fun applyAuthModeUi() {
            if (isSignUpMode) {
                signInTabBtn.background = null
                signInTabBtn.setTextColor(Color.parseColor(colInkMuted))
                signUpTabBtn.background = makeRoundedBg(colSurfaceCard, 9f, colDivider)
                signUpTabBtn.setTextColor(Color.parseColor(colPrimary))
                emailSubmitBtn.text = if (isSubmitting) "Đang tạo tài khoản..." else "Tạo tài khoản & Đăng nhập"
            } else {
                signUpTabBtn.background = null
                signUpTabBtn.setTextColor(Color.parseColor(colInkMuted))
                signInTabBtn.background = makeRoundedBg(colSurfaceCard, 9f, colDivider)
                signInTabBtn.setTextColor(Color.parseColor(colPrimary))
                emailSubmitBtn.text = if (isSubmitting) "Đang xác thực..." else "Đăng nhập"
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
                loginStatusText.setTextColor(Color.parseColor(colError))
                loginStatusText.visibility = View.VISIBLE
                return@setOnClickListener
            }
            if (passVal.length < 6) {
                loginStatusText.text = "Mật khẩu cần tối thiểu 6 ký tự."
                loginStatusText.setTextColor(Color.parseColor(colError))
                loginStatusText.visibility = View.VISIBLE
                return@setOnClickListener
            }

            isSubmitting = true
            emailSubmitBtn.alpha = 0.7f
            applyAuthModeUi()
            loginStatusText.text = if (isSignUpMode) "Đang tạo tài khoản trên Firebase..." else "Đang xác thực tài khoản..."
            loginStatusText.setTextColor(Color.parseColor(colPrimary))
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
                            provider = "password",
                            ownerSecret = res.ownerSecret
                        )
                    )
                    channelInput.setText(res.channelId)
                    refreshQrAccountUi()
                    updateAccessGates()
                    Toast.makeText(this@MainActivity, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show()
                    triggerFirebaseSync(forceApply = true, showToast = false)
                } else {
                    loginStatusText.text = res.message
                    loginStatusText.setTextColor(Color.parseColor(colError))
                    loginStatusText.visibility = View.VISIBLE
                }
            }
        }

        // Clean Divider ("Hoặc")
        val orRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18f)
                bottomMargin = dp(16f)
            }
        }
        orRow.addView(View(this).apply {
            setBackgroundColor(Color.parseColor(colDivider))
            layoutParams = LinearLayout.LayoutParams(0, dp(1f), 1f)
        })
        orRow.addView(TextView(this).apply {
            text = "Hoặc"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInkSubtle))
            setPadding(dp(12f), 0, dp(12f), 0)
        })
        orRow.addView(View(this).apply {
            setBackgroundColor(Color.parseColor(colDivider))
            layoutParams = LinearLayout.LayoutParams(0, dp(1f), 1f)
        })
        card.addView(orRow)

        val googleBtn = makeGoogleSignInButton("Tiếp tục với Google") {
            launchGoogleSignIn()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply { bottomMargin = dp(10f) }
        }
        card.addView(googleBtn)

        val scanJoinBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRoundedBg(colEmeraldBg, 12f, colEmeraldBorder, 1f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            )
            setOnClickListener {
                launchQrLoginScanner("Quét mã QR đăng nhập tài khoản hoặc tham gia phiên kiểm")
            }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_qr_scanner)
                setColorFilter(Color.parseColor(colEmeraldText))
                layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)).apply {
                    rightMargin = dp(8f)
                }
            })
            addView(TextView(this@MainActivity).apply {
                text = "Quét QR đăng nhập / Phiên kiểm"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colEmeraldText))
            })
        }
        card.addView(scanJoinBtn)

        col.addView(card)

        // Subtle Footer Link to Welcome Slides
        col.addView(TextView(this).apply {
            text = "Xem hướng dẫn nhanh QRBatch"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colPrimary))
            setPadding(dp(8f), dp(18f), dp(8f), dp(8f))
            setOnClickListener { showWelcomeScreen() }
        })

        scroll.addView(col)
        wrapper.addView(scroll)

        val loginThemeBtn = makeThemeToggleBtn(marginRightDp = 0f).apply {
            layoutParams = FrameLayout.LayoutParams(dp(42f), dp(42f), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(14f)
                rightMargin = dp(16f)
            }
        }
        wrapper.addView(loginThemeBtn)
        return wrapper
    }

    // =========================================================================
    // PERMISSION GATE OVERLAY (STEP 2 / 2)
    // =========================================================================
    private fun buildPermissionGateOverlay(hasOverlay: Boolean, hasAcc: Boolean): FrameLayout {
        val wrapper = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor(colSurfaceLow))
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
            setPadding(dp(20f), dp(28f), dp(20f), dp(28f))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }
        topRow.addView(TextView(this).apply {
            text = "BƯỚC 2 / 2 · CẤP QUYỀN HỆ THỐNG"
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(colPrimary))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topRow.addView(TextView(this).apply {
            text = "Đăng xuất"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colError))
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
            setTextColor(Color.parseColor(colEmeraldText))
            setPadding(0, 0, 0, dp(6f))
        })

        card.addView(TextView(this).apply {
            text = "Bật đủ 2 quyền để sử dụng"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInk))
        })

        card.addView(TextView(this).apply {
            text = "Cấp quyền Hiển thị trên ứng dụng khác và Trợ năng để hiển thị bảng điều khiển nổi và tự động chạm không cần root."
            textSize = 12.5f
            setTextColor(Color.parseColor(colInkMuted))
            setLineSpacing(dp(3f).toFloat(), 1f)
            setPadding(0, dp(6f), 0, dp(16f))
        })

        // Permission 1: Overlay
        val ovBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(
                if (hasOverlay) colEmeraldBg else colSurfaceLow,
                12f,
                if (hasOverlay) colEmeraldBorder else colOutline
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
            setTextColor(Color.parseColor(if (hasOverlay) colEmeraldText else colInk))
        })
        ovBox.addView(TextView(this).apply {
            text = "Hiển thị thanh HUD nổi và các tâm điểm chạm trên màn hình."
            textSize = 11.5f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(3f), 0, if (hasOverlay) 0 else dp(10f))
        })
        if (!hasOverlay) {
            ovBox.addView(TextView(this).apply {
                text = "Cấp quyền hiển thị nổi →"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = makeRoundedBg(colPrimaryBtn, 10f)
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
                if (hasAcc) colEmeraldBg else colSurfaceLow,
                12f,
                if (hasAcc) colEmeraldBorder else colOutline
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
            setTextColor(Color.parseColor(if (hasAcc) colEmeraldText else colInk))
        })
        accBox.addView(TextView(this).apply {
            text = "Cho phép gửi thao tác chạm tự động theo nhịp đồng bộ."
            textSize = 11.5f
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(0, dp(3f), 0, if (hasAcc) 0 else dp(10f))
        })
        if (!hasAcc) {
            accBox.addView(TextView(this).apply {
                text = "Mở cài đặt Trợ năng →"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = makeRoundedBg(colPrimaryBtn, 10f)
                setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
                setOnClickListener {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            })
        }
        card.addView(accBox)

        val tipBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colAmberBg, 12f, colAmberBorder)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }
        tipBox.addView(TextView(this).apply {
            text = "Mẹo mở khóa trên Android 13+ / Xiaomi:"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colAmberText))
        })
        tipBox.addView(TextView(this).apply {
            text = "Mở Thông tin ứng dụng → bấm dấu (⋮) góc trên phải → chọn “Cho phép cài đặt bị hạn chế”, sau đó quay lại bật Trợ năng."
            textSize = 11.5f
            setTextColor(Color.parseColor(colAmberText))
            setPadding(0, dp(3f), 0, dp(8f))
        })
        tipBox.addView(makeOutlineButton("Mở Thông tin ứng dụng") {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        })
        card.addView(tipBox)

        card.addView(makeOutlineButton("Kiểm tra lại quyền & Vào ứng dụng") {
            updateAccessGates()
            if (!Settings.canDrawOverlays(this@MainActivity) || !isAccessibilityEnabled()) {
                Toast.makeText(this@MainActivity, "Vui lòng bật đủ cả 2 quyền trên.", Toast.LENGTH_SHORT).show()
            }
        })

        col.addView(card)
        scroll.addView(col)
        wrapper.addView(scroll)
        return wrapper
    }

    // =========================================================================
    // WEB QR APPROVAL & ACCOUNT REFRESH
    // =========================================================================
    private fun promptConfirmWebQrLogin(sessionId: String) {
        val label = QrAuthHelper.getAccountLabel(this).ifBlank { "QRBatch Mobile" }
        val channel = QrAuthHelper.getPersonalChannelId(this).ifBlank { FirebaseSyncClient.getChannelId(this) }
        val repo = AppUpdater.getGithubRepo(this)

        AlertDialog.Builder(this)
            .setTitle("Phê duyệt đăng nhập Web?")
            .setMessage(
                "Cho phép trình duyệt máy tính đăng nhập cùng toàn bộ dữ liệu tài khoản này?\n\n" +
                    "Tài khoản: $label\n" +
                    "Mã kênh: $channel"
            )
            .setPositiveButton("Xác nhận đăng nhập") { _, _ ->
                firebaseStatusText.text = "Đang phê duyệt đăng nhập cho trình duyệt Web..."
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
        val ch = FirebaseSyncClient.getChannelId(this)
        val inJoinedSession = QrAuthHelper.isInJoinedSession(this)

        channelCodePreview.text = ch.ifBlank { "Chưa có mã kênh" }

        if (inJoinedSession) {
            val sessionName = QrAuthHelper.getJoinedSessionName(this)
            val ownerName = QrAuthHelper.getJoinedSessionOwner(this)
            val queueSize = BarcodeQueueStore.loadExpandedQueue(this).size
            val cursorNow = BarcodeQueueStore.getCursor(this).coerceIn(0, queueSize)
            joinedSessionBanner.visibility = View.VISIBLE
            joinedSessionTitleText.text = "Phiên chung: $sessionName"
            val ownerPart = if (ownerName.isNotBlank()) "Chủ phiên: $ownerName" else "Đã kết nối phiên kiểm"
            val progressPart = if (queueSize > 0) " · Tiến độ $cursorNow/$queueSize" else ""
            joinedSessionSubText.text = "$ownerPart$progressPart"
        } else {
            joinedSessionBanner.visibility = View.GONE
        }

        if (loggedIn && label.isNotBlank()) {
            profileAvatarInitial.text = label.trim().take(1).uppercase()
            profileAccountName.text = label
            profileProviderSubtitle.text = if (inJoinedSession) {
                "Đang tham gia phiên: ${QrAuthHelper.getJoinedSessionName(this)}"
            } else {
                when (provider) {
                    "google" -> "Đăng nhập bằng Google"
                    "password" -> "Đăng nhập bằng Email & Mật khẩu"
                    "qr" -> "Đăng nhập bằng mã QR"
                    else -> "Tài khoản QRBatch"
                }
            }
            profileSyncBadge.text = if (inJoinedSession) "Phiên chung" else "Đang đồng bộ"
            profileSyncBadge.setTextColor(Color.parseColor(colEmeraldText))
            profileSyncBadge.background = makeRoundedBg(colEmeraldBg, 99f)
            if (inJoinedSession) {
                dashSyncAccountText.text = "Phiên chung · ${QrAuthHelper.getJoinedSessionName(this)}"
            } else if (dashSyncAccountText.text.startsWith("Đang chờ") || dashSyncAccountText.text.startsWith("Phiên chung")) {
                dashSyncAccountText.text = "Đã đồng bộ · $label"
            }
        } else {
            profileAvatarInitial.text = "Q"
            profileAccountName.text = "Chưa đăng nhập"
            profileProviderSubtitle.text = "Vui lòng đăng nhập tài khoản"
            profileSyncBadge.text = "Chưa kết nối"
            profileSyncBadge.setTextColor(Color.parseColor(colInkMuted))
            profileSyncBadge.background = makeRoundedBg(colSurfaceLow, 99f)
        }
    }

    // =========================================================================
    // WELCOME SLIDES (ONBOARDING)
    // =========================================================================
    private fun showWelcomeScreen() {
        welcomeOverlay?.let { rootFrame.removeView(it) }

        class Slide(val step: String, val iconRes: Int, val title: String, val desc: String)
        val slides = listOf(
            Slide(
                step = "01 / 03",
                iconRes = R.drawable.ic_qr_logo,
                title = "Chào mừng đến với\nQRBatch Auto Click",
                desc = "Tự động chạm đồng bộ theo nhịp chạy mã QR và số lượng sản phẩm từ trình duyệt Web QRBatch."
            ),
            Slide(
                step = "02 / 03",
                iconRes = R.drawable.ic_qr_scanner,
                title = "Quét QR phê duyệt\nĐăng nhập Web tức thì",
                desc = "Mở mục Quét QR trên ứng dụng để quét mã QR trên trình duyệt máy tính — Web tự đăng nhập với đầy đủ dữ liệu giống hệt mật khẩu."
            ),
            Slide(
                step = "03 / 03",
                iconRes = R.drawable.ic_layers,
                title = "Bảng nổi HUD &\nCập nhật trực tiếp",
                desc = "Đặt điểm chạm linh hoạt, thu gọn thành bong bóng nổi và tự động cập nhật APK mới ngay trong ứng dụng."
            )
        )

        var currentIdx = 0

        val overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(colBg))
            setPadding(dp(22f), dp(22f), dp(22f), dp(24f))
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val stepLabel = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(colPrimary))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val skipBtn = TextView(this).apply {
            text = "Bỏ qua"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colInkMuted))
            setPadding(dp(10f), dp(6f), dp(4f), dp(6f))
            setOnClickListener { dismissWelcomeScreen() }
        }
        topBar.addView(stepLabel)
        topBar.addView(skipBtn)
        overlay.addView(topBar)

        val centerArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val iconBox = FrameLayout(this).apply {
            background = makeRoundedBg(colPrimaryBtn, 22f)
            elevation = dp(6f).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(80f), dp(80f)).apply {
                bottomMargin = dp(24f)
            }
        }
        val slideIcon = ImageView(this).apply {
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(40f), dp(40f), Gravity.CENTER)
        }
        iconBox.addView(slideIcon)

        val slideTitle = TextView(this).apply {
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInk))
            setLineSpacing(dp(4f).toFloat(), 1f)
        }

        val slideDesc = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInkMuted))
            setLineSpacing(dp(5f).toFloat(), 1f)
            setPadding(dp(8f), dp(12f), dp(8f), 0)
        }

        val dotsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(26f) }
        }
        val dotViews = List(slides.size) {
            View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(8f), dp(8f)).apply {
                    leftMargin = dp(4f)
                    rightMargin = dp(4f)
                }
            }.also { dotsRow.addView(it) }
        }

        centerArea.addView(iconBox)
        centerArea.addView(slideTitle)
        centerArea.addView(slideDesc)
        centerArea.addView(dotsRow)
        overlay.addView(centerArea)

        val primaryCta = TextView(this).apply {
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg(colPrimaryBtn, 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            )
        }

        fun renderSlide() {
            val s = slides[currentIdx]
            stepLabel.text = s.step
            slideIcon.setImageResource(s.iconRes)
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
                v.background = makeRoundedBg(if (active) colPrimaryBtn else colOutline, 99f)
            }

            if (currentIdx < slides.lastIndex) {
                primaryCta.text = "Tiếp theo →"
                primaryCta.setOnClickListener {
                    currentIdx++
                    renderSlide()
                }
            } else {
                primaryCta.text = "Bắt đầu ngay"
                primaryCta.setOnClickListener { dismissWelcomeScreen() }
            }
        }

        overlay.addView(primaryCta)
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

    // =========================================================================
    // OVERLAY SERVICE, UPDATER & FIREBASE SYNC
    // =========================================================================
    private fun startFloatingOverlayNow() {
        saveInputsToConfig()
        val serviceIntent = Intent(this, FloatingControlService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        Toast.makeText(this, "Đã mở bảng nổi! Kéo tâm ngắm vào nút cần chạm.", Toast.LENGTH_SHORT).show()
        floatingLaunchBtn.postDelayed({
            refreshOverlayButtonState()
            refreshSystemStatusUi()
        }, 200)
    }

    private fun disableAccessibilityForBanking() {
        if (FloatingControlService.isOverlayActive) {
            stopService(Intent(this, FloatingControlService::class.java))
        }
        val svc = AutoClickAccessibilityService.instance
        if (svc != null && svc.disableServiceSafely()) {
            Toast.makeText(
                this,
                "Đã tắt Trợ năng! Bạn có thể dùng Ngân hàng & MoMo ngay bây giờ.",
                Toast.LENGTH_LONG
            ).show()
            rootFrame.postDelayed({
                refreshOverlayButtonState()
                refreshSystemStatusUi()
            }, 280)
        } else {
            Toast.makeText(
                this,
                "Hãy tắt QRBatch Auto Click trong mục Trợ năng để mở khóa Ngân hàng / MoMo.",
                Toast.LENGTH_LONG
            ).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    private fun promptEnableAccessibilityBeforeOverlay() {
        AlertDialog.Builder(this)
            .setTitle("Bật Trợ năng để tự động chạm")
            .setMessage(
                "Android yêu cầu bật Trợ năng khi dùng Auto Click.\n\n" +
                    "Mẹo an toàn Ngân hàng & MoMo: Khi bạn bấm dấu (✕) đóng bảng nổi, ứng dụng sẽ TỰ ĐỘNG TẮT Trợ năng để MoMo và app ngân hàng giao dịch bình thường."
            )
            .setNegativeButton("Để sau", null)
            .setPositiveButton("Mở Cài đặt Trợ năng") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .show()
    }

    private fun handleBottomCtaClick() {
        if (FloatingControlService.isOverlayActive) {
            val willAutoDisable = AutoClickAccessibilityService.isAutoDisableForBankingEnabled(this)
            val msg = if (willAutoDisable) {
                "Bảng điều khiển nổi sẽ đóng và Trợ năng sẽ tự động tắt để bạn dùng Ngân hàng / MoMo bình thường."
            } else {
                "Bảng điều khiển nổi và các điểm nhấp tự động trên màn hình sẽ tạm dừng."
            }
            AlertDialog.Builder(this)
                .setTitle("Tắt bảng điều khiển nổi?")
                .setMessage(msg)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Tắt ngay") { _, _ ->
                    stopService(Intent(this, FloatingControlService::class.java))
                    floatingLaunchBtn.postDelayed({
                        refreshOverlayButtonState()
                        refreshSystemStatusUi()
                    }, 280)
                    if (!willAutoDisable) {
                        Toast.makeText(this, "Đã tắt bảng điều khiển nổi.", Toast.LENGTH_SHORT).show()
                    }
                }
                .show()
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Vui lòng bật quyền Hiển thị trên ứng dụng khác trước.", Toast.LENGTH_SHORT).show()
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }

        if (!isAccessibilityEnabled()) {
            promptEnableAccessibilityBeforeOverlay()
            return
        }

        startFloatingOverlayNow()
    }

    private var downloadedApkFile: File? = null
    private var updateModalDialog: Dialog? = null
    private var modalProgressBox: LinearLayout? = null
    private var modalProgressStatusText: TextView? = null
    private var modalProgressStatsText: TextView? = null
    private var modalProgressFillView: View? = null
    private var modalProgressTrackView: FrameLayout? = null
    private var modalErrorBox: LinearLayout? = null
    private var modalErrorText: TextView? = null
    private var modalPrimaryBtn: TextView? = null
    private var modalSecondaryBtn: TextView? = null
    private var modalVersionPill: TextView? = null
    private var lastDownloadPct: Int = 0
    private var lastDownloadedBytes: Long = 0L
    private var lastTotalBytes: Long = 0L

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
                if (pendingUpdate?.latestVersion != info.latestVersion) {
                    downloadedApkFile = null
                }
                pendingUpdate = info
                updateTitleText.text = "Có bản mới v${info.latestVersion} (hiện tại v${AppUpdater.CURRENT_VERSION_NAME})"
                updateNotesText.text = info.releaseNotes.ifBlank {
                    "Đã có bản APK mới trên GitHub Releases. Bấm để xem và cập nhật trực tiếp."
                }
                updateBannerCard.visibility = View.VISIBLE
                apkVersionStatusPill.text = "Có bản v${info.latestVersion}"
                apkVersionStatusPill.setTextColor(Color.parseColor(colPrimary))
                apkVersionStatusPill.background = makeRoundedBg(colPrimaryFixed, 99f)

                if (manual || promptedVersionName != info.latestVersion) {
                    promptedVersionName = info.latestVersion
                    showUpdateModal(info)
                }
            } else {
                apkVersionStatusPill.text = "Mới nhất"
                apkVersionStatusPill.setTextColor(Color.parseColor(colEmeraldText))
                apkVersionStatusPill.background = makeRoundedBg(colEmeraldBg, 99f)
                if (manual) {
                    Toast.makeText(this, info.statusMessage, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun parseReleaseBullets(rawNotes: String): List<String> {
        val cleaned = rawNotes
            .replace("\r\n", "\n")
            .split("\n")
            .map { line ->
                line.trim()
                    .trimStart('#', '-', '*', '•', ' ', '\t')
                    .replace("**", "")
                    .trim()
            }
            .filter { it.isNotBlank() && !it.startsWith("http", ignoreCase = true) }
            .take(4)

        return if (cleaned.isNotEmpty()) {
            cleaned
        } else {
            listOf(
                "Tối ưu tốc độ chạm đa điểm ổn định hơn",
                "Đồng bộ mượt mà mã QR & dữ liệu từ Web QRBatch",
                "Cải thiện giao diện bo tròn và trải nghiệm người dùng"
            )
        }
    }

    private fun showUpdateModal(info: AppUpdater.UpdateInfo) {
        if (isFinishing || isDestroyed) return
        updateModalDialog?.dismiss()

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(true)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = makeRoundedBg(colSurfaceCard, 24f, colOutline)
            elevation = dp(18f).toFloat()
            setPadding(dp(24f), dp(24f), dp(24f), dp(20f))
        }

        // Top 56dp Cobalt Icon Tile (rounded-2xl)
        val iconTile = FrameLayout(this).apply {
            background = makeRoundedBg(colPrimaryFixed, 16f)
            layoutParams = LinearLayout.LayoutParams(dp(56f), dp(56f)).apply {
                bottomMargin = dp(16f)
            }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_update)
                setColorFilter(Color.parseColor(colPrimary))
                layoutParams = FrameLayout.LayoutParams(dp(28f), dp(28f), Gravity.CENTER)
            })
        }
        card.addView(iconTile)

        // Title: "Có bản cập nhật mới!"
        card.addView(TextView(this).apply {
            text = "Có bản cập nhật mới!"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInk))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        })

        // Version Pill: v1.9.3 → v1.9.4 (5.8 MB)
        val sizeSuffix = if (info.assetSizeBytes > 0L) {
            " (${AppUpdater.formatMb(info.assetSizeBytes)})"
        } else if (lastTotalBytes > 0L) {
            " (${AppUpdater.formatMb(lastTotalBytes)})"
        } else {
            ""
        }
        val verPill = TextView(this).apply {
            text = "v${AppUpdater.CURRENT_VERSION_NAME} → v${info.latestVersion}$sizeSuffix"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colPrimary))
            background = makeRoundedBg(colPrimaryFixed, 99f)
            setPadding(dp(12f), dp(5f), dp(12f), dp(5f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8f)
                bottomMargin = dp(16f)
            }
        }
        modalVersionPill = verPill
        card.addView(verPill)

        // Changelog Box
        val notesCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colSurfaceLow, 16f, colDivider)
            setPadding(dp(14f), dp(13f), dp(14f), dp(13f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(18f)
            }
        }
        val bullets = parseReleaseBullets(info.releaseNotes)
        bullets.forEachIndexed { idx, line ->
            notesCard.addView(TextView(this).apply {
                text = "• $line"
                textSize = 12.5f
                setTextColor(Color.parseColor(colInkMuted))
                setLineSpacing(dp(2f).toFloat(), 1.15f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) topMargin = dp(6f)
                }
            })
        }
        card.addView(notesCard)

        // Progress Section (smooth rounded bar right inside modal)
        val progressBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (isDownloadingUpdate || downloadedApkFile != null) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(18f)
            }
        }

        val progressHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8f)
            }
        }
        val pStatus = TextView(this).apply {
            text = if (downloadedApkFile != null) "Đã tải xong bản cập nhật" else "Đang tải bản cập nhật..."
            textSize = 12f
            setTextColor(Color.parseColor(colInkMuted))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val pStats = TextView(this).apply {
            text = ""
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(colInk))
        }
        progressHeader.addView(pStatus)
        progressHeader.addView(pStats)
        progressBox.addView(progressHeader)

        val track = FrameLayout(this).apply {
            background = makeRoundedBg(colDivider, 99f)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(10f)
            )
        }
        val fill = View(this).apply {
            background = makeRoundedBg(colPrimaryBtn, 99f)
            layoutParams = FrameLayout.LayoutParams(
                if (downloadedApkFile != null) FrameLayout.LayoutParams.MATCH_PARENT else dp(8f),
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        track.addView(fill)
        progressBox.addView(track)

        modalProgressBox = progressBox
        modalProgressStatusText = pStatus
        modalProgressStatsText = pStats
        modalProgressTrackView = track
        modalProgressFillView = fill
        card.addView(progressBox)

        // Inline Error Box (shown only on failure, with browser fallback)
        val errBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colErrorBg, 14f, colError)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14f)
            }
        }
        val errTxt = TextView(this).apply {
            textSize = 11.5f
            setTextColor(Color.parseColor(colError))
            setLineSpacing(dp(2f).toFloat(), 1.15f)
        }
        val browserLink = TextView(this).apply {
            text = "Mở tải trực tiếp bằng trình duyệt →"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(colPrimary))
            setPadding(0, dp(6f), 0, 0)
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "Không mở được trình duyệt.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        errBox.addView(errTxt)
        errBox.addView(browserLink)
        modalErrorBox = errBox
        modalErrorText = errTxt
        card.addView(errBox)

        // Primary CTA Button (rounded-2xl, 48dp)
        val primaryBtn = TextView(this).apply {
            text = when {
                downloadedApkFile != null -> "Cài đặt ngay"
                isDownloadingUpdate -> "Đang tải xuống..."
                else -> "Cập nhật ngay"
            }
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeRoundedBg(colPrimaryBtn, 16f)
            alpha = if (isDownloadingUpdate) 0.7f else 1f
            isEnabled = !isDownloadingUpdate
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply {
                bottomMargin = dp(6f)
            }
            setOnClickListener {
                val readyFile = downloadedApkFile
                if (readyFile != null && readyFile.exists()) {
                    val (launched, msg) = AppUpdater.launchApkInstaller(this@MainActivity, readyFile)
                    if (!launched) {
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    }
                } else {
                    startApkUpdateDownload()
                }
            }
        }
        modalPrimaryBtn = primaryBtn
        card.addView(primaryBtn)

        // Secondary Ghost Button: "Để sau"
        val secondaryBtn = TextView(this).apply {
            text = if (isDownloadingUpdate) "Ẩn (tiếp tục tải nền)" else "Để sau"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInkMuted))
            background = makeRoundedBg("#00000000", 16f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44f)
            )
            setOnClickListener {
                dialog.dismiss()
            }
        }
        modalSecondaryBtn = secondaryBtn
        card.addView(secondaryBtn)

        dialog.setContentView(card)
        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            win.setDimAmount(0.55f)
            val screenW = resources.displayMetrics.widthPixels
            val targetW = minOf(screenW - dp(32f), dp(340f))
            win.setLayout(targetW, WindowManager.LayoutParams.WRAP_CONTENT)
        }
        dialog.setOnDismissListener {
            if (updateModalDialog === dialog) {
                updateModalDialog = null
            }
        }
        updateModalDialog = dialog
        dialog.show()

        if (isDownloadingUpdate || downloadedApkFile != null) {
            updateModalProgressUi(
                pct = if (downloadedApkFile != null) 100 else lastDownloadPct,
                doneBytes = lastDownloadedBytes,
                totalBytes = lastTotalBytes.takeIf { it > 0L } ?: info.assetSizeBytes,
                completed = downloadedApkFile != null
            )
        }
    }

    private fun updateModalProgressUi(
        pct: Int,
        doneBytes: Long,
        totalBytes: Long,
        completed: Boolean
    ) {
        val box = modalProgressBox ?: return
        box.visibility = View.VISIBLE

        modalProgressStatusText?.text = if (completed) {
            "Đã tải xong bản cập nhật"
        } else {
            "Đang tải bản cập nhật..."
        }

        val statsLabel = if (totalBytes > 0L) {
            val doneMb = String.format(java.util.Locale.US, "%.1f", doneBytes.toDouble() / (1024.0 * 1024.0))
            val totalMb = String.format(java.util.Locale.US, "%.1f", totalBytes.toDouble() / (1024.0 * 1024.0))
            "$pct% ($doneMb / $totalMb MB)"
        } else {
            "$pct%"
        }
        modalProgressStatsText?.text = statsLabel

        val info = pendingUpdate
        if (info != null && totalBytes > 0L) {
            modalVersionPill?.text = "v${AppUpdater.CURRENT_VERSION_NAME} → v${info.latestVersion} (${AppUpdater.formatMb(totalBytes)})"
        }

        val track = modalProgressTrackView
        val fill = modalProgressFillView
        if (track != null && fill != null) {
            track.post {
                val trackW = track.width
                if (trackW > 0) {
                    val targetW = if (completed || pct >= 100) {
                        trackW
                    } else {
                        ((trackW * pct.coerceIn(0, 100)) / 100f).toInt().coerceAtLeast(dp(10f))
                    }
                    fill.layoutParams = FrameLayout.LayoutParams(
                        targetW,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                    fill.requestLayout()
                }
            }
        }
    }

    private fun startApkUpdateDownload() {
        val info = pendingUpdate ?: return
        if (isDownloadingUpdate) return
        isDownloadingUpdate = true
        downloadedApkFile = null
        lastDownloadPct = 0
        lastDownloadedBytes = 0L
        lastTotalBytes = info.assetSizeBytes

        updateActionBtn.text = "Đang tải bản v${info.latestVersion}..."
        modalErrorBox?.visibility = View.GONE
        modalPrimaryBtn?.apply {
            text = "Đang tải xuống..."
            alpha = 0.7f
            isEnabled = false
        }
        modalSecondaryBtn?.text = "Ẩn (tiếp tục tải nền)"
        updateModalProgressUi(0, 0L, info.assetSizeBytes, completed = false)

        AppUpdater.downloadAndInstallApk(
            activity = this,
            apkUrl = info.downloadUrl,
            onProgress = { pct, doneBytes, totalBytes ->
                lastDownloadPct = pct
                lastDownloadedBytes = doneBytes
                lastTotalBytes = totalBytes
                updateActionBtn.text = "Đang tải bản cập nhật... $pct%"
                updateModalProgressUi(pct, doneBytes, totalBytes, completed = false)
            },
            onFinished = { ok, apkFile, msg ->
                isDownloadingUpdate = false
                if (ok && apkFile != null) {
                    downloadedApkFile = apkFile
                    lastDownloadPct = 100
                    lastDownloadedBytes = apkFile.length()
                    lastTotalBytes = apkFile.length()
                    updateActionBtn.text = "Cài đặt ngay (v${info.latestVersion})"
                    updateModalProgressUi(100, apkFile.length(), apkFile.length(), completed = true)
                    modalPrimaryBtn?.apply {
                        text = "Cài đặt ngay"
                        alpha = 1f
                        isEnabled = true
                    }
                    modalSecondaryBtn?.text = "Để sau"

                    val (launched, installMsg) = AppUpdater.launchApkInstaller(this, apkFile)
                    if (!launched) {
                        Toast.makeText(this, installMsg, Toast.LENGTH_LONG).show()
                    }
                } else {
                    updateActionBtn.text = "Thử tải lại"
                    modalErrorText?.text = "$msg Nếu máy báo xung đột chữ ký, hãy tải bằng trình duyệt."
                    modalErrorBox?.visibility = View.VISIBLE
                    modalPrimaryBtn?.apply {
                        text = "Thử tải lại"
                        alpha = 1f
                        isEnabled = true
                    }
                    modalSecondaryBtn?.text = "Để sau"
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun triggerFirebaseSync(forceApply: Boolean, showToast: Boolean) {
        if (forceApply) {
            firebaseStatusText.text = "Đang lấy dữ liệu từ Firebase..."
            firebaseStatusText.setTextColor(Color.parseColor(colPrimary))
        }
        FirebaseSyncClient.fetchLatest(this, forceApply) { res ->
            val label = QrAuthHelper.getAccountLabel(this).ifBlank { "Firebase" }
            if (res.success) {
                if (res.changed) {
                    applyConfigToInputs()
                }
                if (forceApply) {
                    FirebaseSyncClient.fetchCheckProgress(this) { remote ->
                        val queueSize = BarcodeQueueStore.loadExpandedQueue(this).size
                        if (remote != null && queueSize > 0) {
                            val clamped = remote.cursorIndex.coerceIn(0, queueSize)
                            BarcodeQueueStore.setCursor(this, clamped)
                        }
                        refreshBarcodeImeUi()
                        refreshQrAccountUi()
                    }
                } else {
                    refreshBarcodeImeUi()
                    refreshQrAccountUi()
                }
                val prodInfo = if (res.productCount > 0) " · ${res.productCount} mã SP" else ""
                firebaseStatusText.text = "${res.message}$prodInfo"
                firebaseStatusText.setTextColor(Color.parseColor(colEmeraldText))

                if (res.syncedAtLabel.isNotBlank()) {
                    lastSyncTimeLabel.text = res.syncedAtLabel
                }
                dashSyncAccountText.text = if (QrAuthHelper.isInJoinedSession(this)) {
                    "Phiên chung · ${QrAuthHelper.getJoinedSessionName(this)}"
                } else {
                    "Đã đồng bộ · $label"
                }
                dashSyncAccountText.setTextColor(Color.parseColor(colEmeraldText))
                dashSyncPill.background = makeRoundedBg(colEmeraldBg, 99f)
                dashStatusDot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(colEmeraldDot))
                }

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
                        "Đã đồng bộ: ${AutoClickConfig.current.intervalMs}ms · ${AutoClickConfig.current.totalCycles} lượt",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                firebaseStatusText.text = res.message
                firebaseStatusText.setTextColor(Color.parseColor(colAmberText))

                dashSyncAccountText.text = "Chờ đồng bộ · $label"
                dashSyncAccountText.setTextColor(Color.parseColor(colInkMuted))
                dashSyncPill.background = makeRoundedBg(colSurfaceLow, 99f, colOutline)
                dashStatusDot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(colInkSubtle))
                }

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

    private fun refreshSystemStatusUi() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = isAccessibilityEnabled()
        val overlayActive = FloatingControlService.isOverlayActive
        val allGranted = hasOverlay && hasAcc

        isSwitchSyncing = true
        accSwitch.isChecked = hasAcc
        overlaySwitch.isChecked = hasOverlay && overlayActive
        isSwitchSyncing = false

        accStatusSubtitle.text = if (hasAcc) "Đang hoạt động" else "Chưa bật · Chạm để mở Cài đặt"
        accStatusSubtitle.setTextColor(Color.parseColor(if (hasAcc) colEmeraldText else colAmberText))

        overlayStatusSubtitle.text = when {
            !hasOverlay -> "Chưa cấp quyền · Chạm để bật"
            overlayActive -> "Đang hiển thị trên màn hình"
            else -> "Đã cấp quyền · Sẵn sàng khởi chạy"
        }
        overlayStatusSubtitle.setTextColor(
            Color.parseColor(if (hasOverlay) colEmeraldText else colAmberText)
        )

        if (allGranted) {
            systemStatusBadge.text = "Sẵn sàng"
            systemStatusBadge.setTextColor(Color.parseColor(colEmeraldText))
            systemStatusBadge.background = makeRoundedBg(colEmeraldBg, 99f)
        } else if (!hasAcc) {
            systemStatusBadge.text = "An toàn Ngân hàng"
            systemStatusBadge.setTextColor(Color.parseColor(colPrimary))
            systemStatusBadge.background = makeRoundedBg(colPrimaryFixed, 99f)
        } else {
            systemStatusBadge.text = "Cần quyền nổi"
            systemStatusBadge.setTextColor(Color.parseColor(colAmberText))
            systemStatusBadge.background = makeRoundedBg(colAmberBg, 99f, colAmberBorder)
        }

        bankingSafeBox.visibility = if (hasAcc) View.VISIBLE else View.GONE
        restrictedHelpBox.visibility = if (hasAcc) View.GONE else View.VISIBLE
        refreshBarcodeImeUi()
    }

    private fun isBarcodeImeEnabled(): Boolean {
        return try {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
            imm.enabledInputMethodList.any { it.packageName == packageName }
        } catch (_: Exception) {
            false
        }
    }

    private fun isBarcodeImeSelected(): Boolean {
        return try {
            val currentIme = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            ).orEmpty()
            currentIme.startsWith("$packageName/")
        } catch (_: Exception) {
            false
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::barcodeImeBadge.isInitialized) {
            refreshBarcodeImeUi()
        }
    }

    private fun refreshBarcodeImeUi() {
        if (!::barcodeImeBadge.isInitialized || !::barcodeImeQueueSummary.isInitialized) return
        val imeEnabled = isBarcodeImeEnabled()
        val imeSelected = isBarcodeImeSelected()
        if (imeSelected) {
            barcodeImeBadge.text = "Đang chọn"
            barcodeImeBadge.setTextColor(Color.parseColor(colEmeraldText))
            barcodeImeBadge.background = makeRoundedBg(colEmeraldBg, 99f)
        } else if (imeEnabled) {
            barcodeImeBadge.text = "Đã bật"
            barcodeImeBadge.setTextColor(Color.parseColor(colPrimary))
            barcodeImeBadge.background = makeRoundedBg(colPrimaryFixed, 99f)
        } else {
            barcodeImeBadge.text = "Chưa bật"
            barcodeImeBadge.setTextColor(Color.parseColor(colAmberText))
            barcodeImeBadge.background = makeRoundedBg(colAmberBg, 99f, colAmberBorder)
        }

        val products = BarcodeQueueStore.getProductCount(this)
        val queueSize = BarcodeQueueStore.loadExpandedQueue(this).size
        barcodeImeQueueSummary.text = if (queueSize > 0) {
            "Sẵn sàng: $products sản phẩm · $queueSize lượt bắn (+ Enter)"
        } else {
            "Chưa có danh sách mã — bấm 'Đồng bộ ngay' bên dưới"
        }
    }

    private fun refreshOverlayButtonState() {
        val active = FloatingControlService.isOverlayActive
        floatingLaunchLabel.text = if (active) "Tắt bảng điều khiển nổi" else "Bật bảng điều khiển nổi"
        floatingLaunchBtn.background = makeRoundedBg(if (active) colError else colPrimaryBtn, 14f)
    }

    private fun updateSummaryPreview() {
        val interval = intervalInput.text.toString().toLongOrNull()?.coerceAtLeast(200L) ?: AutoClickConfig.current.intervalMs
        val total = totalInput.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: AutoClickConfig.current.totalCycles
        val ptCount = AutoClickConfig.current.points.size

        metricIntervalValue.text = "$interval ms"
        metricTotalValue.text = "$total lượt"
        metricPointsValue.text = "$ptCount điểm"
        pointsCountNumber.text = ptCount.toString()
        refreshPresetStyles(interval)
    }

    private fun refreshPresetStyles(selectedMs: Long) {
        speedPresetViews.forEach { (ms, view) ->
            val isSelected = ms == selectedMs
            view.background = makeRoundedBg(
                colorHex = if (isSelected) colPrimaryBtn else colSurfaceLow,
                radiusDp = 10f,
                strokeHex = if (isSelected) colPrimary else colDivider,
                strokeWidthDp = 1f
            )
            view.setTextColor(Color.parseColor(if (isSelected) "#FFFFFF" else colInkMuted))
        }
    }

    // =========================================================================
    // UI BUILDER HELPERS
    // =========================================================================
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

    private fun makeHairline(colorHex: String): View {
        return View(this).apply {
            setBackgroundColor(Color.parseColor(colorHex))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1f).coerceAtLeast(1)
            )
        }
    }

    private fun makeCardContainer(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colSurfaceCard, 16f, colOutline)
            setPadding(dp(16f), dp(15f), dp(16f), dp(16f))
            elevation = dp(1f).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14f) }
        }
    }

    private fun makeStyledSwitch(): SwitchCompat {
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        return SwitchCompat(this).apply {
            thumbTintList = ColorStateList(
                states,
                intArrayOf(Color.WHITE, Color.WHITE)
            )
            trackTintList = ColorStateList(
                states,
                intArrayOf(Color.parseColor(colPrimaryBtn), Color.parseColor(colOutline))
            )
        }
    }

    private fun makeSystemToggleRow(
        iconRes: Int,
        title: String,
        subtitleView: TextView,
        toggle: SwitchCompat,
        onRowClick: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener { onRowClick() }
        }
        val iconTile = FrameLayout(this).apply {
            background = makeRoundedBg(colPrimaryFixed, 10f)
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f)).apply {
                rightMargin = dp(12f)
            }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(iconRes)
                setColorFilter(Color.parseColor(colPrimary))
                layoutParams = FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER)
            })
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8f)
            }
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 13.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colInk))
            })
            addView(subtitleView)
        }
        row.addView(iconTile)
        row.addView(textCol)
        row.addView(toggle)
        return row
    }

    private fun makeMetricTileValue(initial: String, colorHex: String): TextView {
        return TextView(this).apply {
            text = initial
            textSize = 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(colorHex))
            setPadding(0, dp(4f), 0, 0)
        }
    }

    private fun makeMetricTile(label: String, valueView: TextView, isFirst: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBg(colSurfaceLow, 12f, colDivider)
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (!isFirst) leftMargin = dp(8f)
            }
            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 11f
                setTextColor(Color.parseColor(colInkMuted))
            })
            addView(valueView)
        }
    }

    private fun addCornerBracket(parent: FrameLayout, gravity: Int, colorHex: String) {
        val len = dp(22f)
        val thick = dp(3f)
        val color = Color.parseColor(colorHex)

        val hBar = View(this).apply {
            setBackgroundColor(color)
            layoutParams = FrameLayout.LayoutParams(len, thick, gravity)
        }
        val vBar = View(this).apply {
            setBackgroundColor(color)
            layoutParams = FrameLayout.LayoutParams(thick, len, gravity)
        }
        parent.addView(hBar)
        parent.addView(vBar)
    }

    private fun makeDivider(topDp: Float = 8f, bottomDp: Float = 8f): View {
        return View(this).apply {
            setBackgroundColor(Color.parseColor(colDivider))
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
            textSize = if (large) 15f else 13.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor(colInk))
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            background = makeRoundedBg(colSurfaceLow, 10f, colOutline)
            minimumHeight = dp(if (large) 44f else 40f)
            setPadding(dp(10f), dp(6f), dp(10f), dp(6f))
        }
    }

    private fun makeFieldColumn(label: String, input: EditText): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 11.5f
                setTextColor(Color.parseColor(colInkMuted))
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

    private fun makeStepperBtn(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInk))
            background = makeRoundedBg(colSurfaceLow, 10f, colOutline)
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f)).apply {
                leftMargin = dp(8f)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeOutlineButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colInk))
            background = makeRoundedBg(colSurfaceCard, 12f, colOutline, 1.1f)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            setOnClickListener { onClick() }
        }
    }

    private fun makeThemeToggleBtn(marginRightDp: Float = 0f): FrameLayout {
        return FrameLayout(this).apply {
            background = makeRoundedBg(colSurfaceLow, 12f, colDivider)
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(42f)).apply {
                if (marginRightDp > 0f) rightMargin = dp(marginRightDp)
            }
            isClickable = true
            isFocusable = true
            contentDescription = if (isDarkMode) "Chuyển sang chế độ sáng" else "Chuyển sang chế độ tối"
            setOnClickListener { toggleThemeMode() }
            addView(ImageView(this@MainActivity).apply {
                setImageResource(if (isDarkMode) R.drawable.ic_sun else R.drawable.ic_moon)
                setColorFilter(Color.parseColor(if (isDarkMode) "#FBBF24" else colPrimary))
                layoutParams = FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER)
            })
        }
    }

    private fun makeGoogleSignInButton(label: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRoundedBg(colSurfaceCard, 12f, colOutline, 1.2f)
            setPadding(dp(16f), dp(10f), dp(16f), dp(10f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }

            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_google_g)
                layoutParams = LinearLayout.LayoutParams(dp(20f), dp(20f)).apply {
                    rightMargin = dp(10f)
                }
            })

            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colInk))
            })
        }
    }
}
