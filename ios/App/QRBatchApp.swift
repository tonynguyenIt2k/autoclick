import AVFoundation
import CoreImage
import SwiftUI
import UIKit

@main
struct QRBatchKeyboardApp: App {
    @StateObject private var model = AppViewModel()

    var body: some Scene {
        WindowGroup {
            RootContainerView(model: model)
                .preferredColorScheme(model.preferredColorScheme)
                .onOpenURL { url in
                    model.handleIncomingUrl(url)
                }
        }
    }
}

final class AppViewModel: ObservableObject {
    private let store = BarcodeSharedStore.shared

    @Published var showWelcome: Bool
    @Published var isLoggedIn: Bool
    @Published var accountLabel: String
    @Published var authProviderDisplay: String
    @Published var channelId: String
    @Published var productCount: Int
    @Published var queueCount: Int
    @Published var currentCursorIndex: Int
    @Published var lastSyncLabel: String
    @Published var syncStatusText: String = "Sẵn sàng đồng bộ danh sách từ QRBatch Web"
    @Published var isSyncing: Bool = false
    @Published var themeMode: KeyboardThemeMode
    @Published var fireIntervalMs: Int
    @Published var autoEnterEnabled: Bool

    // Joined shared check session state
    @Published var isInJoinedSession: Bool
    @Published var joinedSessionName: String
    @Published var joinedSessionOwner: String

    // Update checker state
    @Published var checkingUpdate: Bool = false
    @Published var updateInfo: IosReleaseUpdateInfo?
    @Published var showUpdateSheet: Bool = false
    @Published var updateStatusMessage: String?

    // Check Sessions tab state
    @Published var checkSessions: [CheckSessionItem] = []
    @Published var isLoadingSessions: Bool = false
    @Published var sessionsErrorMessage: String? = nil

    // Toast / Alert feedback
    @Published var alertTitle: String = ""
    @Published var alertMessage: String = ""
    @Published var showAlert: Bool = false

    var preferredColorScheme: ColorScheme? {
        switch themeMode {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }

    init() {
        store.pullSharedBridge()
        if !store.getChannelId().isEmpty {
            store.pushSharedBridge()
        }
        let loggedIn = store.isLoggedIn()
        let seenWelcome = store.hasSeenWelcome()
        let qCount = store.loadExpandedQueue().count
        self.isLoggedIn = loggedIn
        self.showWelcome = !seenWelcome && !loggedIn
        self.accountLabel = store.getAccountLabel()
        self.authProviderDisplay = store.getAuthProviderDisplay()
        self.channelId = store.getChannelId()
        self.productCount = store.getProductCount()
        self.queueCount = qCount
        self.currentCursorIndex = min(store.getCursor(), qCount)
        self.lastSyncLabel = store.getLastSyncLabel()
        self.themeMode = store.getThemeMode()
        self.fireIntervalMs = store.getFireIntervalMs()
        self.autoEnterEnabled = store.getSubmitMode().isActive
        self.isInJoinedSession = store.isInJoinedSession()
        self.joinedSessionName = store.getJoinedSessionName()
        self.joinedSessionOwner = store.getJoinedSessionOwner()
    }

    func refreshFromStore() {
        store.pullSharedBridge()
        let qCount = store.loadExpandedQueue().count
        isLoggedIn = store.isLoggedIn()
        accountLabel = store.getAccountLabel()
        authProviderDisplay = store.getAuthProviderDisplay()
        channelId = store.getChannelId()
        productCount = store.getProductCount()
        queueCount = qCount
        currentCursorIndex = min(store.getCursor(), qCount)
        lastSyncLabel = store.getLastSyncLabel()
        themeMode = store.getThemeMode()
        fireIntervalMs = store.getFireIntervalMs()
        autoEnterEnabled = store.getSubmitMode().isActive
        isInJoinedSession = store.isInJoinedSession()
        joinedSessionName = store.getJoinedSessionName()
        joinedSessionOwner = store.getJoinedSessionOwner()
    }

    func setThemeMode(_ mode: KeyboardThemeMode) {
        store.setThemeMode(mode)
        themeMode = mode
    }

    func setFireIntervalMs(_ ms: Int) {
        let clamped = max(150, min(10000, ms))
        store.setFireIntervalMs(clamped)
        fireIntervalMs = clamped
    }

    func setAutoEnterEnabled(_ enabled: Bool) {
        store.setSubmitMode(enabled ? .enter : .none)
        autoEnterEnabled = enabled
    }

    var formattedDelayLabel: String {
        let sec = Double(fireIntervalMs) / 1000.0
        if fireIntervalMs % 100 == 0 {
            return String(format: "%.1fs / mã", sec)
        }
        return String(format: "%.2fs / mã", sec)
    }

    func completeWelcome() {
        store.setHasSeenWelcome(true)
        withAnimation(.easeInOut(duration: 0.2)) {
            showWelcome = false
        }
    }

    func reopenWelcome() {
        withAnimation(.easeInOut(duration: 0.2)) {
            showWelcome = true
        }
    }

    func completeSignIn(
        channelId: String,
        accountLabel: String,
        provider: String,
        githubRepo: String = "",
        ownerSecret: String = ""
    ) {
        store.saveAccount(
            channelId: channelId,
            accountLabel: accountLabel,
            provider: provider,
            githubRepo: githubRepo,
            ownerSecret: ownerSecret
        )
        refreshFromStore()
        showWelcome = false
        syncNow()
        refreshCheckSessions()
    }

    func signOut() {
        store.clearAccount()
        checkSessions = []
        sessionsErrorMessage = nil
        refreshFromStore()
    }

    func refreshCheckSessions() {
        guard isLoggedIn else {
            checkSessions = []
            isLoadingSessions = false
            sessionsErrorMessage = nil
            return
        }
        isLoadingSessions = true
        sessionsErrorMessage = nil
        FirebaseSyncClient.fetchCheckSessions { [weak self] items, err in
            guard let self = self else { return }
            self.isLoadingSessions = false
            if let err = err {
                self.sessionsErrorMessage = err
            } else {
                self.checkSessions = items
            }
        }
    }

    func createCheckSession(
        name: String,
        description: String,
        allowedEmailsRaw: String = "",
        completion: @escaping (Bool, String) -> Void
    ) {
        let total = store.loadExpandedQueue().count
        FirebaseSyncClient.createCheckSession(
            name: name,
            description: description,
            totalSteps: total,
            allowedEmailsRaw: allowedEmailsRaw
        ) { [weak self] ok, msg in
            if ok {
                self?.refreshCheckSessions()
            }
            completion(ok, msg)
        }
    }

    func endCheckSession(_ session: CheckSessionItem) {
        guard !isInJoinedSession else {
            presentAlert(title: "Kết thúc phiên kiểm", message: "Chỉ người mở phiên mới có thể kết thúc phiên kiểm này.")
            return
        }
        let qCount = store.loadExpandedQueue().count
        let cursorNow = store.getCursor()
        let finalDone = max(session.completedSteps, cursorNow)
        let finalTotal = max(session.totalSteps, qCount)
        FirebaseSyncClient.endCheckSession(sessionId: session.id, completedSteps: finalDone, totalSteps: finalTotal) { [weak self] ok, msg in
            guard let self = self else { return }
            if ok {
                self.refreshCheckSessions()
            } else {
                self.presentAlert(title: "Kết thúc phiên kiểm", message: msg)
            }
        }
    }

    func syncNow() {
        let ch = store.getChannelId()
        guard store.isValidChannelId(ch) else {
            syncStatusText = "Chưa có mã kênh đồng bộ hợp lệ."
            return
        }
        isSyncing = true
        syncStatusText = "Đang đồng bộ danh sách mã từ Firebase..."
        FirebaseSyncClient.fetchLatest(channelId: ch) { [weak self] res in
            guard let self = self else { return }
            if res.success {
                FirebaseSyncClient.fetchCheckProgress { [weak self] remote in
                    guard let self = self else { return }
                    let qCount = self.store.loadExpandedQueue().count
                    if let remote = remote, qCount > 0 {
                        let clamped = max(0, min(qCount, remote.cursorIndex))
                        self.store.setCursor(clamped)
                    }
                    self.isSyncing = false
                    self.refreshFromStore()
                    self.syncStatusText = res.message
                }
            } else {
                self.isSyncing = false
                self.refreshFromStore()
                self.syncStatusText = res.message
            }
        }
    }

    func joinCheckSession(_ payload: SessionJoinPayload) {
        let myLabelRaw = store.getAccountLabel().trimmingCharacters(in: .whitespacesAndNewlines)
        let myLabel = myLabelRaw.isEmpty ? "iPhone" : myLabelRaw
        store.enterJoinedSession(payload)
        refreshFromStore()
        showWelcome = false
        isSyncing = true
        syncStatusText = "Đang tải phiên kiểm \(payload.sessionName)..."
        if store.isValidCheckSessionId(payload.sessionId) {
            FirebaseSyncClient.appendMemberToSpecificSession(sessionId: payload.sessionId, memberLabel: myLabel)
        }

        FirebaseSyncClient.fetchLatest(channelId: payload.channelId) { [weak self] res in
            guard let self = self else { return }
            if res.success {
                FirebaseSyncClient.fetchCheckProgress { [weak self] remote in
                    guard let self = self else { return }
                    let qCount = self.store.loadExpandedQueue().count
                    if let remote = remote, qCount > 0 {
                        let clamped = max(0, min(qCount, remote.cursorIndex))
                        self.store.setCursor(clamped)
                    }
                    self.isSyncing = false
                    self.refreshFromStore()
                    self.refreshCheckSessions()
                    let progressPart = qCount > 0 ? "\nTiến độ đồng bộ: \(self.currentCursorIndex)/\(qCount) lượt." : ""
                    let ownerPart = payload.ownerName.isEmpty ? "" : "\nChủ phiên: \(payload.ownerName)"
                    self.syncStatusText = "Đã tham gia phiên: \(payload.sessionName)"
                    self.presentAlert(
                        title: "Đã tham gia phiên kiểm",
                        message: "Phiên: \(payload.sessionName)\(ownerPart)\(progressPart)\nMở bàn phím QRBatch và bấm Tự bắn để tiếp tục ngay."
                    )
                }
            } else {
                self.isSyncing = false
                self.refreshFromStore()
                self.syncStatusText = res.message
                self.presentAlert(title: "Không thể tải phiên kiểm", message: res.message)
            }
        }
    }

    func leaveJoinedSession() {
        let stayedLoggedIn = store.leaveJoinedSession()
        refreshFromStore()
        refreshCheckSessions()
        if stayedLoggedIn {
            syncStatusText = "Đã quay về tài khoản cá nhân."
            syncNow()
        } else {
            syncStatusText = "Đã rời phiên kiểm."
        }
    }

    func launchGoogleSignIn(onError: ((String) -> Void)? = nil) {
        GoogleWebAuthManager.shared.startGoogleSignIn { [weak self] result in
            guard let self = self else { return }
            switch result {
            case .success(let payload):
                self.completeSignIn(
                    channelId: payload.channelId,
                    accountLabel: payload.accountLabel.isEmpty ? "Tài khoản Google" : payload.accountLabel,
                    provider: "google",
                    githubRepo: payload.githubRepo,
                    ownerSecret: payload.ownerSecret
                )
            case .failure(let err):
                let msg = err.localizedDescription
                if let onError = onError {
                    onError(msg)
                } else if !msg.contains("Đã hủy") {
                    self.presentAlert(title: "Đăng nhập Google", message: msg)
                }
            }
        }
    }

    func handleIncomingUrl(_ url: URL) {
        let raw = url.absoluteString
        if let joinPayload = store.parseSessionJoinPayload(from: raw) {
            joinCheckSession(joinPayload)
            return
        }
        if let payload = store.parseQrPayload(from: raw) {
            completeSignIn(
                channelId: payload.channelId,
                accountLabel: payload.accountLabel,
                provider: payload.provider,
                githubRepo: payload.githubRepo,
                ownerSecret: payload.ownerSecret
            )
            return
        }
        if let webSessionId = store.parseWebLoginSessionId(from: raw) {
            approveWebQrLogin(sessionId: webSessionId)
        }
    }

    func handleScannedQr(_ raw: String) -> String? {
        if let joinPayload = store.parseSessionJoinPayload(from: raw) {
            joinCheckSession(joinPayload)
            return nil
        }

        if let webSessionId = store.parseWebLoginSessionId(from: raw) {
            if !isLoggedIn {
                return "Vui lòng đăng nhập trên iPhone trước khi quét QR phê duyệt cho Web."
            }
            approveWebQrLogin(sessionId: webSessionId)
            return nil
        }

        if let payload = store.parseQrPayload(from: raw) {
            completeSignIn(
                channelId: payload.channelId,
                accountLabel: payload.accountLabel,
                provider: payload.provider,
                githubRepo: payload.githubRepo,
                ownerSecret: payload.ownerSecret
            )
            return nil
        }
        return "Mã QR không phải mã tham gia phiên kiểm, mã ghép nối kênh hoặc mã đăng nhập Web hợp lệ."
    }

    func approveWebQrLogin(sessionId: String) {
        FirebaseSyncClient.approveWebQrLogin(
            sessionId: sessionId,
            accountLabel: store.getAccountLabel(),
            apkRepo: store.getGithubRepo()
        ) { [weak self] ok, msg in
            self?.presentAlert(
                title: ok ? "Phê duyệt Web thành công" : "Không thể phê duyệt Web",
                message: msg
            )
        }
    }

    func checkForUpdates(manual: Bool) {
        if checkingUpdate { return }
        checkingUpdate = true
        updateStatusMessage = nil

        IosAppUpdater.checkForUpdate { [weak self] result in
            guard let self = self else { return }
            self.checkingUpdate = false
            switch result {
            case .success(let info):
                self.updateInfo = info
                if info.isNewer {
                    self.updateStatusMessage = "Đã có phiên bản mới \(info.tagName)"
                    if manual {
                        self.showUpdateSheet = true
                    }
                } else {
                    self.updateStatusMessage = "Bạn đang dùng bản mới nhất (v\(BarcodeSharedStore.currentVersionName))"
                    if manual {
                        self.presentAlert(
                            title: "Đã là bản mới nhất",
                            message: "QRBatch iOS v\(BarcodeSharedStore.currentVersionName) hiện đã là phiên bản mới nhất trên GitHub."
                        )
                    }
                }
            case .failure(let err):
                self.updateStatusMessage = err.localizedDescription
                if manual {
                    self.presentAlert(title: "Kiểm tra cập nhật", message: err.localizedDescription)
                }
            }
        }
    }

    func presentAlert(title: String, message: String) {
        alertTitle = title
        alertMessage = message
        showAlert = true
    }
}

struct RootContainerView: View {
    @ObservedObject var model: AppViewModel
    @State private var selectedTab: Int = 0

