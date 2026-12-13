import UIKit

private struct AppleDeckPalette {
    let background: UIColor
    let surfaceVariant: UIColor
    let skuBoxBg: UIColor
    let onSurface: UIColor
    let onSurfaceVariant: UIColor
    let outlineVariant: UIColor
    let primary: UIColor
    let primaryContainer: UIColor
    let onPrimaryContainer: UIColor
    let skuCodeColor: UIColor
    let cobalt: UIColor
    let syncGreen: UIColor
    let darkOnPrimary: UIColor
    let pinAmber: UIColor
    let deleteRed: UIColor

    static func resolve(isDark: Bool) -> AppleDeckPalette {
        if isDark {
            return AppleDeckPalette(
                background: Self.hex("#0F1117"),
                surfaceVariant: Self.hex("#181B24"),
                skuBoxBg: Self.hex("#181B24"),
                onSurface: Self.hex("#F9FAFB"),
                onSurfaceVariant: Self.hex("#9CA3AF"),
                outlineVariant: Self.hex("#2D3240"),
                primary: Self.hex("#60A5FA"),
                primaryContainer: Self.hex("#1E3A8A"),
                onPrimaryContainer: Self.hex("#DBEAFE"),
                skuCodeColor: Self.hex("#10B981"),
                cobalt: Self.hex("#1D4ED8"),
                syncGreen: Self.hex("#10B981"),
                darkOnPrimary: Self.hex("#0F172A"),
                pinAmber: Self.hex("#B45309"),
                deleteRed: Self.hex("#DC2626")
            )
        } else {
            return AppleDeckPalette(
                background: Self.hex("#FFFFFF"),
                surfaceVariant: Self.hex("#F3F4F6"),
                skuBoxBg: Self.hex("#F8F9FB"),
                onSurface: Self.hex("#111827"),
                onSurfaceVariant: Self.hex("#6A707E"),
                outlineVariant: Self.hex("#E5E7EB"),
                primary: Self.hex("#1D4ED8"),
                primaryContainer: Self.hex("#EFF6FF"),
                onPrimaryContainer: Self.hex("#1E40AF"),
                skuCodeColor: Self.hex("#1D4ED8"),
                cobalt: Self.hex("#1D4ED8"),
                syncGreen: Self.hex("#10B981"),
                darkOnPrimary: Self.hex("#0F172A"),
                pinAmber: Self.hex("#B45309"),
                deleteRed: Self.hex("#DC2626")
            )
        }
    }

    static func hex(_ hex: String) -> UIColor {
        let clean = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var rgb: UInt64 = 0
        Scanner(string: clean).scanHexInt64(&rgb)
        let r = CGFloat((rgb & 0xFF0000) >> 16) / 255.0
        let g = CGFloat((rgb & 0x00FF00) >> 8) / 255.0
        let b = CGFloat(rgb & 0x0000FF) / 255.0
        return UIColor(red: r, green: g, blue: b, alpha: 1.0)
    }
}

final class KeyboardViewController: UIInputViewController {

    private let delayOptions: [(ms: Int, shortLabel: String, fullLabel: String)] = [
        (150, "0.15s", "0.15s / mã"),
        (250, "0.25s", "0.25s / mã"),
        (400, "0.4s", "0.4s / mã"),
        (600, "0.6s", "0.6s / mã"),
        (1000, "1.0s", "1.0s / mã"),
        (1500, "1.5s", "1.5s / mã"),
        (2000, "2.0s", "2.0s / mã"),
        (3000, "3.0s", "3.0s / mã"),
        (5000, "5.0s", "5.0s / mã"),
    ]

    private let store = BarcodeSharedStore.shared
    private var queue: [ScanStepEntry] = []
    private var cursorIndex: Int = 0
    private var isAutoFiring: Bool = false
    private var isSyncing: Bool = false
    private var statusMessage: String = ""
    private var lastSyncedChannelId: String = ""
    private var autoFireWorkItem: DispatchWorkItem?
    private var heightConstraint: NSLayoutConstraint?

    // Row 1
    private let statusDot = UIView()
    private let progressLabel = UILabel()
    private let globeButton = UIButton(type: .system)
    private let syncPillButton = UIButton(type: .system)
    private let resetPillButton = UIButton(type: .system)
    private let themePillButton = UIButton(type: .system)

    // Row 2
    private let skuBox = UIView()
    private let skuCodeLabel = UILabel()
    private let skuSeqLabel = UILabel()
    private let statusSubLabel = UILabel()

    // Row 3
    private let prevButton = UIButton(type: .system)
    private let playPauseButton = UIButton(type: .system)
    private let stepOneButton = UIButton(type: .system)
    private let nextButton = UIButton(type: .system)

    // Row 4
    private let delaySelectContainer = UIControl()
    private let delayClockIcon = UIImageView()
    private let delayValueLabel = UILabel()
    private let delayChevronIcon = UIImageView()
    private let enterToggleButton = UIButton(type: .system)
    private let backspaceButton = UIButton(type: .system)
    private let returnKeyButton = UIButton(type: .system)

    // In-keyboard Apple-style Delay Picker Overlay
    private let delayOverlayBackdrop = UIView()
    private let delayOverlayCard = UIView()
    private let delayOverlayTitle = UILabel()
    private let delayOverlayCloseBtn = UIButton(type: .system)
    private var delayOptionButtons: [(ms: Int, button: UIButton)] = []

