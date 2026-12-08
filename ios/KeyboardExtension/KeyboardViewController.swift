import UIKit

final class KeyboardViewController: UIInputViewController {

    private let store = BarcodeSharedStore.shared
    private var queue: [ScanStepEntry] = []
    private var cursorIndex: Int = 0
    private var isAutoFiring: Bool = false
    private var isSyncing: Bool = false
    private var statusMessage: String = ""
    private var autoFireTimer: Timer?

    private let statusDot = UIView()
    private let counterLabel = UILabel()
    private let codePreviewLabel = UILabel()
    private let namePreviewLabel = UILabel()
    private let playPauseButton = UIButton(type: .system)
    private let submitModeButton = UIButton(type: .system)
    private var speedButtons: [(Int, UIButton)] = []
    private var heightConstraint: NSLayoutConstraint?

    override func viewDidLoad() {
        super.viewDidLoad()
        buildScannerDeck()
        reloadFromStore()
        refreshUI()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        reloadFromStore()
        refreshUI()
        if queue.isEmpty && !isSyncing && hasFullAccess && !store.getChannelId().isEmpty {
            triggerKeyboardSync(silent: true)
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        stopAutoFire()
        super.viewWillDisappear(animated)
    }

    deinit {
        stopAutoFire()
    }

    private func buildScannerDeck() {
        view.backgroundColor = hexColor("#0B1120")

        let rootStack = UIStackView()
        rootStack.axis = .vertical
        rootStack.spacing = 8
        rootStack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(rootStack)

        let hc = view.heightAnchor.constraint(equalToConstant: 224)
        hc.priority = UILayoutPriority(999)
        hc.isActive = true
        heightConstraint = hc

        NSLayoutConstraint.activate([
            rootStack.topAnchor.constraint(equalTo: view.topAnchor, constant: 8),
            rootStack.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 10),
            rootStack.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -10),
            rootStack.bottomAnchor.constraint(lessThanOrEqualTo: view.bottomAnchor, constant: -10),
        ])

        // Row 1: Status bar
        let topRow = UIStackView()
        topRow.axis = .horizontal
        topRow.alignment = .center
        topRow.spacing = 6

        statusDot.translatesAutoresizingMaskIntoConstraints = false
        statusDot.layer.cornerRadius = 4
        statusDot.backgroundColor = hexColor("#64748B")
        NSLayoutConstraint.activate([
            statusDot.widthAnchor.constraint(equalToConstant: 8),
            statusDot.heightAnchor.constraint(equalToConstant: 8),
        ])

        counterLabel.font = UIFont.monospacedSystemFont(ofSize: 13, weight: .bold)
        counterLabel.textColor = hexColor("#F8FAFC")
        counterLabel.setContentHuggingPriority(.defaultLow, for: .horizontal)