    var body: some View {
        ZStack {
            if model.showWelcome {
                WelcomeSlidesView(model: model)
                    .transition(.opacity)
            } else if !model.isLoggedIn {
                AuthGateView(model: model)
                    .transition(.opacity)
            } else {
                TabView(selection: $selectedTab) {
                    DashboardTabView(model: model)
                        .tabItem {
                            Label("Điều khiển", systemImage: "keyboard")
                        }
                        .tag(0)

                    SessionsTabView(model: model)
                        .tabItem {
                            Label("Phiên kiểm", systemImage: "list.bullet.rectangle")
                        }
                        .tag(1)

                    AccountQrTabView(model: model)
                        .tabItem {
                            Label("Tài khoản & QR", systemImage: "person.crop.circle")
                        }
                        .tag(2)
                }
                .accentColor(Color(red: 0.114, green: 0.306, blue: 0.847))
                .onChange(of: selectedTab) { newTab in
                    if newTab == 1 {
                        model.refreshCheckSessions()
                    }
                }
            }
        }
        .onAppear {
            model.checkForUpdates(manual: false)
            if model.isLoggedIn && model.queueCount == 0 {
                model.syncNow()
            }
            if model.isLoggedIn {
                model.refreshCheckSessions()
            }
        }
        .sheet(isPresented: $model.showUpdateSheet) {
            if let info = model.updateInfo {
                UpdateSheetView(info: info, onDismiss: { model.showUpdateSheet = false })
            }
        }
        .alert(model.alertTitle, isPresented: $model.showAlert) {
            Button("Đóng", role: .cancel) {}
        } message: {
            Text(model.alertMessage)
        }
    }
}

// MARK: - 1. Welcome / Onboarding Slides (Matching Android 3-step intro)
struct WelcomeSlidesView: View {
    @ObservedObject var model: AppViewModel
    @State private var currentSlide: Int = 0

    private let slides: [(step: String, icon: String, title: String, desc: String)] = [
        (
            "01 / 03",
            "qrcode",
            "Chào mừng đến với\nQRBatch iOS",
            "Bàn phím bắn mã vạch chuẩn 100% kèm Enter, đồng bộ trực tiếp danh sách sản phẩm và số lượng từ QRBatch Web."
        ),
        (
            "02 / 03",
            "qrcode.viewfinder",
            "Đăng nhập linh hoạt &\nQuét QR phê duyệt Web",
            "Đăng nhập nhanh bằng Google, Email/Mật khẩu hoặc quét mã QR. Bạn còn có thể dùng iPhone quét QR để đăng nhập Web trên máy tính tức thì."
        ),
        (
            "03 / 03",
            "arrow.down.circle",
            "Bàn phím Apple Style &\nCập nhật bản mới",
            "Hỗ trợ chế độ Sáng / Tối theo hệ thống, tùy chỉnh tốc độ 0.15s–5.0s và tự kiểm tra bản cập nhật .IPA mới ngay trong ứng dụng."
        ),
    ]

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Text(slides[currentSlide].step)
                    .font(.system(.caption, design: .monospaced).bold())
                    .foregroundColor(Color(red: 0.114, green: 0.306, blue: 0.847))
                Spacer()
                Button("Bỏ qua") {
                    model.completeWelcome()
                }
                .font(.subheadline.weight(.semibold))
                .foregroundColor(.secondary)
            }
            .padding(.horizontal, 22)
            .padding(.top, 16)