    override func viewDidLoad() {
        super.viewDidLoad()
        buildAppleScannerDeck()
        buildDelayPickerOverlay()
        reloadFromStore()
        refreshUI()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        globeButton.isHidden = !needsInputModeSwitchKey
        let prevChannel = lastSyncedChannelId
        reloadFromStore()
        let activeChannel = store.getChannelId()
        let channelChanged = !activeChannel.isEmpty && !prevChannel.isEmpty && activeChannel != prevChannel
        if !activeChannel.isEmpty && !queue.isEmpty {
            lastSyncedChannelId = activeChannel
        }
        if !isAutoFiring && store.shouldAutoResumeAutoFire() && !queue.isEmpty && cursorIndex < queue.count {
            isAutoFiring = true
            statusMessage = "Đang tự động nhập tiếp lượt \(cursorIndex + 1)/\(queue.count)..."
            refreshUI()
            scheduleNextAutoFire(delaySec: max(0.25, Double(store.getFireIntervalMs()) / 1000.0))
        } else {
            refreshUI()
            if !queue.isEmpty && !channelChanged && !isSyncing && hasFullAccess && !activeChannel.isEmpty {
                pullRemoteProgress(silent: true)
            }
        }
        if (queue.isEmpty || channelChanged) && !isSyncing && hasFullAccess && !activeChannel.isEmpty {
            triggerKeyboardSync(silent: true)
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        if isAutoFiring && cursorIndex < queue.count {
            store.setAutoFireResumeActive(true, windowSec: 20.0)
            stopAutoFire(clearResume: false)
            pushProgressToCloud(status: "paused")
        } else {
            stopAutoFire(clearResume: true)
        }
        hideDelayPicker()
        super.viewWillDisappear(animated)
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        if store.getThemeMode() == .system {
            applyTheme()
        }
    }

    private func isDarkActive() -> Bool {
        switch store.getThemeMode() {
        case .dark: return true
        case .light: return false
        case .system: return traitCollection.userInterfaceStyle == .dark
        }
    }

    private func buildAppleScannerDeck() {
        let rootStack = UIStackView()
        rootStack.axis = .vertical
        rootStack.spacing = 12
        rootStack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(rootStack)

        let hc = view.heightAnchor.constraint(equalToConstant: 244)
        hc.priority = UILayoutPriority(999)
        hc.isActive = true
        heightConstraint = hc

        NSLayoutConstraint.activate([
            rootStack.topAnchor.constraint(equalTo: view.topAnchor, constant: 14),
            rootStack.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 14),
            rootStack.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -14),
            rootStack.bottomAnchor.constraint(lessThanOrEqualTo: view.bottomAnchor, constant: -14),
        ])

        // MARK: Row 1 — Top Status & Utility Bar
        let topRow = UIStackView()
        topRow.axis = .horizontal
        topRow.alignment = .center
        topRow.spacing = 6

        statusDot.translatesAutoresizingMaskIntoConstraints = false
        statusDot.layer.cornerRadius = 4
        NSLayoutConstraint.activate([
            statusDot.widthAnchor.constraint(equalToConstant: 8),
            statusDot.heightAnchor.constraint(equalToConstant: 8),
        ])

        progressLabel.font = UIFont.monospacedDigitSystemFont(ofSize: 15, weight: .semibold)
        progressLabel.setContentHuggingPriority(.required, for: .horizontal)

