import AVFoundation
import SwiftUI
import UIKit

@main
struct QRBatchKeyboardApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

struct ContentView: View {
    private let store = BarcodeSharedStore.shared

    @State private var channelInput: String = BarcodeSharedStore.shared.getChannelId()
    @State private var productCount: Int = BarcodeSharedStore.shared.getProductCount()
    @State private var queueCount: Int = BarcodeSharedStore.shared.loadExpandedQueue().count
    @State private var lastSyncLabel: String = BarcodeSharedStore.shared.getLastSyncLabel()
    @State private var statusText: String = "Sẵn sàng đồng bộ danh sách từ QRBatch Web"
    @State private var isSyncing: Bool = false
    @State private var showScanner: Bool = false
    @State private var copiedNotice: Bool = false

    @State private var testInput: String = ""
    @State private var testLogs: [String] = []

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    // Header Summary Card with Brand Logo Badge
                    VStack(alignment: .leading, spacing: 10) {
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
                                Text("QRBatch Máy bắn mã vạch")
                                    .font(.headline)
                                Text("Phiên bản v1.9.9 · Bàn phím iOS")
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                            }
                            Spacer()
                            Text(queueCount > 0 ? "\(queueCount) lượt" : "0 lượt")
                                .font(.system(.caption, design: .monospaced).bold())
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(Color.blue.opacity(0.14))
                                .foregroundColor(.blue)
                                .cornerRadius(8)
                        }

                        Divider()

                        HStack {
                            Label("\(productCount) sản phẩm", systemImage: "barcode.viewfinder")
                                .font(.subheadline.weight(.semibold))
                            Spacer()
                            Text("Đồng bộ: \(lastSyncLabel)")
                                .font(.caption.monospacedDigit())
                                .foregroundColor(.secondary)
                        }

                        Text(statusText)
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Firebase Channel Connection Card
                    VStack(alignment: .leading, spacing: 10) {
                        Text("1. Kết nối kênh đồng bộ (Firebase)")
                            .font(.subheadline.bold())

                        HStack(spacing: 8) {
                            TextField("Nhập hoặc dán mã kênh qrb_...", text: $channelInput)
                                .font(.system(.footnote, design: .monospaced))
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled(true)
                                .padding(10)
                                .background(Color(UIColor.systemBackground))
                                .cornerRadius(10)

                            Button {
                                showScanner = true
                            } label: {
                                Image(systemName: "qrcode.viewfinder")
                                    .font(.system(size: 18, weight: .semibold))
                                    .frame(width: 42, height: 42)
                                    .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                                    .foregroundColor(.white)
                                    .cornerRadius(10)
                            }
                        }

                        HStack(spacing: 8) {
                            Button {
                                syncNow()
                            } label: {
                                HStack {
                                    if isSyncing {
                                        ProgressView()
                                            .tint(.white)
                                    } else {
                                        Image(systemName: "arrow.triangle.2.circlepath")
                                    }
                                    Text(isSyncing ? "Đang đồng bộ..." : "Đồng bộ ngay")
                                        .fontWeight(.semibold)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(Color(red: 0.114, green: 0.306, blue: 0.847))
                                .foregroundColor(.white)
                                .cornerRadius(10)
                            }
                            .disabled(isSyncing)

                            Button {
                                let clean = store.extractChannelId(from: channelInput) ?? store.getChannelId()
                                if !clean.isEmpty {
                                    UIPasteboard.general.string = clean
                                    copiedNotice = true
                                    DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) {
                                        copiedNotice = false
                                    }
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
                    }
                    .padding(16)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Keyboard Setup Guide Card
                    VStack(alignment: .leading, spacing: 10) {
                        Text("2. Bật bàn phím bắn mã trên iPhone")
                            .font(.subheadline.bold())

                        VStack(alignment: .leading, spacing: 6) {
                            Text("• Vào Cài đặt → Cài đặt chung → Bàn phím → Bàn phím → Thêm bàn phím mới → chọn QRBatch Scanner.")
                            Text("• Chạm vào QRBatch Máy bắn mã → bật \"Cho phép truy cập đầy đủ\" để bàn phím đồng bộ được từ Firebase.")
                            Text("• Mở app kiểm kê → chạm ô nhập mã → giữ phím 🌐 chọn QRBatch Máy bắn mã → bấm ▶ Tự bắn.")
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
                            Text("3. Ô kiểm thử bắn mã ngay tại đây")
                                .font(.subheadline.bold())
                            Spacer()
                            if !testLogs.isEmpty {
                                Button("Xóa") {
                                    testLogs.removeAll()
                                }
                                .font(.caption.bold())
                            }
                        }

                        TextField("Chạm vào đây, chuyển sang bàn phím QRBatch và bấm Tự bắn...", text: $testInput)
                            .font(.system(.footnote, design: .monospaced))
                            .submitLabel(.done)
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
                    if let ch = store.extractChannelId(from: scanned) {
                        channelInput = ch
                        store.saveChannelId(ch)
                        syncNow()
                    } else {
                        statusText = "Mã QR không chứa mã kênh qrb_ hợp lệ."
                    }
                }
            }
            .onAppear {
                refreshLocalStats()
                if !channelInput.isEmpty && queueCount == 0 {
                    syncNow()
                }
            }
        }
        .navigationViewStyle(.stack)
    }

    private func refreshLocalStats() {
        productCount = store.getProductCount()
        queueCount = store.loadExpandedQueue().count
        lastSyncLabel = store.getLastSyncLabel()
    }

    private func syncNow() {
        guard let extracted = store.extractChannelId(from: channelInput) else {
            statusText = "Vui lòng nhập hoặc quét đúng mã kênh qrb_..."
            return
        }
        channelInput = extracted
        store.saveChannelId(extracted)
        isSyncing = true
        statusText = "Đang tải danh sách mã từ Firebase..."

        FirebaseSyncClient.fetchLatest(channelId: extracted) { res in
            isSyncing = false
            refreshLocalStats()
            statusText = res.message
        }
    }
}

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