            TabView(selection: $currentSlide) {
                ForEach(0..<slides.count, id: \.self) { idx in
                    VStack(spacing: 18) {
                        Spacer()
                        ZStack {
                            RoundedRectangle(cornerRadius: 24, style: .continuous)
                                .fill(
                                    LinearGradient(
                                        colors: [
                                            Color(red: 0.145, green: 0.388, blue: 0.922),
                                            Color(red: 0.114, green: 0.306, blue: 0.847),
                                        ],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                                .frame(width: 84, height: 84)
                                .shadow(color: Color.blue.opacity(0.28), radius: 14, y: 6)

                            Image(systemName: slides[idx].icon)
                                .font(.system(size: 38, weight: .bold))
                                .foregroundColor(.white)
                        }
                        .padding(.bottom, 8)

                        Text(slides[idx].title)
                            .font(.system(size: 24, weight: .bold))
                            .multilineTextAlignment(.center)

                        Text(slides[idx].desc)
                            .font(.subheadline)
                            .foregroundColor(.secondary)
                            .multilineTextAlignment(.center)
                            .lineSpacing(4)
                            .padding(.horizontal, 16)

                        Spacer()
                    }
                    .padding(.horizontal, 12)
                    .tag(idx)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))

            // Custom Cobalt Progress Dots
            HStack(spacing: 8) {
                ForEach(0..<slides.count, id: \.self) { idx in
                    Capsule()
                        .fill(idx == currentSlide ? Color(red: 0.114, green: 0.306, blue: 0.847) : Color.secondary.opacity(0.3))
                        .frame(width: idx == currentSlide ? 26 : 8, height: 8)
                        .animation(.easeInOut(duration: 0.2), value: currentSlide)
                }
            }
            .padding(.bottom, 22)

            Button {
                if currentSlide < slides.count - 1 {
                    withAnimation { currentSlide += 1 }
                } else {
                    model.completeWelcome()
                }
            } label: {
                Text(currentSlide < slides.count - 1 ? "Tiếp theo →" : "Bắt đầu ngay")
                    .font(.headline)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                    .foregroundColor(.white)
                    .cornerRadius(14)
            }
            .padding(.horizontal, 22)
            .padding(.bottom, 26)
        }
        .background(Color(UIColor.systemBackground).ignoresSafeArea())
    }
}

// MARK: - 2. Auth Gate (Google + Email/Password + QR Pairing + Manual Channel)
struct AuthGateView: View {
    @ObservedObject var model: AppViewModel

    @State private var isSignUp: Bool = false
    @State private var email: String = ""
    @State private var password: String = ""
    @State private var showPassword: Bool = false
    @State private var isSubmitting: Bool = false
    @State private var errorMessage: String?

    @State private var showScanner: Bool = false
    @State private var showManualChannel: Bool = false
    @State private var manualChannelInput: String = BarcodeSharedStore.shared.getChannelId()

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(spacing: 18) {
                    // Header Brand
                    VStack(spacing: 10) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .fill(
                                    LinearGradient(
                                        colors: [Color(red: 0.145, green: 0.388, blue: 0.922), Color(red: 0.114, green: 0.306, blue: 0.847)],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                                .frame(width: 60, height: 60)
                            Image(systemName: "qrcode")
                                .font(.system(size: 30, weight: .bold))
                                .foregroundColor(.white)
                        }

                        Text("QRBatch Scanner")
                            .font(.title2.bold())

                        Text("Đăng nhập để đồng bộ danh sách mã vạch và bàn phím bắn mã giữa Web và iPhone.")
                            .font(.footnote)
                            .foregroundColor(.secondary)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 12)
                    }
                    .padding(.top, 10)

                    // Email & Password Card
                    VStack(spacing: 12) {
                        Picker("", selection: $isSignUp) {
                            Text("Đăng nhập").tag(false)
                            Text("Đăng ký").tag(true)
                        }
                        .pickerStyle(.segmented)

                        TextField("Email tài khoản", text: $email)
                            .keyboardType(.emailAddress)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled(true)
                            .padding(12)
                            .background(Color(UIColor.systemBackground))
                            .cornerRadius(10)

                        HStack {
                            if showPassword {
                                TextField("Mật khẩu (tối thiểu 6 ký tự)", text: $password)
                                    .textInputAutocapitalization(.never)
                                    .autocorrectionDisabled(true)
                            } else {
                                SecureField("Mật khẩu (tối thiểu 6 ký tự)", text: $password)
                            }
                            Button {
                                showPassword.toggle()
                            } label: {
                                Image(systemName: showPassword ? "eye.slash" : "eye")
                                    .foregroundColor(.secondary)
                            }
                        }
                        .padding(12)
                        .background(Color(UIColor.systemBackground))
                        .cornerRadius(10)

                        if let err = errorMessage {
                            Text(err)
                                .font(.caption)
                                .foregroundColor(.red)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }

                        Button {
                            submitEmailAuth()
                        } label: {
                            HStack {
                                if isSubmitting {
                                    ProgressView().tint(.white)
                                }
                                Text(isSignUp ? "Tạo tài khoản mới" : "Đăng nhập bằng Email")
                                    .fontWeight(.semibold)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 13)
                            .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                            .foregroundColor(.white)
                            .cornerRadius(12)
                        }
                        .disabled(isSubmitting)
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(16)

                    // Divider
                    HStack {
                        Rectangle().fill(Color.secondary.opacity(0.25)).frame(height: 1)
                        Text("hoặc kết nối nhanh")
                            .font(.caption)
                            .foregroundColor(.secondary)
                        Rectangle().fill(Color.secondary.opacity(0.25)).frame(height: 1)
                    }

                    // Google + QR Quick Sign-In
                    VStack(spacing: 10) {
                        Button {
                            errorMessage = nil
                            model.launchGoogleSignIn { err in
                                errorMessage = err
                            }
                        } label: {
                            HStack(spacing: 10) {
                                Image(systemName: "g.circle.fill")
                                    .font(.system(size: 20))
                                    .foregroundColor(Color(red: 0.114, green: 0.306, blue: 0.847))
                                Text("Tiếp tục với Google")
                                    .font(.subheadline.bold())
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 13)
                            .background(Color(UIColor.secondarySystemBackground))
                            .foregroundColor(.primary)
                            .cornerRadius(12)
                            .overlay(
                                RoundedRectangle(cornerRadius: 12)
                                    .stroke(Color.secondary.opacity(0.25), lineWidth: 1)
                            )
                        }

                        Button {
                            errorMessage = nil
                            showScanner = true
                        } label: {
                            HStack(spacing: 8) {
                                Image(systemName: "qrcode.viewfinder")
                                    .font(.system(size: 18, weight: .semibold))
                                Text("Quét QR tham gia phiên kiểm / ghép nối")
                                    .font(.subheadline.bold())
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 13)
                            .background(Color(red: 0.063, green: 0.725, blue: 0.506).opacity(0.16))
                            .foregroundColor(Color(red: 0.02, green: 0.47, blue: 0.34))
                            .cornerRadius(12)
                        }
                    }

                    // Collapsible Manual Channel Input
                    VStack(spacing: 10) {
                        Button {
                            withAnimation { showManualChannel.toggle() }
                        } label: {
                            HStack {
                                Text("Nhập mã kênh đồng bộ thủ công (qrb_...)")
                                    .font(.caption.weight(.semibold))
                                Image(systemName: showManualChannel ? "chevron.up" : "chevron.down")
                                    .font(.caption2)
                            }
                            .foregroundColor(.secondary)
                        }

                        if showManualChannel {
                            HStack(spacing: 8) {
                                TextField("Dán mã kênh qrb_...", text: $manualChannelInput)
                                    .font(.system(.footnote, design: .monospaced))
                                    .textInputAutocapitalization(.never)
                                    .autocorrectionDisabled(true)
                                    .padding(10)
                                    .background(Color(UIColor.secondarySystemBackground))
                                    .cornerRadius(10)

                                Button("Vào") {
                                    if let ch = BarcodeSharedStore.shared.extractChannelId(from: manualChannelInput) {
                                        model.completeSignIn(channelId: ch, accountLabel: "", provider: "qr")
                                    } else {
                                        errorMessage = "Mã kênh không hợp lệ (cần dạng qrb_...)."
                                    }
                                }
                                .font(.footnote.bold())
                                .padding(.horizontal, 16)
                                .padding(.vertical, 10)
                                .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                                .foregroundColor(.white)
                                .cornerRadius(10)
                            }
                        }
                    }

                    Button("Xem lại giới thiệu ứng dụng") {
                        model.reopenWelcome()
                    }
                    .font(.caption)
                    .foregroundColor(.secondary)
                    .padding(.top, 4)
                }
                .padding(18)
            }
            .navigationBarHidden(true)
            .sheet(isPresented: $showScanner) {
                QrCameraScannerSheet { scanned in
                    showScanner = false
                    if let err = model.handleScannedQr(scanned) {
                        errorMessage = err
                    }
                }
            }
        }
        .navigationViewStyle(.stack)
    }

    private func submitEmailAuth() {
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard cleanEmail.contains("@"), cleanEmail.contains(".") else {
            errorMessage = "Vui lòng nhập địa chỉ email hợp lệ."
            return
        }
        guard password.count >= 6 else {
            errorMessage = "Mật khẩu cần tối thiểu 6 ký tự."
            return
        }

        errorMessage = nil
        isSubmitting = true
        FirebaseSyncClient.authenticateWithEmailPassword(
            email: cleanEmail,
            password: password,
            isSignUp: isSignUp
        ) { res in
            isSubmitting = false
            if res.success {
                model.completeSignIn(
                    channelId: res.channelId,
                    accountLabel: res.email,
                    provider: "password",
                    githubRepo: res.apkRepo,
                    ownerSecret: res.ownerSecret
                )
            } else {
                errorMessage = res.message
            }
        }
    }
}