        configureCompactSymbolButton(globeButton, symbol: "globe", size: 13)
        globeButton.layer.cornerRadius = 14
        globeButton.layer.borderWidth = 1
        globeButton.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activate([
            globeButton.widthAnchor.constraint(equalToConstant: 28),
            globeButton.heightAnchor.constraint(equalToConstant: 28),
        ])
        globeButton.addTarget(self, action: #selector(handleSwitchKeyboard), for: .touchUpInside)
        globeButton.isHidden = !needsInputModeSwitchKey

        let topSpacer = UIView()
        topSpacer.setContentHuggingPriority(.defaultLow, for: .horizontal)

        configureTopPill(syncPillButton, symbol: "arrow.triangle.2.circlepath", title: "Đồng bộ", action: #selector(handleSyncTap))
        configureTopPill(resetPillButton, symbol: "arrow.counterclockwise", title: "0", action: #selector(handleResetTap))
        configureTopPill(themePillButton, symbol: "circle.lefthalf.filled", title: "Hệ thống", action: #selector(handleCycleThemeTap))

        let pillsStack = UIStackView(arrangedSubviews: [syncPillButton, resetPillButton, themePillButton])
        pillsStack.axis = .horizontal
        pillsStack.alignment = .center
        pillsStack.spacing = 4

        topRow.addArrangedSubview(statusDot)
        topRow.addArrangedSubview(progressLabel)
        topRow.addArrangedSubview(globeButton)
        topRow.addArrangedSubview(topSpacer)
        topRow.addArrangedSubview(pillsStack)
        rootStack.addArrangedSubview(topRow)

        // MARK: Row 2 — Active SKU Display Box
        skuBox.layer.cornerRadius = 14
        skuBox.layer.borderWidth = 1
        skuBox.translatesAutoresizingMaskIntoConstraints = false

        let skuVStack = UIStackView()
        skuVStack.axis = .vertical
        skuVStack.spacing = 4
        skuVStack.translatesAutoresizingMaskIntoConstraints = false
        skuBox.addSubview(skuVStack)

        NSLayoutConstraint.activate([
            skuVStack.topAnchor.constraint(equalTo: skuBox.topAnchor, constant: 10),
            skuVStack.bottomAnchor.constraint(equalTo: skuBox.bottomAnchor, constant: -10),
            skuVStack.leadingAnchor.constraint(equalTo: skuBox.leadingAnchor, constant: 12),
            skuVStack.trailingAnchor.constraint(equalTo: skuBox.trailingAnchor, constant: -12),
        ])

        let skuTopLine = UIStackView()
        skuTopLine.axis = .horizontal
        skuTopLine.alignment = .center
        skuTopLine.spacing = 8

        skuCodeLabel.font = UIFont.monospacedSystemFont(ofSize: 12.5, weight: .semibold)
        skuCodeLabel.lineBreakMode = .byTruncatingMiddle
        skuCodeLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)

        skuSeqLabel.font = UIFont.monospacedSystemFont(ofSize: 11, weight: .medium)
        skuSeqLabel.setContentHuggingPriority(.required, for: .horizontal)
        skuSeqLabel.setContentCompressionResistancePriority(.required, for: .horizontal)

        skuTopLine.addArrangedSubview(skuCodeLabel)
        skuTopLine.addArrangedSubview(skuSeqLabel)

        statusSubLabel.font = UIFont.monospacedDigitSystemFont(ofSize: 12, weight: .regular)
        statusSubLabel.lineBreakMode = .byTruncatingTail

        skuVStack.addArrangedSubview(skuTopLine)
        skuVStack.addArrangedSubview(statusSubLabel)
        rootStack.addArrangedSubview(skuBox)

        // MARK: Row 3 — Primary Transport & Action Row (44pt | 1fr | 1fr | 44pt)
        let actionRow = UIStackView()
        actionRow.axis = .horizontal
        actionRow.alignment = .fill
        actionRow.spacing = 8

        configureSquareNavButton(prevButton, symbol: "chevron.left", action: #selector(handlePrevTap))
        configureSquareNavButton(nextButton, symbol: "chevron.right", action: #selector(handleNextTap))

        playPauseButton.layer.cornerRadius = 12
        playPauseButton.titleLabel?.font = UIFont.systemFont(ofSize: 13.5, weight: .semibold)
        playPauseButton.heightAnchor.constraint(equalToConstant: 44).isActive = true
        playPauseButton.imageEdgeInsets = UIEdgeInsets(top: 0, left: 0, bottom: 0, right: 5)
        playPauseButton.titleEdgeInsets = UIEdgeInsets(top: 0, left: 3, bottom: 0, right: 0)
        playPauseButton.addTarget(self, action: #selector(handleToggleAutoFire), for: .touchUpInside)

        stepOneButton.layer.cornerRadius = 12
        stepOneButton.titleLabel?.font = UIFont.systemFont(ofSize: 13.5, weight: .semibold)
        stepOneButton.setTitle("+1 Mã", for: .normal)
        let retImg = UIImage(systemName: "return", withConfiguration: UIImage.SymbolConfiguration(pointSize: 13, weight: .semibold))
        stepOneButton.setImage(retImg, for: .normal)
        stepOneButton.semanticContentAttribute = .forceRightToLeft
        stepOneButton.imageEdgeInsets = UIEdgeInsets(top: 0, left: 5, bottom: 0, right: 0)
        stepOneButton.heightAnchor.constraint(equalToConstant: 44).isActive = true
        stepOneButton.addTarget(self, action: #selector(handleStepOneTap), for: .touchUpInside)

        actionRow.addArrangedSubview(prevButton)
        actionRow.addArrangedSubview(playPauseButton)
        actionRow.addArrangedSubview(stepOneButton)
        actionRow.addArrangedSubview(nextButton)
        playPauseButton.widthAnchor.constraint(equalTo: stepOneButton.widthAnchor).isActive = true
        rootStack.addArrangedSubview(actionRow)

        // MARK: Row 4 — Bottom Controls: Seconds Select + Compact Keycaps
        let bottomRow = UIStackView()
        bottomRow.axis = .horizontal
        bottomRow.alignment = .center
        bottomRow.spacing = 8

        delaySelectContainer.layer.cornerRadius = 12
        delaySelectContainer.layer.borderWidth = 1
        delaySelectContainer.translatesAutoresizingMaskIntoConstraints = false
        delaySelectContainer.heightAnchor.constraint(equalToConstant: 36).isActive = true
        delaySelectContainer.setContentHuggingPriority(.defaultLow, for: .horizontal)
        delaySelectContainer.setContentCompressionResistancePriority(.defaultHigh, for: .horizontal)
        delaySelectContainer.addTarget(self, action: #selector(handleToggleDelayPicker), for: .touchUpInside)

        delayClockIcon.image = UIImage(systemName: "clock", withConfiguration: UIImage.SymbolConfiguration(pointSize: 14, weight: .medium))
        delayClockIcon.contentMode = .scaleAspectFit
        delayClockIcon.translatesAutoresizingMaskIntoConstraints = false
        delayClockIcon.widthAnchor.constraint(equalToConstant: 16).isActive = true
        delayClockIcon.heightAnchor.constraint(equalToConstant: 16).isActive = true

        delayValueLabel.font = UIFont.monospacedSystemFont(ofSize: 12, weight: .semibold)
        delayValueLabel.adjustsFontSizeToFitWidth = true
        delayValueLabel.minimumScaleFactor = 0.85
        delayValueLabel.setContentHuggingPriority(.defaultLow, for: .horizontal)
        delayValueLabel.setContentCompressionResistancePriority(.required, for: .horizontal)
        delayValueLabel.translatesAutoresizingMaskIntoConstraints = false

        delayChevronIcon.image = UIImage(systemName: "chevron.up.chevron.down", withConfiguration: UIImage.SymbolConfiguration(pointSize: 11, weight: .semibold))
        delayChevronIcon.contentMode = .scaleAspectFit
        delayChevronIcon.translatesAutoresizingMaskIntoConstraints = false
        delayChevronIcon.widthAnchor.constraint(equalToConstant: 12).isActive = true
        delayChevronIcon.heightAnchor.constraint(equalToConstant: 14).isActive = true

        let delayInner = UIStackView(arrangedSubviews: [delayClockIcon, delayValueLabel, delayChevronIcon])
        delayInner.axis = .horizontal
        delayInner.alignment = .center
        delayInner.spacing = 6
        delayInner.isUserInteractionEnabled = false
        delayInner.translatesAutoresizingMaskIntoConstraints = false
        delaySelectContainer.addSubview(delayInner)

        NSLayoutConstraint.activate([
            delayInner.leadingAnchor.constraint(equalTo: delaySelectContainer.leadingAnchor, constant: 10),
            delayInner.trailingAnchor.constraint(equalTo: delaySelectContainer.trailingAnchor, constant: -10),
            delayInner.centerYAnchor.constraint(equalTo: delaySelectContainer.centerYAnchor),
        ])

        // Compact Keycaps on right
        let enterImg = UIImage(systemName: "return", withConfiguration: UIImage.SymbolConfiguration(pointSize: 11.5, weight: .semibold))
        enterToggleButton.setImage(enterImg, for: .normal)
        enterToggleButton.setTitle(" Enter", for: .normal)
        enterToggleButton.titleLabel?.font = UIFont.systemFont(ofSize: 11.5, weight: .semibold)
        enterToggleButton.layer.cornerRadius = 8
        enterToggleButton.layer.borderWidth = 1
        enterToggleButton.contentEdgeInsets = UIEdgeInsets(top: 0, left: 9, bottom: 0, right: 9)
        enterToggleButton.heightAnchor.constraint(equalToConstant: 36).isActive = true
        enterToggleButton.setContentHuggingPriority(.required, for: .horizontal)
        enterToggleButton.addTarget(self, action: #selector(handleEnterToggleTap), for: .touchUpInside)

        configureCompactKeycap(backspaceButton, symbol: "delete.left", action: #selector(handleClearTap))
        configureCompactKeycap(returnKeyButton, symbol: "return.left", action: #selector(handleManualEnterTap))

        let keycapsStack = UIStackView(arrangedSubviews: [enterToggleButton, backspaceButton, returnKeyButton])
        keycapsStack.axis = .horizontal
        keycapsStack.alignment = .center
        keycapsStack.spacing = 4
        keycapsStack.setContentHuggingPriority(.required, for: .horizontal)

        bottomRow.addArrangedSubview(delaySelectContainer)
        bottomRow.addArrangedSubview(keycapsStack)
        rootStack.addArrangedSubview(bottomRow)
    }

    private func buildDelayPickerOverlay() {
        delayOverlayBackdrop.translatesAutoresizingMaskIntoConstraints = false
        delayOverlayBackdrop.isHidden = true
        view.addSubview(delayOverlayBackdrop)

        NSLayoutConstraint.activate([
            delayOverlayBackdrop.topAnchor.constraint(equalTo: view.topAnchor),
            delayOverlayBackdrop.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            delayOverlayBackdrop.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            delayOverlayBackdrop.trailingAnchor.constraint(equalTo: view.trailingAnchor),
        ])

        delayOverlayCard.translatesAutoresizingMaskIntoConstraints = false
        delayOverlayCard.layer.cornerRadius = 16
        delayOverlayCard.layer.borderWidth = 1
        delayOverlayBackdrop.addSubview(delayOverlayCard)

        NSLayoutConstraint.activate([
            delayOverlayCard.topAnchor.constraint(equalTo: delayOverlayBackdrop.topAnchor, constant: 10),
            delayOverlayCard.bottomAnchor.constraint(equalTo: delayOverlayBackdrop.bottomAnchor, constant: -10),
            delayOverlayCard.leadingAnchor.constraint(equalTo: delayOverlayBackdrop.leadingAnchor, constant: 12),
            delayOverlayCard.trailingAnchor.constraint(equalTo: delayOverlayBackdrop.trailingAnchor, constant: -12),
        ])

        let header = UIStackView()
        header.axis = .horizontal
        header.alignment = .center

        delayOverlayTitle.text = "Chọn độ trễ nhập (giây / mã)"
        delayOverlayTitle.font = UIFont.systemFont(ofSize: 13, weight: .semibold)

        delayOverlayCloseBtn.setTitle("Đóng", for: .normal)
        delayOverlayCloseBtn.titleLabel?.font = UIFont.systemFont(ofSize: 12, weight: .semibold)
        delayOverlayCloseBtn.addTarget(self, action: #selector(handleCloseDelayPicker), for: .touchUpInside)

        header.addArrangedSubview(delayOverlayTitle)
        header.addArrangedSubview(delayOverlayCloseBtn)

        let gridVStack = UIStackView()
        gridVStack.axis = .vertical
        gridVStack.spacing = 6
        gridVStack.distribution = .fillEqually

        delayOptionButtons.removeAll()
        for rowIdx in 0..<3 {
            let rowStack = UIStackView()
            rowStack.axis = .horizontal
            rowStack.spacing = 6
            rowStack.distribution = .fillEqually
            for colIdx in 0..<3 {
                let optIdx = rowIdx * 3 + colIdx
                guard optIdx < delayOptions.count else { continue }
                let opt = delayOptions[optIdx]
                let btn = UIButton(type: .system)
                btn.setTitle(opt.fullLabel, for: .normal)
                btn.titleLabel?.font = UIFont.monospacedSystemFont(ofSize: 12, weight: .semibold)
                btn.layer.cornerRadius = 10
                btn.layer.borderWidth = 1
                btn.tag = opt.ms
                btn.addTarget(self, action: #selector(handleSelectDelayOption(_:)), for: .touchUpInside)
                delayOptionButtons.append((ms: opt.ms, button: btn))
                rowStack.addArrangedSubview(btn)
            }
            gridVStack.addArrangedSubview(rowStack)
        }

        let overlayStack = UIStackView(arrangedSubviews: [header, gridVStack])
        overlayStack.axis = .vertical
        overlayStack.spacing = 10
        overlayStack.translatesAutoresizingMaskIntoConstraints = false
        delayOverlayCard.addSubview(overlayStack)

        NSLayoutConstraint.activate([
            overlayStack.topAnchor.constraint(equalTo: delayOverlayCard.topAnchor, constant: 12),
            overlayStack.bottomAnchor.constraint(equalTo: delayOverlayCard.bottomAnchor, constant: -12),
            overlayStack.leadingAnchor.constraint(equalTo: delayOverlayCard.leadingAnchor, constant: 12),
            overlayStack.trailingAnchor.constraint(equalTo: delayOverlayCard.trailingAnchor, constant: -12),
        ])
    }

    private func configureTopPill(_ btn: UIButton, symbol: String, title: String, action: Selector) {
        let img = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 11.5, weight: .medium))
        btn.setImage(img, for: .normal)
        btn.setTitle(" \(title)", for: .normal)
        btn.titleLabel?.font = UIFont.systemFont(ofSize: 11, weight: .medium)
        btn.layer.cornerRadius = 14
        btn.layer.borderWidth = 1
        btn.contentEdgeInsets = UIEdgeInsets(top: 0, left: 8, bottom: 0, right: 8)
        btn.heightAnchor.constraint(equalToConstant: 28).isActive = true
        btn.addTarget(self, action: action, for: .touchUpInside)
    }

    private func configureCompactSymbolButton(_ btn: UIButton, symbol: String, size: CGFloat) {
        let img = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: size, weight: .medium))
        btn.setImage(img, for: .normal)
    }

    private func configureSquareNavButton(_ btn: UIButton, symbol: String, action: Selector) {
        let img = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 16, weight: .semibold))
        btn.setImage(img, for: .normal)
        btn.layer.cornerRadius = 12
        btn.layer.borderWidth = 1
        btn.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activate([
            btn.widthAnchor.constraint(equalToConstant: 44),
            btn.heightAnchor.constraint(equalToConstant: 44),
        ])
        btn.addTarget(self, action: action, for: .touchUpInside)
    }

    private func configureCompactKeycap(_ btn: UIButton, symbol: String, action: Selector) {
        let img = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 14, weight: .medium))
        btn.setImage(img, for: .normal)
        btn.layer.cornerRadius = 8
        btn.layer.borderWidth = 1
        btn.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activate([
            btn.widthAnchor.constraint(equalToConstant: 36),
            btn.heightAnchor.constraint(equalToConstant: 36),
        ])
        btn.addTarget(self, action: action, for: .touchUpInside)
    }

    private func applyTheme() {
        let dark = isDarkActive()
        let p = AppleDeckPalette.resolve(isDark: dark)
        let themeMode = store.getThemeMode()

        view.backgroundColor = p.background
        progressLabel.textColor = p.onSurface

        for pill in [globeButton, syncPillButton, resetPillButton, themePillButton] {
            pill.backgroundColor = p.surfaceVariant
            pill.layer.borderColor = p.outlineVariant.cgColor
            pill.setTitleColor(p.onSurface, for: .normal)
            pill.tintColor = (pill === themePillButton) ? p.primary : p.onSurfaceVariant
        }

        let themeImg = UIImage(systemName: themeMode.symbolName, withConfiguration: UIImage.SymbolConfiguration(pointSize: 11.5, weight: .medium))
        themePillButton.setImage(themeImg, for: .normal)
        themePillButton.setTitle(" \(themeMode.label)", for: .normal)

        skuBox.backgroundColor = p.skuBoxBg
        skuBox.layer.borderColor = p.outlineVariant.cgColor
        skuCodeLabel.textColor = queue.isEmpty ? p.onSurfaceVariant : p.skuCodeColor
        skuSeqLabel.textColor = p.skuCodeColor
        statusSubLabel.textColor = p.onSurfaceVariant

        for nav in [prevButton, nextButton] {
            nav.backgroundColor = p.surfaceVariant
            nav.layer.borderColor = p.outlineVariant.cgColor
            nav.tintColor = p.onSurface
        }

        playPauseButton.backgroundColor = p.cobalt
        playPauseButton.setTitleColor(.white, for: .normal)
        playPauseButton.tintColor = .white

        stepOneButton.backgroundColor = p.syncGreen
        stepOneButton.setTitleColor(p.darkOnPrimary, for: .normal)
        stepOneButton.tintColor = p.darkOnPrimary

        delaySelectContainer.backgroundColor = p.surfaceVariant
        delaySelectContainer.layer.borderColor = p.outlineVariant.cgColor
        delayClockIcon.tintColor = p.primary
        delayValueLabel.textColor = p.onSurface
        delayChevronIcon.tintColor = p.onSurfaceVariant

        let enterActive = store.getSubmitMode().isActive
        if enterActive {
            enterToggleButton.backgroundColor = p.primaryContainer
            enterToggleButton.layer.borderColor = p.primary.cgColor
            enterToggleButton.setTitleColor(p.onPrimaryContainer, for: .normal)
            enterToggleButton.tintColor = p.onPrimaryContainer
        } else {
            enterToggleButton.backgroundColor = p.surfaceVariant
            enterToggleButton.layer.borderColor = p.outlineVariant.cgColor
            enterToggleButton.setTitleColor(p.onSurfaceVariant, for: .normal)
            enterToggleButton.tintColor = p.onSurfaceVariant
        }

        backspaceButton.backgroundColor = p.surfaceVariant
        backspaceButton.layer.borderColor = p.outlineVariant.cgColor
        backspaceButton.tintColor = p.deleteRed

        returnKeyButton.backgroundColor = p.surfaceVariant
        returnKeyButton.layer.borderColor = p.outlineVariant.cgColor
        returnKeyButton.tintColor = p.onSurfaceVariant

        delayOverlayBackdrop.backgroundColor = dark ? UIColor.black.withAlphaComponent(0.55) : UIColor.black.withAlphaComponent(0.22)
        delayOverlayCard.backgroundColor = p.background
        delayOverlayCard.layer.borderColor = p.outlineVariant.cgColor
        delayOverlayTitle.textColor = p.onSurface
        delayOverlayCloseBtn.setTitleColor(p.primary, for: .normal)
        refreshDelayOptionButtons(palette: p)
    }

    private func refreshDelayOptionButtons(palette p: AppleDeckPalette) {
        let activeMs = store.getFireIntervalMs()
        for (ms, btn) in delayOptionButtons {
            let selected = (ms == activeMs)
            if selected {
                btn.backgroundColor = p.primaryContainer
                btn.layer.borderColor = p.primary.cgColor
                btn.setTitleColor(p.onPrimaryContainer, for: .normal)
            } else {
                btn.backgroundColor = p.surfaceVariant
                btn.layer.borderColor = p.outlineVariant.cgColor
                btn.setTitleColor(p.onSurface, for: .normal)
            }
        }
    }

    private func formattedDelayLabel(_ ms: Int) -> String {
        if let match = delayOptions.first(where: { $0.ms == ms }) {
            return match.fullLabel
        }
        let sec = Double(ms) / 1000.0
        return String(format: "%.2gs / mã", sec)
    }

    private func reloadFromStore() {
        store.pullSharedBridge()
        queue = store.loadExpandedQueue()
        cursorIndex = min(max(0, store.getCursor()), queue.count)
    }

    @objc private func handleSyncTap() {
        triggerKeyboardSync(silent: false)
    }

    private func triggerKeyboardSync(silent: Bool) {
        if isSyncing { return }
        stopAutoFire()

        if !hasFullAccess {
            statusMessage = "Bật 'Cho phép truy cập đầy đủ' trong Cài đặt → Bàn phím"
            refreshUI()
            return
        }

        store.pullSharedBridge()

        if !silent, let clip = UIPasteboard.general.string,
           let extracted = store.extractChannelId(from: clip) {
            if extracted != store.getChannelId() {
                store.saveChannelId(extracted)
            }
        }

        let channel = store.getChannelId()
        if channel.isEmpty {
            statusMessage = store.hasSharedBridge()
                ? "Mở app QRBatch đăng nhập hoặc sao chép mã kênh qrb_..."
                : "Bấm 'Chép kênh' trong app QRBatch rồi bấm 'Đồng bộ' ở trên"
            refreshUI()
            return
        }

        isSyncing = true
        statusMessage = "Đang đồng bộ danh sách mã từ Firebase..."
        refreshUI()

        FirebaseSyncClient.fetchLatest(channelId: channel) { [weak self] res in
            guard let self = self else { return }
            self.isSyncing = false
            self.reloadFromStore()
            if res.success {
                self.lastSyncedChannelId = channel
            }
            self.statusMessage = res.success
                ? (res.productCount > 0 ? "Đã đồng bộ \(res.queueCount) mã bắn (\(res.productCount) SP)" : res.message)
                : res.message
            self.refreshUI()
            if res.success {
                self.pullRemoteProgress(silent: silent)
            }
        }
    }

    @objc private func handleResetTap() {
        stopAutoFire()
        cursorIndex = 0
        store.setCursor(0)
        pushProgressToCloud(status: "idle")
        statusMessage = "Đã đặt lại về lượt 0/\(queue.count)"
        refreshUI()
    }

    @objc private func handleCycleThemeTap() {
        let next = store.cycleThemeMode()
        statusMessage = next.statusLabel
        refreshUI()
    }

    @objc private func handleSwitchKeyboard() {
        stopAutoFire()
        advanceToNextInputMode()
    }

    @objc private func handlePrevTap() {
        stopAutoFire()
        guard !queue.isEmpty else { return }
        cursorIndex = max(0, cursorIndex - 1)
        store.setCursor(cursorIndex)
        pushProgressToCloud(status: "paused")
        statusMessage = "Đã chuyển đến lượt \(cursorIndex)/\(queue.count)"
        refreshUI()
    }

    @objc private func handleNextTap() {
        stopAutoFire()
        guard !queue.isEmpty else { return }
        cursorIndex = min(queue.count, cursorIndex + 1)
        store.setCursor(cursorIndex)
        pushProgressToCloud(status: cursorIndex >= queue.count ? "completed" : "paused")
        statusMessage = "Đã chuyển đến lượt \(cursorIndex)/\(queue.count)"
        refreshUI()
    }

    @objc private func handleToggleAutoFire() {
        if isAutoFiring {
            stopAutoFire()
            pushProgressToCloud(status: "paused")
            statusMessage = "Đã tạm dừng ở lượt \(cursorIndex)/\(queue.count) (đã đồng bộ)"
            refreshUI()
        } else {
            startAutoFire()
        }
    }

    @objc private func handleStepOneTap() {
        stopAutoFire()
        reloadFromStore()
        guard !queue.isEmpty else {
            statusMessage = "Chưa có mã sản phẩm — bấm Đồng bộ"
            refreshUI()
            return
        }
        if cursorIndex >= queue.count {
            cursorIndex = 0
        }
        fireNextEntry(fromAutoLoop: false)
    }

    @objc private func handleToggleDelayPicker() {
        if delayOverlayBackdrop.isHidden {
            let p = AppleDeckPalette.resolve(isDark: isDarkActive())
            refreshDelayOptionButtons(palette: p)
            view.bringSubviewToFront(delayOverlayBackdrop)
            delayOverlayBackdrop.isHidden = false
            delayOverlayBackdrop.alpha = 0
            UIView.animate(withDuration: 0.14) {
                self.delayOverlayBackdrop.alpha = 1
            }
        } else {
            hideDelayPicker()
        }
    }

    @objc private func handleCloseDelayPicker() {
        hideDelayPicker()
    }

    private func hideDelayPicker() {
        guard !delayOverlayBackdrop.isHidden else { return }
        delayOverlayBackdrop.isHidden = true
    }

    @objc private func handleSelectDelayOption(_ sender: UIButton) {
        let ms = sender.tag
        store.setFireIntervalMs(ms)
        hideDelayPicker()
        statusMessage = "Độ trễ nhập: \(formattedDelayLabel(ms))"
        refreshUI()
    }

    @objc private func handleEnterToggleTap() {
        let next = store.toggleEnterMode()
        statusMessage = next.descriptionText
        refreshUI()
    }

    @objc private func handleClearTap() {
        if let before = textDocumentProxy.documentContextBeforeInput, !before.isEmpty {
            for _ in 0..<min(before.count, 120) {
                textDocumentProxy.deleteBackward()
            }
        } else {
            textDocumentProxy.deleteBackward()
        }
        statusMessage = "Đã gửi phím Backspace"
        refreshUI()
    }

    @objc private func handleManualEnterTap() {
        textDocumentProxy.insertText("\n")
        statusMessage = "Đã gửi phím Xuống dòng"
        refreshUI()
    }

    private func startAutoFire() {
        reloadFromStore()
        guard !queue.isEmpty else {
            statusMessage = "Chưa có mã sản phẩm — bấm Đồng bộ"
            refreshUI()
            return
        }
        if cursorIndex >= queue.count {
            cursorIndex = 0
            store.setCursor(0)
        }
        isAutoFiring = true
        store.setAutoFireResumeActive(true, windowSec: 20.0)
        statusMessage = "Đang tự động nhập ở lượt \(cursorIndex + 1)/\(queue.count)..."
        refreshUI()
        fireNextEntry(fromAutoLoop: true)
    }

    private func stopAutoFire(clearResume: Bool = true) {
        isAutoFiring = false
        autoFireWorkItem?.cancel()
        autoFireWorkItem = nil
        if clearResume {
            store.setAutoFireResumeActive(false)
        }
    }

    private func scheduleNextAutoFire(delaySec: TimeInterval) {
        autoFireWorkItem?.cancel()
        let work = DispatchWorkItem { [weak self] in
            guard let self = self, self.isAutoFiring else { return }
            self.fireNextEntry(fromAutoLoop: true)
        }
        autoFireWorkItem = work
        DispatchQueue.main.asyncAfter(deadline: .now() + delaySec, execute: work)
    }

    private func fireNextEntry(fromAutoLoop: Bool) {
        guard !queue.isEmpty else {
            stopAutoFire(clearResume: true)
            refreshUI()
            return
        }
        if cursorIndex >= queue.count {
            stopAutoFire(clearResume: true)
            statusMessage = "✓ Đã nhập xong toàn bộ \(queue.count)/\(queue.count) mã"
            refreshUI()
            return
        }

        let entry = queue[cursorIndex]
        textDocumentProxy.insertText(entry.code)

        cursorIndex += 1
        store.setCursor(cursorIndex)

        let mode = store.getSubmitMode()
        let isFinished = cursorIndex >= queue.count
        let submitDelay: TimeInterval = (mode != .none) ? 0.04 : 0.0

        if mode != .none {
            DispatchQueue.main.asyncAfter(deadline: .now() + submitDelay) { [weak self] in
                self?.dispatchSubmit(mode: mode)
            }
        }

        if isFinished {
            stopAutoFire(clearResume: true)
            pushProgressToCloud(status: "completed", lastCode: entry.code)
            statusMessage = "✓ Đã nhập xong toàn bộ \(queue.count)/\(queue.count) mã"
            refreshUI()
            return
        }

        if !fromAutoLoop {
            pushProgressToCloud(status: "paused", lastCode: entry.code)
        } else if cursorIndex % 5 == 0 {
            pushProgressToCloud(status: "running", lastCode: entry.code)
        }

        statusMessage = fromAutoLoop
            ? "Đang tự động nhập ở lượt \(cursorIndex)/\(queue.count)..."
            : "Đã nhập +1 mã (\(cursorIndex)/\(queue.count))"
        refreshUI()

        if fromAutoLoop && isAutoFiring {
            store.setAutoFireResumeActive(true, windowSec: 20.0)
            let intervalSec = Double(store.getFireIntervalMs()) / 1000.0
            scheduleNextAutoFire(delaySec: submitDelay + intervalSec)
        }
    }

    private func pushProgressToCloud(status: String, lastCode: String = "") {
        guard hasFullAccess else { return }
        let codeToSend: String
        if !lastCode.isEmpty {
            codeToSend = lastCode
        } else if !queue.isEmpty && cursorIndex < queue.count {
            codeToSend = queue[cursorIndex].code
        } else {
            codeToSend = ""
        }
        FirebaseSyncClient.pushCheckProgress(
            cursorIndex: cursorIndex,
            totalSteps: queue.count,
            status: status,
            lastCode: codeToSend
        )
    }

    private func pullRemoteProgress(silent: Bool) {
        guard hasFullAccess else { return }
        FirebaseSyncClient.fetchCheckProgress { [weak self] remote in
            guard let self = self, let remote = remote else { return }
            guard !self.isAutoFiring, !self.queue.isEmpty else { return }
            if remote.totalSteps > 0 && remote.totalSteps != self.queue.count && remote.cursorIndex > self.queue.count {
                return
            }
            let clamped = min(max(0, remote.cursorIndex), self.queue.count)
            if clamped != self.cursorIndex {
                self.cursorIndex = clamped
                self.store.setCursor(clamped)
                if clamped >= self.queue.count {
                    self.statusMessage = "Đã hoàn tất \(self.queue.count)/\(self.queue.count) (\(remote.updatedByLabel))"
                } else {
                    self.statusMessage = "Tiếp từ lượt \(clamped + 1)/\(self.queue.count) (\(remote.updatedByLabel))"
                }
                self.refreshUI()
            } else if !silent && remote.status == "paused" && self.cursorIndex > 0 {
                self.statusMessage = "Đang tạm dừng lượt \(self.cursorIndex)/\(self.queue.count) (\(remote.updatedByLabel))"
                self.refreshUI()
            }
        }
    }

    private func dispatchSubmit(mode: BarcodeSubmitMode) {
        switch mode {
        case .enter:
            textDocumentProxy.insertText("\n")
        case .tab:
            textDocumentProxy.insertText("\t")
        case .none:
            break
        }
    }

    private func refreshUI() {
        let total = queue.count
        let clamped = min(max(0, cursorIndex), total)
        let isPausedMid = !isAutoFiring && clamped > 0 && clamped < total
        let p = AppleDeckPalette.resolve(isDark: isDarkActive())

        progressLabel.text = "\(clamped)/\(total)"
        if isAutoFiring {
            statusDot.backgroundColor = p.syncGreen
        } else if isPausedMid {
            statusDot.backgroundColor = p.pinAmber
        } else {
            statusDot.backgroundColor = p.onSurfaceVariant
        }

        if total == 0 {
            skuCodeLabel.text = "Chưa có danh sách mã sản phẩm"
            skuSeqLabel.text = ""
            let emptyHint = (!store.hasSharedBridge() && store.getChannelId().isEmpty)
                ? "Bấm 'Chép kênh' trong app rồi bấm 'Đồng bộ' ở trên"
                : "Mở app QRBatch đồng bộ rồi bấm Đồng bộ"
            statusSubLabel.text = statusMessage.isEmpty ? emptyHint : statusMessage
        } else if clamped >= total {
            skuCodeLabel.text = "✓ Hoàn tất \(total)/\(total) mã"
            skuSeqLabel.text = ""
            statusSubLabel.text = statusMessage.isEmpty
                ? "Bấm Tự bắn để chạy lại từ đầu hoặc đặt lại 0"
                : statusMessage
        } else {
            let nextEntry = queue[clamped]
            skuCodeLabel.text = nextEntry.code
            skuSeqLabel.text = nextEntry.totalForProduct > 1
                ? "(\(nextEntry.seq)/\(nextEntry.totalForProduct))"
                : ""
            let fallbackSub = isPausedMid
                ? "Đã tạm dừng ở lượt \(clamped)/\(total)"
                : (nextEntry.name.isEmpty ? "Sẵn sàng nhập mã #\(clamped + 1)/\(total)" : nextEntry.name)
            statusSubLabel.text = statusMessage.isEmpty ? fallbackSub : statusMessage
        }

        let symbolConfig = UIImage.SymbolConfiguration(pointSize: 13, weight: .semibold)
        if isAutoFiring {
            playPauseButton.setImage(UIImage(systemName: "pause.fill", withConfiguration: symbolConfig), for: .normal)
            playPauseButton.setTitle("Tạm dừng", for: .normal)
        } else if isPausedMid {
            playPauseButton.setImage(UIImage(systemName: "play.fill", withConfiguration: symbolConfig), for: .normal)
            playPauseButton.setTitle("Tiếp", for: .normal)
        } else {
            playPauseButton.setImage(UIImage(systemName: "play.fill", withConfiguration: symbolConfig), for: .normal)
            playPauseButton.setTitle("Tự bắn", for: .normal)
        }

        delayValueLabel.text = formattedDelayLabel(store.getFireIntervalMs())
        applyTheme()
    }
}