        let syncBtn = makeSmallChip(title: "↻ Đồng bộ", bg: "#1E293B", fg: "#93C5FD", action: #selector(handleSyncTap))
        let resetBtn = makeSmallChip(title: "↺ 0", bg: "#1E293B", fg: "#CBD5E1", action: #selector(handleResetTap))
        let globeBtn = makeSmallChip(title: "🌐 Phím", bg: "#1E293B", fg: "#F8FAFC", action: #selector(handleSwitchKeyboard))

        topRow.addArrangedSubview(statusDot)
        topRow.addArrangedSubview(counterLabel)
        topRow.addArrangedSubview(syncBtn)
        topRow.addArrangedSubview(resetBtn)
        topRow.addArrangedSubview(globeBtn)
        rootStack.addArrangedSubview(topRow)

        // Row 2: Current SKU preview card
        let previewCard = UIView()
        previewCard.backgroundColor = hexColor("#111827")
        previewCard.layer.cornerRadius = 11
        previewCard.layer.borderWidth = 1
        previewCard.layer.borderColor = hexColor("#2A364F").cgColor

        let previewStack = UIStackView()
        previewStack.axis = .vertical
        previewStack.spacing = 2
        previewStack.translatesAutoresizingMaskIntoConstraints = false
        previewCard.addSubview(previewStack)

        NSLayoutConstraint.activate([
            previewStack.topAnchor.constraint(equalTo: previewCard.topAnchor, constant: 8),
            previewStack.bottomAnchor.constraint(equalTo: previewCard.bottomAnchor, constant: -8),
            previewStack.leadingAnchor.constraint(equalTo: previewCard.leadingAnchor, constant: 12),
            previewStack.trailingAnchor.constraint(equalTo: previewCard.trailingAnchor, constant: -12),
        ])

        codePreviewLabel.font = UIFont.monospacedSystemFont(ofSize: 14, weight: .bold)
        codePreviewLabel.textColor = hexColor("#6EE7B7")
        codePreviewLabel.lineBreakMode = .byTruncatingMiddle

        namePreviewLabel.font = UIFont.systemFont(ofSize: 11.5, weight: .regular)
        namePreviewLabel.textColor = hexColor("#94A3B8")
        namePreviewLabel.lineBreakMode = .byTruncatingTail

        previewStack.addArrangedSubview(codePreviewLabel)
        previewStack.addArrangedSubview(namePreviewLabel)
        rootStack.addArrangedSubview(previewCard)

        // Row 3: Primary transport controls
        let actionRow = UIStackView()
        actionRow.axis = .horizontal
        actionRow.spacing = 6
        actionRow.distribution = .fill

        let prevBtn = makeActionButton(title: "◀", bg: "#1E293B", fg: "#E2E8F0", border: "#334155", action: #selector(handlePrevTap))
        prevBtn.widthAnchor.constraint(equalToConstant: 42).isActive = true

        playPauseButton.setTitle("▶ Tự bắn", for: .normal)
        playPauseButton.titleLabel?.font = UIFont.systemFont(ofSize: 14, weight: .bold)
        playPauseButton.setTitleColor(.white, for: .normal)
        playPauseButton.backgroundColor = hexColor("#2563EB")
        playPauseButton.layer.cornerRadius = 11
        playPauseButton.heightAnchor.constraint(equalToConstant: 46).isActive = true
        playPauseButton.addTarget(self, action: #selector(handleToggleAutoFire), for: .touchUpInside)

        let stepOneBtn = makeActionButton(title: "+1 Mã ↵", bg: "#059669", fg: "#FFFFFF", border: nil, action: #selector(handleStepOneTap))
        stepOneBtn.widthAnchor.constraint(equalToConstant: 96).isActive = true

        let nextBtn = makeActionButton(title: "▶", bg: "#1E293B", fg: "#E2E8F0", border: "#334155", action: #selector(handleNextTap))
        nextBtn.widthAnchor.constraint(equalToConstant: 42).isActive = true

        actionRow.addArrangedSubview(prevBtn)
        actionRow.addArrangedSubview(playPauseButton)
        actionRow.addArrangedSubview(stepOneBtn)
        actionRow.addArrangedSubview(nextBtn)
        rootStack.addArrangedSubview(actionRow)

        // Row 4: Speed presets + Submit Mode + Clear + Manual Enter
        let bottomRow = UIStackView()
        bottomRow.axis = .horizontal
        bottomRow.spacing = 4
        bottomRow.distribution = .fill

        let speedStack = UIStackView()
        speedStack.axis = .horizontal
        speedStack.spacing = 4
        speedStack.distribution = .fillEqually

        let presets: [(Int, String)] = [(300, "0.3s"), (500, "0.5s"), (800, "0.8s"), (1200, "1.2s")]
        speedButtons.removeAll()
        for (ms, label) in presets {
            let btn = UIButton(type: .system)
            btn.setTitle(label, for: .normal)
            btn.titleLabel?.font = UIFont.monospacedSystemFont(ofSize: 11.5, weight: .bold)
            btn.layer.cornerRadius = 8
            btn.layer.borderWidth = 1
            btn.heightAnchor.constraint(equalToConstant: 34).isActive = true
            btn.tag = ms
            btn.addTarget(self, action: #selector(handleSpeedChipTap(_:)), for: .touchUpInside)
            speedButtons.append((ms, btn))
            speedStack.addArrangedSubview(btn)
        }

        submitModeButton.titleLabel?.font = UIFont.systemFont(ofSize: 11, weight: .bold)
        submitModeButton.setTitleColor(hexColor("#93C5FD"), for: .normal)
        submitModeButton.backgroundColor = hexColor("#1E3258")
        submitModeButton.layer.cornerRadius = 8
        submitModeButton.layer.borderWidth = 1
        submitModeButton.layer.borderColor = hexColor("#2563EB").cgColor
        submitModeButton.contentEdgeInsets = UIEdgeInsets(top: 0, left: 8, bottom: 0, right: 8)
        submitModeButton.heightAnchor.constraint(equalToConstant: 34).isActive = true
        submitModeButton.addTarget(self, action: #selector(handleSubmitModeTap), for: .touchUpInside)

        let clearBtn = makeIconButton(title: "⌫", bg: "#3B1518", fg: "#FCA5A5", border: "#7F1D1D", action: #selector(handleClearTap))
        let enterBtn = makeIconButton(title: "↵", bg: "#334155", fg: "#F8FAFC", border: nil, action: #selector(handleManualEnterTap))

        bottomRow.addArrangedSubview(speedStack)
        bottomRow.addArrangedSubview(submitModeButton)
        bottomRow.addArrangedSubview(clearBtn)
        bottomRow.addArrangedSubview(enterBtn)
        rootStack.addArrangedSubview(bottomRow)
    }

    private func reloadFromStore() {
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
            statusMessage = "Cần bật 'Cho phép truy cập đầy đủ' trong Cài đặt → Bàn phím → QRBatch"
            refreshUI()
            return
        }

        // Fallback for free sideloads without App Group: pick up channel ID from clipboard if needed
        if store.getChannelId().isEmpty, let clip = UIPasteboard.general.string,
           let extracted = store.extractChannelId(from: clip) {
            store.saveChannelId(extracted)
        }

        let channel = store.getChannelId()
        if channel.isEmpty {
            statusMessage = "Sao chép mã kênh (qrb_...) từ QRBatch rồi bấm ↻ Đồng bộ"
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
            self.statusMessage = res.success
                ? "Đã tải \(res.queueCount) mã bắn (\(res.productCount) SP)"
                : res.message
            self.refreshUI()
        }
    }

    @objc private func handleResetTap() {
        stopAutoFire()
        cursorIndex = 0
        store.setCursor(0)
        statusMessage = "Đã đặt lại về mã đầu tiên"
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
        statusMessage = ""
        refreshUI()
    }

    @objc private func handleNextTap() {
        stopAutoFire()
        guard !queue.isEmpty else { return }
        cursorIndex = min(queue.count, cursorIndex + 1)
        store.setCursor(cursorIndex)
        statusMessage = ""
        refreshUI()
    }

    @objc private func handleToggleAutoFire() {
        if isAutoFiring {
            stopAutoFire()
            statusMessage = "Đã tạm dừng ở lượt \(cursorIndex)/\(queue.count)"
            refreshUI()
        } else {
            startAutoFire()
        }
    }

    @objc private func handleStepOneTap() {
        stopAutoFire()
        reloadFromStore()
        guard !queue.isEmpty else {
            statusMessage = "Chưa có mã sản phẩm — bấm ↻ Đồng bộ"
            refreshUI()
            return
        }
        if cursorIndex >= queue.count {
            cursorIndex = 0
        }
        fireNextEntry(fromAutoLoop: false)
    }

    @objc private func handleSpeedChipTap(_ sender: UIButton) {
        store.setFireIntervalMs(sender.tag)
        refreshSpeedButtons()
    }

    @objc private func handleSubmitModeTap() {
        let next = store.cycleSubmitMode()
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
    }

    @objc private func handleManualEnterTap() {
        dispatchSubmit(mode: store.getSubmitMode())
    }

    private func startAutoFire() {
        reloadFromStore()
        guard !queue.isEmpty else {
            statusMessage = "Chưa có mã sản phẩm — bấm ↻ Đồng bộ"
            refreshUI()
            return
        }
        if cursorIndex >= queue.count {
            cursorIndex = 0
            store.setCursor(0)
        }
        isAutoFiring = true
        statusMessage = "Đang tự bắn chuẩn 100% + Enter..."
        refreshUI()
        fireNextEntry(fromAutoLoop: true)
    }

    private func stopAutoFire() {
        isAutoFiring = false
        autoFireTimer?.invalidate()
        autoFireTimer = nil
    }

    private func fireNextEntry(fromAutoLoop: Bool) {
        guard !queue.isEmpty else {
            stopAutoFire()
            refreshUI()
            return
        }
        if cursorIndex >= queue.count {
            stopAutoFire()
            statusMessage = "✓ Đã bắn xong toàn bộ \(queue.count)/\(queue.count) mã!"
            refreshUI()
            return
        }

        let entry = queue[cursorIndex]
        textDocumentProxy.insertText(entry.code)

        let mode = store.getSubmitMode()
        if mode != .none {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.04) { [weak self] in
                self?.dispatchSubmit(mode: mode)
            }
        }

        cursorIndex += 1
        store.setCursor(cursorIndex)

        if cursorIndex >= queue.count {
            stopAutoFire()
            statusMessage = "✓ Đã bắn xong toàn bộ \(queue.count)/\(queue.count) mã!"
            refreshUI()
            return
        }

        statusMessage = "Đã bắn: \(entry.code) (\(cursorIndex)/\(queue.count))"
        refreshUI()

        if fromAutoLoop && isAutoFiring {
            let intervalSec = Double(store.getFireIntervalMs()) / 1000.0
            autoFireTimer?.invalidate()
            autoFireTimer = Timer.scheduledTimer(withTimeInterval: intervalSec, repeats: false) { [weak self] _ in
                guard let self = self, self.isAutoFiring else { return }
                self.fireNextEntry(fromAutoLoop: true)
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

        counterLabel.text = "\(clamped)/\(total)"
        if isAutoFiring {
            statusDot.backgroundColor = hexColor("#10B981")
        } else if isPausedMid {
            statusDot.backgroundColor = hexColor("#F59E0B")
        } else {
            statusDot.backgroundColor = hexColor("#64748B")
        }

        if total == 0 {
            codePreviewLabel.text = "Chưa có danh sách mã sản phẩm"
            codePreviewLabel.textColor = hexColor("#94A3B8")
            namePreviewLabel.text = statusMessage.isEmpty
                ? "Mở app QRBatch đồng bộ rồi bấm ↻ Đồng bộ"
                : statusMessage
        } else if clamped >= total {
            codePreviewLabel.text = "✓ Hoàn tất \(total)/\(total) mã"
            codePreviewLabel.textColor = hexColor("#6EE7B7")
            namePreviewLabel.text = statusMessage.isEmpty
                ? "Bấm ▶ Tự bắn để chạy lại từ đầu hoặc ↺ 0"
                : statusMessage
        } else {
            let nextEntry = queue[clamped]
            let seqSuffix = nextEntry.totalForProduct > 1 ? " (\(nextEntry.seq)/\(nextEntry.totalForProduct))" : ""
            codePreviewLabel.text = "\(nextEntry.code)\(seqSuffix)"
            codePreviewLabel.textColor = hexColor("#6EE7B7")
            let fallbackSub = nextEntry.name.isEmpty
                ? "Sẵn sàng bắn mã #\(clamped + 1)/\(total)"
                : nextEntry.name
            namePreviewLabel.text = statusMessage.isEmpty ? fallbackSub : statusMessage
        }

        if isAutoFiring {
            playPauseButton.setTitle("❚❚ Dừng", for: .normal)
            playPauseButton.backgroundColor = hexColor("#D97706")
        } else if isPausedMid {
            playPauseButton.setTitle("▶ Tiếp", for: .normal)
            playPauseButton.backgroundColor = hexColor("#2563EB")
        } else {
            playPauseButton.setTitle("▶ Tự bắn", for: .normal)
            playPauseButton.backgroundColor = hexColor("#2563EB")
        }

        submitModeButton.setTitle(store.getSubmitMode().shortLabel, for: .normal)
        refreshSpeedButtons()
    }

    private func refreshSpeedButtons() {
        let activeMs = store.getFireIntervalMs()
        for (ms, btn) in speedButtons {
            let selected = (ms == activeMs)
            btn.backgroundColor = hexColor(selected ? "#2563EB" : "#1E293B")
            btn.layer.borderColor = hexColor(selected ? "#60A5FA" : "#334155").cgColor
            btn.setTitleColor(hexColor(selected ? "#FFFFFF" : "#CBD5E1"), for: .normal)
        }
    }

    private func makeSmallChip(title: String, bg: String, fg: String, action: Selector) -> UIButton {
        let btn = UIButton(type: .system)
        btn.setTitle(title, for: .normal)
        btn.titleLabel?.font = UIFont.systemFont(ofSize: 11.5, weight: .bold)
        btn.setTitleColor(hexColor(fg), for: .normal)
        btn.backgroundColor = hexColor(bg)
        btn.layer.cornerRadius = 8
        btn.layer.borderWidth = 1
        btn.layer.borderColor = hexColor("#334155").cgColor
        btn.contentEdgeInsets = UIEdgeInsets(top: 5, left: 8, bottom: 5, right: 8)
        btn.addTarget(self, action: action, for: .touchUpInside)
        return btn
    }

    private func makeActionButton(title: String, bg: String, fg: String, border: String?, action: Selector) -> UIButton {
        let btn = UIButton(type: .system)
        btn.setTitle(title, for: .normal)
        btn.titleLabel?.font = UIFont.systemFont(ofSize: 13.5, weight: .bold)
        btn.setTitleColor(hexColor(fg), for: .normal)
        btn.backgroundColor = hexColor(bg)
        btn.layer.cornerRadius = 11
        if let border = border {
            btn.layer.borderWidth = 1
            btn.layer.borderColor = hexColor(border).cgColor
        }
        btn.heightAnchor.constraint(equalToConstant: 46).isActive = true
        btn.addTarget(self, action: action, for: .touchUpInside)
        return btn
    }

    private func makeIconButton(title: String, bg: String, fg: String, border: String?, action: Selector) -> UIButton {
        let btn = UIButton(type: .system)
        btn.setTitle(title, for: .normal)
        btn.titleLabel?.font = UIFont.systemFont(ofSize: 14, weight: .bold)
        btn.setTitleColor(hexColor(fg), for: .normal)
        btn.backgroundColor = hexColor(bg)
        btn.layer.cornerRadius = 8
        if let border = border {
            btn.layer.borderWidth = 1
            btn.layer.borderColor = hexColor(border).cgColor
        }
        btn.widthAnchor.constraint(equalToConstant: 36).isActive = true
        btn.heightAnchor.constraint(equalToConstant: 34).isActive = true
        btn.addTarget(self, action: action, for: .touchUpInside)
        return btn
    }

    private func hexColor(_ hex: String) -> UIColor {
        let clean = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var rgb: UInt64 = 0
        Scanner(string: clean).scanHexInt64(&rgb)
        let r = CGFloat((rgb & 0xFF0000) >> 16) / 255.0
        let g = CGFloat((rgb & 0x00FF00) >> 8) / 255.0
        let b = CGFloat(rgb & 0x0000FF) / 255.0
        return UIColor(red: r, green: g, blue: b, alpha: 1.0)
    }
}