// MARK: - 3. Tab 1: Dashboard (Status, Sync, Keyboard Guide, Live Test)
struct DashboardTabView: View {
    private struct IosDelayPreset: Identifiable {
        let ms: Int
        let label: String
        var id: Int { ms }
    }

    private static let delayPresets: [IosDelayPreset] = [
        IosDelayPreset(ms: 150, label: "0.15s"),
        IosDelayPreset(ms: 250, label: "0.25s"),
        IosDelayPreset(ms: 400, label: "0.4s"),
        IosDelayPreset(ms: 600, label: "0.6s"),
        IosDelayPreset(ms: 1000, label: "1.0s"),
        IosDelayPreset(ms: 1500, label: "1.5s"),
        IosDelayPreset(ms: 2000, label: "2.0s"),
        IosDelayPreset(ms: 3000, label: "3.0s"),
        IosDelayPreset(ms: 5000, label: "5.0s"),
    ]

    @ObservedObject var model: AppViewModel
    @State private var copiedNotice: Bool = false
    @State private var showScanner: Bool = false
    @State private var testInput: String = ""
    @State private var testLogs: [String] = []
    @FocusState private var isTestInputFocused: Bool

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    // Active Joined Check Session Banner
                    if model.isInJoinedSession {
                        HStack(spacing: 12) {
                            Image(systemName: "person.2.fill")
                                .font(.title3)
                                .foregroundColor(Color(red: 0.02, green: 0.47, blue: 0.34))
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Phiên chung: \(model.joinedSessionName)")
                                    .font(.subheadline.bold())
                                    .foregroundColor(Color(red: 0.02, green: 0.47, blue: 0.34))
                                    .lineLimit(1)
                                Text((model.joinedSessionOwner.isEmpty ? "Đang đồng bộ trực tiếp" : "Chủ phiên: \(model.joinedSessionOwner)") + " · Tiến độ \(model.currentCursorIndex)/\(model.queueCount)")
                                    .font(.caption)
                                    .foregroundColor(Color(red: 0.02, green: 0.47, blue: 0.34).opacity(0.88))
                                    .lineLimit(2)
                            }
                            Spacer()
                            Button("Rời phiên") {
                                model.leaveJoinedSession()
                            }
                            .font(.caption.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 7)
                            .background(Color(UIColor.systemBackground))
                            .foregroundColor(.red)
                            .cornerRadius(8)
                        }
                        .padding(14)
                        .background(Color(red: 0.063, green: 0.725, blue: 0.506).opacity(0.16))
                        .overlay(
                            RoundedRectangle(cornerRadius: 14)
                                .stroke(Color(red: 0.063, green: 0.725, blue: 0.506).opacity(0.45), lineWidth: 1)
                        )
                        .cornerRadius(14)
                    }

                    // Auto Update Banner (appears when a newer .IPA is available on GitHub)
                    if let info = model.updateInfo, info.isNewer {
                        Button {
                            model.showUpdateSheet = true
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: "arrow.down.circle.fill")
                                    .font(.title3)
                                    .foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Có bản cập nhật mới \(info.tagName)")
                                        .font(.subheadline.bold())
                                        .foregroundColor(.white)
                                    Text("Chạm để tải file .IPA hoặc cài nhanh qua AltStore / SideStore")
                                        .font(.caption)
                                        .foregroundColor(.white.opacity(0.9))
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .foregroundColor(.white.opacity(0.85))
                            }
                            .padding(14)
                            .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                            .cornerRadius(14)
                        }
                    }

                    // Header Summary Card
                    VStack(alignment: .leading, spacing: 12) {
                        HStack(spacing: 12) {
                            ZStack {
                                RoundedRectangle(cornerRadius: 11, style: .continuous)
                                    .fill(
                                        LinearGradient(
                                            colors: [Color(red: 0.145, green: 0.388, blue: 0.922), Color(red: 0.114, green: 0.306, blue: 0.847)],
                                            startPoint: .topLeading,
                                            endPoint: .bottomTrailing
                                        )
                                    )
                                    .frame(width: 40, height: 40)
                                Image(systemName: "qrcode")
                                    .font(.system(size: 20, weight: .bold))
                                    .foregroundColor(.white)
                            }

                            VStack(alignment: .leading, spacing: 2) {
                                Text("QRBatch Máy bắn mã")
                                    .font(.headline)
                                Text("v\(BarcodeSharedStore.currentVersionName) · \(model.accountLabel)")
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                                    .lineLimit(1)
                            }
                            Spacer()
                            Text("\(model.queueCount) lượt")
                                .font(.system(.caption, design: .monospaced).bold())
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(Color.blue.opacity(0.14))
                                .foregroundColor(.blue)
                                .cornerRadius(8)
                        }

                        Divider()

                        HStack {
                            Label("\(model.productCount) sản phẩm", systemImage: "barcode.viewfinder")
                                .font(.subheadline.weight(.semibold))
                            Spacer()
                            Text("Đồng bộ: \(model.lastSyncLabel)")
                                .font(.caption.monospacedDigit())
                                .foregroundColor(.secondary)
                        }

                        Text(model.syncStatusText)
                            .font(.caption)
                            .foregroundColor(.secondary)

                        if !model.channelId.isEmpty {
                            Text("Mã kênh: \(String(model.channelId.prefix(14)))...")
                                .font(.system(.caption2, design: .monospaced))
                                .foregroundColor(.secondary.opacity(0.85))
                        }

                        HStack(spacing: 8) {
                            Button {
                                model.syncNow()
                            } label: {
                                HStack {
                                    if model.isSyncing {
                                        ProgressView().tint(.white)
                                    } else {
                                        Image(systemName: "arrow.triangle.2.circlepath")
                                    }
                                    Text(model.isSyncing ? "Đang đồng bộ..." : "Đồng bộ ngay")
                                        .fontWeight(.semibold)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                                .foregroundColor(.white)
                                .cornerRadius(10)
                            }
                            .disabled(model.isSyncing)

                            Button {
                                UIPasteboard.general.string = model.channelId
                                copiedNotice = true
                                DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) {
                                    copiedNotice = false
                                }
                            } label: {
                                Text(copiedNotice ? "Đã chép" : "Chép kênh")
                                    .font(.footnote.bold())
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 11)
                                    .background(Color(UIColor.tertiarySystemBackground))
                                    .cornerRadius(10)
                            }
                        }

                        Button {
                            showScanner = true
                        } label: {
                            Label("Quét QR tham gia phiên kiểm", systemImage: "qrcode.viewfinder")
                                .font(.footnote.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(Color(red: 0.114, green: 0.306, blue: 0.847).opacity(0.12))
                                .foregroundColor(Color(red: 0.114, green: 0.306, blue: 0.847))
                                .cornerRadius(10)
                        }

                        if !BarcodeSharedStore.shared.hasSharedBridge() {
                            HStack(alignment: .top, spacing: 8) {
                                Image(systemName: "info.circle.fill")
                                    .font(.caption)
                                    .foregroundColor(.orange)
                                Text("Bản IPA cài lại chưa bật App Group: hãy bấm 'Chép kênh' ở trên rồi bấm 'Đồng bộ' trên bàn phím QRBatch để nạp danh sách mã.")
                                    .font(.caption2)
                                    .foregroundColor(.secondary)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                            .padding(10)
                            .background(Color.orange.opacity(0.12))
                            .cornerRadius(10)
                        }
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Delay / Speed Configuration Card (synced with iOS Keyboard)
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Label("Tốc độ bắn mã (giây / mã)", systemImage: "clock")
                                .font(.subheadline.bold())
                            Spacer()
                            Text(model.formattedDelayLabel)
                                .font(.system(.caption, design: .monospaced).bold())
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(Color(red: 0.114, green: 0.306, blue: 0.847).opacity(0.14))
                                .foregroundColor(Color(red: 0.114, green: 0.306, blue: 0.847))
                                .cornerRadius(8)
                        }

                        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
                            ForEach(Self.delayPresets) { preset in
                                let isSelected = model.fireIntervalMs == preset.ms
                                Button {
                                    model.setFireIntervalMs(preset.ms)
                                } label: {
                                    Text("\(preset.label) / mã")
                                        .font(.system(size: 12, weight: .semibold, design: .monospaced))
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                        .background(
                                            isSelected
                                                ? Color(red: 0.114, green: 0.306, blue: 0.847)
                                                : Color(UIColor.tertiarySystemBackground)
                                        )
                                        .foregroundColor(isSelected ? .white : .primary)
                                        .cornerRadius(10)
                                }
                            }
                        }

                        HStack(spacing: 10) {
                            Button {
                                model.setFireIntervalMs(model.fireIntervalMs - 50)
                            } label: {
                                Image(systemName: "minus")
                                    .font(.caption.bold())
                                    .frame(width: 32, height: 32)
                                    .background(Color(UIColor.tertiarySystemBackground))
                                    .cornerRadius(8)
                            }

                            Slider(
                                value: Binding(
                                    get: { min(5.0, max(0.15, Double(model.fireIntervalMs) / 1000.0)) },
                                    set: { model.setFireIntervalMs(Int(($0 * 20.0).rounded()) * 50) }
                                ),
                                in: 0.15...5.0,
                                step: 0.05
                            )
                            .tint(Color(red: 0.114, green: 0.306, blue: 0.847))

                            Button {
                                model.setFireIntervalMs(model.fireIntervalMs + 50)
                            } label: {
                                Image(systemName: "plus")
                                    .font(.caption.bold())
                                    .frame(width: 32, height: 32)
                                    .background(Color(UIColor.tertiarySystemBackground))
                                    .cornerRadius(8)
                            }
                        }

                        Divider()

                        Toggle(isOn: Binding(
                            get: { model.autoEnterEnabled },
                            set: { model.setAutoEnterEnabled($0) }
                        )) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Tự động nhấn Enter sau mỗi mã")
                                    .font(.footnote.weight(.semibold))
                                Text("Đồng bộ trực tiếp với nút Enter trên bàn phím QRBatch")
                                    .font(.caption2)
                                    .foregroundColor(.secondary)
                            }
                        }
                        .tint(Color(red: 0.114, green: 0.306, blue: 0.847))
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Keyboard Setup Guide Card
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Bật bàn phím bắn mã trên iPhone")
                            .font(.subheadline.bold())

                        VStack(alignment: .leading, spacing: 6) {
                            Text("1. Vào Cài đặt → Cài đặt chung → Bàn phím → Bàn phím → Thêm bàn phím mới → chọn QRBatch Scanner.")
                            Text("2. Chạm vào QRBatch Máy bắn mã → bật \"Cho phép truy cập đầy đủ\" để bàn phím tự đồng bộ Firebase.")
                            Text("3. Mở ô kiểm kê → giữ phím 🌐 chọn QRBatch Máy bắn mã → bấm Tự bắn.")
                        }
                        .font(.caption)
                        .foregroundColor(.secondary)

                        Button {
                            if let url = URL(string: UIApplication.openSettingsURLString) {
                                UIApplication.shared.open(url)
                            }
                        } label: {
                            Label("Mở Cài đặt iPhone", systemImage: "gearshape")
                                .font(.footnote.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(Color(UIColor.tertiarySystemBackground))
                                .cornerRadius(10)
                        }
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Live Test Box Card
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Text("Ô kiểm thử bắn mã ngay tại đây")
                                .font(.subheadline.bold())
                            Spacer()
                            if !testLogs.isEmpty {
                                Button("Xóa") { testLogs.removeAll() }
                                    .font(.caption.bold())
                            }
                        }

                        TextField("Chạm vào đây, chuyển sang bàn phím QRBatch và bấm Tự bắn...", text: $testInput)
                            .font(.system(.footnote, design: .monospaced))
                            .submitLabel(.done)
                            .focused($isTestInputFocused)
                            .padding(10)
                            .background(Color(UIColor.systemBackground))
                            .cornerRadius(10)
                            .onSubmit {
                                let value = testInput.trimmingCharacters(in: .whitespacesAndNewlines)
                                if !value.isEmpty {
                                    testLogs.insert(value, at: 0)
                                    if testLogs.count > 20 { testLogs.removeLast() }
                                }
                                testInput = ""
                                DispatchQueue.main.async {
                                    isTestInputFocused = true
                                }
                            }

                        if !testLogs.isEmpty {
                            VStack(alignment: .leading, spacing: 4) {
                                ForEach(Array(testLogs.enumerated()), id: \.offset) { idx, code in
                                    HStack(spacing: 6) {
                                        Image(systemName: "checkmark.circle.fill")
                                            .foregroundColor(.green)
                                            .font(.caption)
                                        Text(code)
                                            .font(.system(.caption, design: .monospaced))
                                        Spacer()
                                        Text("#\(testLogs.count - idx)")
                                            .font(.caption2.monospacedDigit())
                                            .foregroundColor(.secondary)
                                    }
                                }
                            }
                            .padding(10)
                            .background(Color(UIColor.systemBackground))
                            .cornerRadius(10)
                        }
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)
                }
                .padding(16)
            }
            .navigationTitle("QRBatch iOS")
            .navigationBarTitleDisplayMode(.inline)
            .sheet(isPresented: $showScanner) {
                QrCameraScannerSheet { scanned in
                    showScanner = false
                    if let err = model.handleScannedQr(scanned) {
                        model.presentAlert(title: "Quét mã QR", message: err)
                    }
                }
            }
        }
        .navigationViewStyle(.stack)
    }
}

// MARK: - 4. Tab 2: Account, Web QR Approval, Theme & App Updates
// MARK: - 3B. Check Sessions Tab (Đang kiểm / Đã kết thúc / Thành viên / Tạo phiên)
struct SessionsTabView: View {
    @ObservedObject var model: AppViewModel
    @State private var filterMode: Int = 0
    @State private var showCreateSheet: Bool = false
    @State private var showScanner: Bool = false
    @State private var qrInviteSession: CheckSessionItem? = nil
    @State private var sessionToEnd: CheckSessionItem? = nil

    private var activeCount: Int {
        model.checkSessions.filter { $0.status == "active" }.count
    }

    private var completedCount: Int {
        model.checkSessions.filter { $0.status == "completed" }.count
    }

    private var filteredSessions: [CheckSessionItem] {
        switch filterMode {
        case 1:
            return model.checkSessions.filter { $0.status == "active" }
        case 2:
            return model.checkSessions.filter { $0.status == "completed" }
        default:
            return model.checkSessions
        }
    }

    private func formatIsoShort(_ iso: String) -> String {
        guard iso.count >= 16 else { return "" }
        let start = iso.startIndex
        let month = iso[iso.index(start, offsetBy: 5)..<iso.index(start, offsetBy: 7)]
        let day = iso[iso.index(start, offsetBy: 8)..<iso.index(start, offsetBy: 10)]
        let time = iso[iso.index(start, offsetBy: 11)..<iso.index(start, offsetBy: 16)]
        return String(day) + "/" + String(month) + " " + String(time)
    }

    private func sourceName(_ src: String) -> String {
        if src == "android" { return "Android" }
        if src == "ios" { return "iOS" }
        return "Web"
    }

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    // Header Actions Card
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Quản lý phiên kiểm")
                                    .font(.headline)
                                Text("\(activeCount) đang kiểm · \(completedCount) đã kết thúc")
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                            }
                            Spacer()
                            Button {
                                model.refreshCheckSessions()
                            } label: {
                                Image(systemName: "arrow.clockwise")
                                    .font(.subheadline.bold())
                                    .padding(8)
                                    .background(Color(UIColor.tertiarySystemBackground))
                                    .cornerRadius(10)
                            }
                        }

                        HStack(spacing: 10) {
                            if !model.isInJoinedSession {
                                Button {
                                    showCreateSheet = true
                                } label: {
                                    Label("Tạo phiên kiểm", systemImage: "plus.circle.fill")
                                        .font(.subheadline.bold())
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 11)
                                        .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                                        .foregroundColor(.white)
                                        .cornerRadius(12)
                                }
                            }

                            Button {
                                showScanner = true
                            } label: {
                                Label("Quét QR vào", systemImage: "qrcode.viewfinder")
                                    .font(.subheadline.bold())
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 11)
                                    .background(Color(UIColor.tertiarySystemBackground))
                                    .foregroundColor(.primary)
                                    .cornerRadius(12)
                            }
                        }

                        Label(
                            model.isInJoinedSession
                                ? "Thành viên được thêm · Chỉ xem phiên được mời và chỉ người mở mới kết thúc được."
                                : "Riêng tư · Chỉ bạn và thành viên được thêm vào phiên mới nhìn thấy.",
                            systemImage: "lock.fill"
                        )
                        .font(.caption2)
                        .foregroundColor(.secondary)
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Segmented Filter
                    Picker("Lọc phiên", selection: $filterMode) {
                        Text("Tất cả (\(model.checkSessions.count))").tag(0)
                        Text("Đang kiểm (\(activeCount))").tag(1)
                        Text("Kết thúc (\(completedCount))").tag(2)
                    }
                    .pickerStyle(.segmented)

                    if let err = model.sessionsErrorMessage {
                        Text(err)
                            .font(.caption)
                            .foregroundColor(.red)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.red.opacity(0.1))
                            .cornerRadius(10)
                    }

                    if model.isLoadingSessions && model.checkSessions.isEmpty {
                        HStack {
                            Spacer()
                            ProgressView("Đang tải phiên kiểm...")
                                .padding(.vertical, 28)
                            Spacer()
                        }
                    } else if filteredSessions.isEmpty {
                        VStack(spacing: 8) {
                            Image(systemName: "list.bullet.rectangle")
                                .font(.largeTitle)
                                .foregroundColor(.secondary)
                            Text(filterMode == 1 ? "Chưa có phiên nào đang kiểm" : (filterMode == 2 ? "Chưa có phiên nào kết thúc" : "Chưa có phiên kiểm nào"))
                                .font(.subheadline.bold())
                            Text("Nhấn Tạo phiên kiểm để đặt tên phiên, thêm mô tả và theo dõi thành viên tham gia.")
                                .font(.caption)
                                .foregroundColor(.secondary)
                                .multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(24)
                        .background(Color(UIColor.secondarySystemBackground))
                        .cornerRadius(14)
                    } else {
                        ForEach(filteredSessions) { session in
                            let isActive = session.status == "active"
                            let createdLabel = formatIsoShort(session.createdAtIso)
                            let endedLabel = formatIsoShort(session.endedAtIso)
                            let platformLabel = sourceName(session.createdBySource)

                            VStack(alignment: .leading, spacing: 10) {
                                HStack(alignment: .top, spacing: 8) {
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(session.name)
                                            .font(.headline)
                                            .foregroundColor(.primary)
                                        if !session.description.isEmpty {
                                            Text(session.description)
                                                .font(.caption)
                                                .foregroundColor(.secondary)
                                        }
                                    }
                                    Spacer()
                                    Text(isActive ? "Đang kiểm" : "Đã kết thúc")
                                        .font(.caption2.bold())
                                        .padding(.horizontal, 9)
                                        .padding(.vertical, 4)
                                        .background(isActive ? Color.green.opacity(0.16) : Color.gray.opacity(0.16))
                                        .foregroundColor(isActive ? .green : .secondary)
                                        .cornerRadius(8)
                                }

                                HStack(spacing: 8) {
                                    Text("Tạo bởi: " + session.createdByLabel + " (" + platformLabel + ")")
                                        .font(.caption2)
                                        .foregroundColor(.secondary)
                                    if !createdLabel.isEmpty {
                                        Text("· " + createdLabel)
                                            .font(.caption2)
                                            .foregroundColor(.secondary)
                                    }
                                }

                                if !isActive && !endedLabel.isEmpty {
                                    Text("Kết thúc lúc: " + endedLabel)
                                        .font(.caption2)
                                        .foregroundColor(.secondary)
                                }

                                if session.totalSteps > 0 {
                                    HStack {
                                        Text("Tiến độ kiểm")
                                            .font(.caption2)
                                            .foregroundColor(.secondary)
                                        Spacer()
                                        Text("\(session.completedSteps)/\(session.totalSteps) lượt")
                                            .font(.caption2.bold())
                                    }
                                    ProgressView(
                                        value: Double(min(session.completedSteps, session.totalSteps)),
                                        total: Double(max(1, session.totalSteps))
                                    )
                                    .tint(isActive ? Color(red: 0.114, green: 0.306, blue: 0.847) : .green)
                                }

                                Divider()

                                VStack(alignment: .leading, spacing: 6) {
                                    Label("Thành viên trong phiên (\(session.members.count))", systemImage: "person.2.fill")
                                        .font(.caption.bold())
                                        .foregroundColor(.secondary)

                                    LazyVGrid(
                                        columns: [GridItem(.adaptive(minimum: 110), spacing: 6)],
                                        alignment: .leading,
                                        spacing: 6
                                    ) {
                                        ForEach(session.members, id: \.self) { member in
                                            HStack(spacing: 4) {
                                                Circle()
                                                    .fill(Color(red: 0.114, green: 0.306, blue: 0.847))
                                                    .frame(width: 6, height: 6)
                                                Text(member)
                                                    .font(.caption2.bold())
                                                    .lineLimit(1)
                                            }
                                            .padding(.horizontal, 8)
                                            .padding(.vertical, 5)
                                            .frame(maxWidth: .infinity, alignment: .leading)
                                            .background(Color(UIColor.tertiarySystemBackground))
                                            .cornerRadius(8)
                                        }
                                    }
                                }

                                if isActive && !model.isInJoinedSession {
                                    HStack(spacing: 8) {
                                        Button {
                                            qrInviteSession = session
                                        } label: {
                                            Label("QR mời kiểm", systemImage: "qrcode")
                                                .font(.caption.bold())
                                                .frame(maxWidth: .infinity)
                                                .padding(.vertical, 9)
                                                .background(Color(UIColor.tertiarySystemBackground))
                                                .foregroundColor(Color(red: 0.114, green: 0.306, blue: 0.847))
                                                .cornerRadius(10)
                                        }

                                        Button {
                                            sessionToEnd = session
                                        } label: {
                                            Label("Kết thúc phiên", systemImage: "checkmark.circle.fill")
                                                .font(.caption.bold())
                                                .frame(maxWidth: .infinity)
                                                .padding(.vertical, 9)
                                                .background(Color.green.opacity(0.16))
                                                .foregroundColor(.green)
                                                .cornerRadius(10)
                                        }
                                    }
                                    .padding(.top, 2)
                                } else if isActive && model.isInJoinedSession {
                                    Label("Thành viên được thêm · Chỉ người mở mới có thể kết thúc phiên này.", systemImage: "lock.fill")
                                        .font(.caption2)
                                        .foregroundColor(.secondary)
                                        .padding(.top, 2)
                                }
                            }
                            .padding(16)
                            .background(Color(UIColor.secondarySystemBackground))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14)
                                    .stroke(
                                        isActive ? Color(red: 0.114, green: 0.306, blue: 0.847).opacity(0.35) : Color.clear,
                                        lineWidth: 1.2
                                    )
                            )
                            .cornerRadius(14)
                        }
                    }
                }
                .padding(16)
            }
            .navigationTitle("Phiên kiểm")
            .navigationBarTitleDisplayMode(.inline)
            .onAppear {
                model.refreshCheckSessions()
            }
            .sheet(isPresented: $showCreateSheet) {
                CreateCheckSessionSheet(model: model) {
                    showCreateSheet = false
                    filterMode = 1
                }
            }
            .sheet(isPresented: $showScanner) {
                QrCameraScannerSheet { scanned in
                    showScanner = false
                    if let err = model.handleScannedQr(scanned) {
                        model.presentAlert(title: "Quét mã QR", message: err)
                    }
                }
            }
            .sheet(item: $qrInviteSession) { sess in
                SessionInviteQrSheet(
                    channelId: model.channelId,
                    sessionId: sess.id,
                    sessionName: sess.name,
                    ownerName: model.accountLabel.isEmpty ? sess.createdByLabel : model.accountLabel
                )
            }
            .alert(
                "Kết thúc phiên kiểm?",
                isPresented: Binding(
                    get: { sessionToEnd != nil },
                    set: { if !$0 { sessionToEnd = nil } }
                )
            ) {
                Button("Hủy", role: .cancel) { sessionToEnd = nil }
                Button("Kết thúc") {
                    if let target = sessionToEnd {
                        model.endCheckSession(target)
                    }
                    sessionToEnd = nil
                }
            } message: {
                let targetName = sessionToEnd?.name ?? ""
                Text("Chuyển phiên " + targetName + " sang trạng thái Đã kết thúc?")
            }
        }
        .navigationViewStyle(.stack)
    }
}

struct CreateCheckSessionSheet: View {
    @ObservedObject var model: AppViewModel
    let onCreated: () -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var nameText: String = ""
    @State private var descText: String = ""
    @State private var allowedEmailsText: String = ""
    @State private var isSubmitting: Bool = false
    @State private var errorMsg: String? = nil

    var body: some View {
        NavigationView {
            Form {
                Section(
                    header: Text("Thông tin phiên kiểm"),
                    footer: Text("Chỉ bạn (người mở) và thành viên được thêm hoặc quét QR phiên này mới thấy phiên. Chỉ người mở mới có quyền kết thúc phiên.")
                ) {
                    TextField("Tên phiên kiểm (bắt buộc)", text: $nameText)
                    TextField("Mô tả (không bắt buộc)", text: $descText)
                    TextField("Email thành viên được xem (cách nhau dấu phẩy)", text: $allowedEmailsText)
                        .keyboardType(.emailAddress)
                        .autocapitalization(.none)
                        .disableAutocorrection(true)
                }

                if let err = errorMsg {
                    Section {
                        Text(err)
                            .font(.caption)
                            .foregroundColor(.red)
                    }
                }

                Section {
                    Button {
                        let cleanName = nameText.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !cleanName.isEmpty else {
                            errorMsg = "Vui lòng nhập tên phiên kiểm."
                            return
                        }
                        errorMsg = nil
                        isSubmitting = true
                        model.createCheckSession(
                            name: cleanName,
                            description: descText,
                            allowedEmailsRaw: allowedEmailsText
                        ) { ok, msg in
                            isSubmitting = false
                            if ok {
                                onCreated()
                            } else {
                                errorMsg = msg
                            }
                        }
                    } label: {
                        HStack {
                            Spacer()
                            if isSubmitting {
                                ProgressView()
                            } else {
                                Text("Bắt đầu phiên kiểm")
                                    .fontWeight(.bold)
                            }
                            Spacer()
                        }
                    }
                    .disabled(isSubmitting)
                }
            }
            .navigationTitle("Tạo phiên kiểm mới")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Hủy") { dismiss() }
                }
            }
        }
    }
}

struct SessionInviteQrSheet: View {
    let channelId: String
    let sessionId: String
    let sessionName: String
    let ownerName: String
    @Environment(\.dismiss) private var dismiss

    private func buildJoinUri() -> String {
        var comps = URLComponents()
        comps.scheme = "qrbatch"
        comps.host = "join"
        var items: [URLQueryItem] = [
            URLQueryItem(name: "c", value: channelId),
            URLQueryItem(name: "s", value: String(sessionName.prefix(60))),
            URLQueryItem(name: "o", value: String(ownerName.prefix(60)))
        ]
        if BarcodeSharedStore.shared.isValidCheckSessionId(sessionId) {
            items.append(URLQueryItem(name: "sid", value: sessionId))
        }
        comps.queryItems = items
        return comps.string ?? ("qrbatch://join?c=" + channelId + "&sid=" + sessionId)
    }

    private func generateQrImage(from text: String) -> UIImage? {
        guard let data = text.data(using: .utf8),
              let filter = CIFilter(name: "CIQRCodeGenerator") else { return nil }
        filter.setValue(data, forKey: "inputMessage")
        filter.setValue("M", forKey: "inputCorrectionLevel")
        guard let output = filter.outputImage else { return nil }
        let scaled = output.transformed(by: CGAffineTransform(scaleX: 8, y: 8))
        let ctx = CIContext()
        guard let cgImg = ctx.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: cgImg)
    }

    var body: some View {
        NavigationView {
            VStack(spacing: 16) {
                Text(sessionName)
                    .font(.headline)
                    .multilineTextAlignment(.center)

                if let qrImg = generateQrImage(from: buildJoinUri()) {
                    Image(uiImage: qrImg)
                        .interpolation(.none)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 220, height: 220)
                        .padding(14)
                        .background(Color.white)
                        .cornerRadius(16)
                        .shadow(radius: 3)
                }

                Text("Thành viên quét mã này chỉ nhìn thấy đúng phiên kiểm này để kiểm chung. Chỉ người mở phiên mới có quyền kết thúc phiên.")
                    .font(.caption)
                    .foregroundColor(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 16)

                Spacer()
            }
            .padding(20)
            .navigationTitle("QR mời tham gia")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Đóng") { dismiss() }
                }
            }
        }
    }
}

struct AccountQrTabView: View {
    @ObservedObject var model: AppViewModel
    @State private var showScanner: Bool = false
    @State private var showLogoutConfirm: Bool = false
    @State private var copiedChannel: Bool = false

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    // Card 1: Session Join & Web QR Login Scanner
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 10) {
                            Image(systemName: "qrcode.viewfinder")
                                .font(.title2)
                                .foregroundColor(Color(red: 0.114, green: 0.306, blue: 0.847))
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Quét QR · Phiên kiểm / Web")
                                    .font(.subheadline.bold())
                                Text("Quét mã QR phiên kiểm của đồng đội để tham gia kiểm chung, hoặc quét QR đăng nhập trình duyệt Web.")
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                            }
                        }

                        Button {
                            showScanner = true
                        } label: {
                            Label("Quét QR tham gia phiên kiểm / Web", systemImage: "camera.viewfinder")
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                                .foregroundColor(.white)
                                .cornerRadius(12)
                        }
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Card 2: Account Profile & Sync Channel ID
                    VStack(alignment: .leading, spacing: 12) {
                        HStack(spacing: 12) {
                            ZStack {
                                Circle()
                                    .fill(Color(red: 0.114, green: 0.306, blue: 0.847))
                                    .frame(width: 44, height: 44)
                                Text(String(model.accountLabel.prefix(1)).uppercased())
                                    .font(.headline.bold())
                                    .foregroundColor(.white)
                            }

                            VStack(alignment: .leading, spacing: 2) {
                                Text(model.accountLabel)
                                    .font(.subheadline.bold())
                                    .lineLimit(1)
                                Text("Đăng nhập qua \(model.authProviderDisplay)")
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                            }
                            Spacer()
                            Text("Đã kết nối")
                                .font(.caption2.bold())
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(Color.green.opacity(0.15))
                                .foregroundColor(.green)
                                .cornerRadius(99)
                        }

                        Divider()

                        HStack(spacing: 8) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Sync Channel ID")
                                    .font(.caption2.bold())
                                    .foregroundColor(.secondary)
                                Text(model.channelId)
                                    .font(.system(.caption, design: .monospaced).bold())
                                    .lineLimit(1)
                                    .truncationMode(.middle)
                            }
                            Spacer()
                            Button {
                                UIPasteboard.general.string = model.channelId
                                copiedChannel = true
                                DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) {
                                    copiedChannel = false
                                }
                            } label: {
                                Label(copiedChannel ? "Đã chép" : "Chép", systemImage: copiedChannel ? "checkmark" : "doc.on.doc")
                                    .font(.caption.bold())
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 7)
                                    .background(Color(UIColor.tertiarySystemBackground))
                                    .cornerRadius(8)
                            }
                        }
                        .padding(10)
                        .background(Color(UIColor.systemBackground))
                        .cornerRadius(10)

                        if model.isInJoinedSession {
                            HStack(spacing: 10) {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Đang kiểm chung: \(model.joinedSessionName)")
                                        .font(.caption.bold())
                                        .foregroundColor(Color(red: 0.02, green: 0.47, blue: 0.34))
                                    Text("Tiến độ: \(model.currentCursorIndex)/\(model.queueCount) lượt")
                                        .font(.caption2)
                                        .foregroundColor(.secondary)
                                }
                                Spacer()
                                Button("Rời phiên") {
                                    model.leaveJoinedSession()
                                }
                                .font(.caption.bold())
                                .padding(.horizontal, 10)
                                .padding(.vertical, 7)
                                .background(Color.red.opacity(0.12))
                                .foregroundColor(.red)
                                .cornerRadius(8)
                            }
                            .padding(10)
                            .background(Color(red: 0.063, green: 0.725, blue: 0.506).opacity(0.14))
                            .cornerRadius(10)
                        }
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Card 3: Theme Mode & App Updates
                    VStack(alignment: .leading, spacing: 14) {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Chế độ giao diện (App & Bàn phím)")
                                .font(.subheadline.bold())
                            Picker("Giao diện", selection: Binding(
                                get: { model.themeMode },
                                set: { model.setThemeMode($0) }
                            )) {
                                Text("Hệ thống").tag(KeyboardThemeMode.system)
                                Text("Sáng").tag(KeyboardThemeMode.light)
                                Text("Tối").tag(KeyboardThemeMode.dark)
                            }
                            .pickerStyle(.segmented)
                        }

                        Divider()

                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Phiên bản iOS: v\(BarcodeSharedStore.currentVersionName)")
                                    .font(.subheadline.bold())
                                if let msg = model.updateStatusMessage {
                                    Text(msg)
                                        .font(.caption)
                                        .foregroundColor(.secondary)
                                }
                            }
                            Spacer()
                            if let info = model.updateInfo, info.isNewer {
                                Text("Có \(info.tagName)")
                                    .font(.caption2.bold())
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 4)
                                    .background(Color.orange.opacity(0.18))
                                    .foregroundColor(.orange)
                                    .cornerRadius(99)
                            } else {
                                Text("Mới nhất")
                                    .font(.caption2.bold())
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 4)
                                    .background(Color.green.opacity(0.15))
                                    .foregroundColor(.green)
                                    .cornerRadius(99)
                            }
                        }

                        Button {
                            model.checkForUpdates(manual: true)
                        } label: {
                            HStack {
                                if model.checkingUpdate {
                                    ProgressView().tint(.white)
                                } else {
                                    Image(systemName: "arrow.down.circle")
                                }
                                Text(model.checkingUpdate ? "Đang kiểm tra..." : "Kiểm tra cập nhật .IPA")
                                    .fontWeight(.semibold)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                            .foregroundColor(.white)
                            .cornerRadius(12)
                        }
                        .disabled(model.checkingUpdate)

                        Button {
                            model.launchGoogleSignIn()
                        } label: {
                            Label("Đổi sang tài khoản Google", systemImage: "g.circle.fill")
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(Color(UIColor.tertiarySystemBackground))
                                .foregroundColor(.primary)
                                .cornerRadius(12)
                        }

                        Button {
                            model.reopenWelcome()
                        } label: {
                            Label("Xem lại giới thiệu ứng dụng", systemImage: "sparkles")
                                .font(.subheadline.weight(.medium))
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(Color(UIColor.tertiarySystemBackground))
                                .foregroundColor(.primary)
                                .cornerRadius(12)
                        }

                        Button(role: .destructive) {
                            showLogoutConfirm = true
                        } label: {
                            Label("Đăng xuất tài khoản", systemImage: "rectangle.portrait.and.arrow.right")
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(Color.red.opacity(0.12))
                                .foregroundColor(.red)
                                .cornerRadius(12)
                        }
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)
                }
                .padding(16)
            }
            .navigationTitle("Tài khoản & QR")
            .navigationBarTitleDisplayMode(.inline)
            .sheet(isPresented: $showScanner) {
                QrCameraScannerSheet { scanned in
                    showScanner = false
                    if let err = model.handleScannedQr(scanned) {
                        model.presentAlert(title: "Quét mã QR", message: err)
                    }
                }
            }
            .alert("Đăng xuất khỏi thiết bị này?", isPresented: $showLogoutConfirm) {
                Button("Hủy", role: .cancel) {}
                Button("Đăng xuất", role: .destructive) {
                    model.signOut()
                }
            } message: {
                Text("Bạn có thể đăng nhập lại bất cứ lúc nào bằng Google, Email hoặc mã QR.")
            }
        }
        .navigationViewStyle(.stack)
    }
}

// MARK: - 5. iOS Update Sheet (Direct .IPA + Share Sheet + Verified 1-Tap Installer)
private struct DownloadedIpaItem: Identifiable {
    let id = UUID()
    let url: URL
}

private struct IpaActivitySheet: UIViewControllerRepresentable {
    let fileUrl: URL

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: [fileUrl], applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}

struct UpdateSheetView: View {
    let info: IosReleaseUpdateInfo
    let onDismiss: () -> Void

    @State private var isDownloadingIpa: Bool = false
    @State private var downloadError: String? = nil
    @State private var downloadedIpa: DownloadedIpaItem? = nil

    var body: some View {
        let oneTap = IosAppUpdater.preferredOneTapInstaller(for: info.ipaDownloadUrl)

        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 12) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .fill(Color(red: 0.114, green: 0.306, blue: 0.847))
                                .frame(width: 52, height: 52)
                            Image(systemName: "arrow.down.app.fill")
                                .font(.title2)
                                .foregroundColor(.white)
                        }

                        VStack(alignment: .leading, spacing: 3) {
                            Text("QRBatch iOS \(info.tagName)")
                                .font(.title3.bold())
                            Text("Hiện tại: v\(BarcodeSharedStore.currentVersionName) → Mới: \(info.tagName)\(info.assetSizeBytes > 0 ? " · \(IosAppUpdater.formatBytes(info.assetSizeBytes))" : "")")
                                .font(.caption)
                                .foregroundColor(.secondary)
                        }
                    }

                    if !info.releaseNotes.isEmpty {
                        VStack(alignment: .leading, spacing: 6) {
                            Text("Nội dung cập nhật")
                                .font(.caption.bold())
                                .foregroundColor(.secondary)
                            Text(info.releaseNotes)
                                .font(.footnote)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(UIColor.secondarySystemBackground))
                        .cornerRadius(12)
                    }

                    Text("Lưu ý iOS: Apple không cho ứng dụng ngoài App Store tự cài đè ngầm. Hãy tải file .IPA rồi mở bằng AltStore, SideStore, ESign, TrollStore hoặc cài qua Sideloadly trên máy tính.")
                        .font(.caption)
                        .foregroundColor(.secondary)
                        .fixedSize(horizontal: false, vertical: true)

                    if let oneTap = oneTap {
                        VStack(alignment: .leading, spacing: 6) {
                            Button {
                                UIApplication.shared.open(oneTap.url)
                            } label: {
                                Label("Cập nhật 1 chạm qua \(oneTap.name)", systemImage: "bolt.fill")
                                    .font(.headline)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 13)
                                    .background(Color(red: 0.063, green: 0.725, blue: 0.506))
                                    .foregroundColor(Color(red: 0.059, green: 0.09, blue: 0.165))
                                    .cornerRadius(12)
                            }

                            if oneTap.isTrollStore {
                                Text("Nếu máy mở Kính lúp, hãy vào TrollStore → Settings → bật URL Scheme Enabled, hoặc dùng nút Tải & Chia sẻ file .IPA bên dưới.")
                                    .font(.caption2)
                                    .foregroundColor(.secondary)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }
                    }

                    Button {
                        downloadError = nil
                        isDownloadingIpa = true
                        IosAppUpdater.downloadIpaToTemp(from: info.ipaDownloadUrl, fileName: info.assetName) { result in
                            isDownloadingIpa = false
                            switch result {
                            case .success(let fileUrl):
                                downloadedIpa = DownloadedIpaItem(url: fileUrl)
                            case .failure(let err):
                                downloadError = err.localizedDescription
                            }
                        }
                    } label: {
                        HStack(spacing: 8) {
                            if isDownloadingIpa {
                                ProgressView()
                                    .progressViewStyle(CircularProgressViewStyle(tint: .white))
                                Text("Đang tải \(info.assetName)...")
                                    .font(.headline)
                            } else {
                                Label("Tải & Mở file .IPA (AltStore / ESign / Tệp)", systemImage: "square.and.arrow.up.fill")
                                    .font(.headline)
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                        .foregroundColor(.white)
                        .cornerRadius(12)
                    }
                    .disabled(isDownloadingIpa)

                    if let downloadError = downloadError, !downloadError.isEmpty {
                        Text(downloadError)
                            .font(.caption)
                            .foregroundColor(.red)
                            .fixedSize(horizontal: false, vertical: true)
                    }

                    Button {
                        if let url = URL(string: info.ipaDownloadUrl) {
                            UIApplication.shared.open(url)
                        }
                    } label: {
                        Label("Tải trực tiếp trên Safari", systemImage: "safari.fill")
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(Color(UIColor.secondarySystemBackground))
                            .foregroundColor(.primary)
                            .cornerRadius(12)
                    }
                }
                .padding(20)
            }
            .navigationTitle("Cập nhật ứng dụng")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Đóng") { onDismiss() }
                }
            }
            .sheet(item: $downloadedIpa) { item in
                IpaActivitySheet(fileUrl: item.url)
            }
        }
        .navigationViewStyle(.stack)
    }
}

// MARK: - 6. Camera QR Scanner Sheet
struct QrCameraScannerSheet: UIViewControllerRepresentable {
    let onFound: (String) -> Void

    func makeUIViewController(context: Context) -> QrScannerViewController {
        let vc = QrScannerViewController()
        vc.onFound = onFound
        return vc
    }

    func updateUIViewController(_ uiViewController: QrScannerViewController, context: Context) {}
}

final class QrScannerViewController: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    var onFound: ((String) -> Void)?
    private let session = AVCaptureSession()
    private var previewLayer: AVCaptureVideoPreviewLayer?
    private var didReport = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black

        guard let device = AVCaptureDevice.default(for: .video),
              let input = try? AVCaptureDeviceInput(device: device),
              session.canAddInput(input) else {
            showErrorLabel("Không thể mở Camera trên thiết bị này.")
            return
        }
        session.addInput(input)

        let output = AVCaptureMetadataOutput()
        if session.canAddOutput(output) {
            session.addOutput(output)
            output.setMetadataObjectsDelegate(self, queue: DispatchQueue.main)
            output.metadataObjectTypes = [.qr]
        }

        let preview = AVCaptureVideoPreviewLayer(session: session)
        preview.frame = view.layer.bounds
        preview.videoGravity = .resizeAspectFill
        view.layer.addSublayer(preview)
        previewLayer = preview

        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            self?.session.startRunning()
        }
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        previewLayer?.frame = view.layer.bounds
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if session.isRunning {
            DispatchQueue.global(qos: .userInitiated).async { [weak self] in
                self?.session.stopRunning()
            }
        }
    }

    func metadataOutput(
        _ output: AVCaptureMetadataOutput,
        didOutput metadataObjects: [AVMetadataObject],
        from connection: AVCaptureConnection
    ) {
        guard !didReport,
              let obj = metadataObjects.first as? AVMetadataMachineReadableCodeObject,
              let value = obj.stringValue, !value.isEmpty else {
            return
        }
        didReport = true
        session.stopRunning()
        onFound?(value)
    }

    private func showErrorLabel(_ text: String) {
        let label = UILabel()
        label.text = text
        label.textColor = .white
        label.textAlignment = .center
        label.numberOfLines = 0
        label.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(label)
        NSLayoutConstraint.activate([
            label.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            label.centerYAnchor.constraint(equalTo: view.centerYAnchor),
            label.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 24),
            label.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -24),
        ])
    }
}
