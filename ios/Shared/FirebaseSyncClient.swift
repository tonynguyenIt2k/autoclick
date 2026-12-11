import Foundation

struct FirebaseSyncResult {
    let success: Bool
    let productCount: Int
    let queueCount: Int
    let message: String
}

struct EmailAuthResult {
    let success: Bool
    let channelId: String
    let apkRepo: String
    let email: String
    let message: String
}

enum FirebaseSyncClient {
    private static let projectId = "stone-buttress-w98sv"
    private static let databaseId = "ai-studio-qrbatchtochymqrt-4579174c-266d-43cb-9fcc-008eaf0b8c19"
    private static let apiKey = "AIzaSyCRfRCOWuNHwZyMm45HzXPDIPXfjy3Xlu0"

    static func fetchLatest(channelId rawChannel: String? = nil, completion: @escaping (FirebaseSyncResult) -> Void) {
        let store = BarcodeSharedStore.shared
        let channel = (rawChannel ?? store.getChannelId()).trimmingCharacters(in: .whitespacesAndNewlines)
        guard store.isValidChannelId(channel) else {
            DispatchQueue.main.async {
                completion(
                    FirebaseSyncResult(
                        success: false,
                        productCount: store.getProductCount(),
                        queueCount: store.loadExpandedQueue().count,
                        message: "Chưa có mã kênh đồng bộ hợp lệ (qrb_...)."
                    )
                )
            }
            return
        }

        let encodedDb = databaseId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? databaseId
        let encodedCh = channel.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? channel
        let encodedKey = apiKey.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? apiKey
        let urlString = "https://firestore.googleapis.com/v1/projects/\(projectId)/databases/\(encodedDb)/documents/syncChannels/\(encodedCh)?key=\(encodedKey)"

        guard let url = URL(string: urlString) else {
            DispatchQueue.main.async {
                completion(FirebaseSyncResult(success: false, productCount: 0, queueCount: 0, message: "URL Firebase không hợp lệ."))
            }
            return
        }

        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        request.timeoutInterval = 10
        request.setValue("application/json", forHTTPHeaderField: "Accept")

        URLSession.shared.dataTask(with: request) { data, response, error in
            if let error = error {
                DispatchQueue.main.async {
                    completion(
                        FirebaseSyncResult(
                            success: false,
                            productCount: store.getProductCount(),
                            queueCount: store.loadExpandedQueue().count,
                            message: "Lỗi mạng: \(error.localizedDescription)"
                        )
                    )
                }
                return
            }

            let statusCode = (response as? HTTPURLResponse)?.statusCode ?? 0
            if statusCode == 404 {
                DispatchQueue.main.async {
                    completion(
                        FirebaseSyncResult(
                            success: false,
                            productCount: store.getProductCount(),
                            queueCount: store.loadExpandedQueue().count,
                            message: "Chưa thấy kênh này trên Firebase. Hãy mở QRBatch Web và bấm đồng bộ."
                        )
                    )
                }
                return
            }
            guard (200...299).contains(statusCode),
                  let data = data,
                  let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let fields = root["fields"] as? [String: Any] else {
                DispatchQueue.main.async {
                    completion(
                        FirebaseSyncResult(
                            success: false,
                            productCount: store.getProductCount(),
                            queueCount: store.loadExpandedQueue().count,
                            message: "Không đọc được Firebase (HTTP \(statusCode))."
                        )
                    )
                }
                return
            }

            var parsedItems: [ProductBarcodeItem] = []
            let itemsArrayObj = (fields["items"] as? [String: Any])?["arrayValue"] as? [String: Any]
            if let values = itemsArrayObj?["values"] as? [[String: Any]] {
                for entry in values {
                    guard let mapVal = entry["mapValue"] as? [String: Any],
                          let itemFields = mapVal["fields"] as? [String: Any] else { continue }
                    let code = readString(itemFields, "code", "").trimmingCharacters(in: .whitespacesAndNewlines)
                    guard !code.isEmpty else { continue }
                    let qty = max(1, readInt(itemFields, "quantity", 1))
                    let name = readString(itemFields, "name", "").trimmingCharacters(in: .whitespacesAndNewlines)
                    parsedItems.append(ProductBarcodeItem(code: code, quantity: qty, name: name))
                }
            }

            let rowStep = max(1, readInt(fields, "rowStep", 1))
            let qtyStep = max(1, readInt(fields, "qtyStep", 1))
            let repeatByQty = readBool(fields, "repeatByQuantity", true)

            let runnerFields = ((fields["runnerConfig"] as? [String: Any])?["mapValue"] as? [String: Any])?["fields"] as? [String: Any]
            let formatMode = runnerFields.map { readString($0, "formatMode", "code_only") } ?? "code_only"
            let delimiter = runnerFields.map { readString($0, "delimiter", "|") } ?? "|"

            store.saveChannelId(channel)
            if !parsedItems.isEmpty || itemsArrayObj != nil {
                store.saveSyncedItems(
                    items: parsedItems,
                    rowStep: rowStep,
                    qtyStep: qtyStep,
                    repeatByQuantity: repeatByQty,
                    formatMode: formatMode,
                    delimiter: delimiter
                )
            }

            let queueCount = store.loadExpandedQueue().count
            let prodCount = store.getProductCount()
            DispatchQueue.main.async {
                completion(
                    FirebaseSyncResult(
                        success: true,
                        productCount: prodCount,
                        queueCount: queueCount,
                        message: "Đã đồng bộ \(prodCount) sản phẩm · \(queueCount) lượt bắn"
                    )
                )
            }
        }.resume()
    }

    // MARK: Email / Password Firebase Auth + Workspace Sync Channel
    static func authenticateWithEmailPassword(
        email: String,
        password: String,
        isSignUp: Bool,
        completion: @escaping (EmailAuthResult) -> Void
    ) {
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        let encodedKey = apiKey.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? apiKey
        let endpoint = isSignUp ? "signUp" : "signInWithPassword"
        let urlStr = "https://identitytoolkit.googleapis.com/v1/accounts:\(endpoint)?key=\(encodedKey)"

        guard let url = URL(string: urlStr) else {
            DispatchQueue.main.async {
                completion(EmailAuthResult(success: false, channelId: "", apkRepo: "", email: cleanEmail, message: "URL xác thực không hợp lệ."))
            }
            return
        }

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.timeoutInterval = 10
        req.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.setValue("application/json", forHTTPHeaderField: "Accept")
        let payload: [String: Any] = [
            "email": cleanEmail,
            "password": password,
            "returnSecureToken": true,
        ]
        req.httpBody = try? JSONSerialization.data(withJSONObject: payload)

        URLSession.shared.dataTask(with: req) { data, response, error in
            if let error = error {
                DispatchQueue.main.async {
                    completion(EmailAuthResult(success: false, channelId: "", apkRepo: "", email: cleanEmail, message: "Lỗi kết nối mạng: \(error.localizedDescription)"))
                }
                return
            }

            let statusCode = (response as? HTTPURLResponse)?.statusCode ?? 0
            let json = data.flatMap { try? JSONSerialization.jsonObject(with: $0) as? [String: Any] } ?? [:]

            guard (200...299).contains(statusCode) else {
                let rawErr = ((json["error"] as? [String: Any])?["message"] as? String) ?? ""
                DispatchQueue.main.async {
                    completion(EmailAuthResult(success: false, channelId: "", apkRepo: "", email: cleanEmail, message: mapFirebaseAuthError(rawErr, isSignUp: isSignUp)))
                }
                return
            }

            let idToken = (json["idToken"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let uid = (json["localId"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let signedEmail = ((json["email"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)).flatMap { $0.isEmpty ? nil : $0 } ?? cleanEmail

            guard !idToken.isEmpty, !uid.isEmpty else {
                DispatchQueue.main.async {
                    completion(EmailAuthResult(success: false, channelId: "", apkRepo: "", email: signedEmail, message: "Không nhận được phiên xác thực từ Firebase."))
                }
                return
            }

            fetchOrCreateWorkspaceChannel(uid: uid, idToken: idToken, email: signedEmail, completion: completion)
        }.resume()
    }

    private static func fetchOrCreateWorkspaceChannel(
        uid: String,
        idToken: String,
        email: String,
        completion: @escaping (EmailAuthResult) -> Void
    ) {
        let store = BarcodeSharedStore.shared
        let defaultRepo = store.getGithubRepo()
        let encodedDb = databaseId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? databaseId
        let encodedUid = uid.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? uid
        let encodedKey = apiKey.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? apiKey
        let getUrlStr = "https://firestore.googleapis.com/v1/projects/\(projectId)/databases/\(encodedDb)/documents/workspaces/\(encodedUid)?key=\(encodedKey)"

        guard let getUrl = URL(string: getUrlStr) else {
            DispatchQueue.main.async {
                completion(EmailAuthResult(success: false, channelId: "", apkRepo: defaultRepo, email: email, message: "URL workspace không hợp lệ."))
            }
            return
        }

        var req = URLRequest(url: getUrl)
        req.httpMethod = "GET"
        req.timeoutInterval = 10
        req.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        req.setValue("application/json", forHTTPHeaderField: "Accept")

        URLSession.shared.dataTask(with: req) { data, response, error in
            if let error = error {
                DispatchQueue.main.async {
                    completion(EmailAuthResult(success: false, channelId: "", apkRepo: defaultRepo, email: email, message: "Lỗi tải dữ liệu tài khoản: \(error.localizedDescription)"))
                }
                return
            }

            let statusCode = (response as? HTTPURLResponse)?.statusCode ?? 0
            if statusCode == 200,
               let data = data,
               let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let fields = root["fields"] as? [String: Any] {
                let existingChannel = readString(fields, "syncChannelId", "")
                let existingRepo = readString(fields, "apkRepo", defaultRepo)
                if store.isValidChannelId(existingChannel) {
                    DispatchQueue.main.async {
                        completion(EmailAuthResult(success: true, channelId: existingChannel, apkRepo: existingRepo, email: email, message: "Đăng nhập thành công!"))
                    }
                    return
                }
            } else if statusCode != 404 {
                DispatchQueue.main.async {
                    completion(EmailAuthResult(success: false, channelId: "", apkRepo: defaultRepo, email: email, message: "Không thể tải không gian đồng bộ (HTTP \(statusCode))."))
                }
                return
            }

            // Brand-new account: create /workspaces/{uid} and /syncChannels/{newChannelId}
            let newChannel = generateRandomChannelId()
            createInitialWorkspaceAndChannel(uid: uid, idToken: idToken, email: email, channelId: newChannel, apkRepo: defaultRepo, completion: completion)
        }.resume()
    }

    private static func createInitialWorkspaceAndChannel(
        uid: String,
        idToken: String,
        email: String,
        channelId: String,
        apkRepo: String,
        completion: @escaping (EmailAuthResult) -> Void
    ) {
        let encodedDb = databaseId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? databaseId
        let encodedKey = apiKey.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? apiKey
        let commitUrlStr = "https://firestore.googleapis.com/v1/projects/\(projectId)/databases/\(encodedDb)/documents:commit?key=\(encodedKey)"

        guard let commitUrl = URL(string: commitUrlStr) else {
            DispatchQueue.main.async {
                completion(EmailAuthResult(success: false, channelId: "", apkRepo: apkRepo, email: email, message: "URL khởi tạo không hợp lệ."))
            }
            return
        }

        let defaultPoint: [String: Any] = [
            "mapValue": [
                "fields": [
                    "id": ["stringValue": "tap-default-1"],
                    "label": ["stringValue": "Nút Xác nhận"],
                    "xPercent": ["doubleValue": 50.0],
                    "yPercent": ["doubleValue": 86.0],
                    "holdMs": ["integerValue": "60"],
                    "afterDelayMs": ["integerValue": "0"],
                ]
            ]
        ]

        let runnerConfig: [String: Any] = [
            "mapValue": [
                "fields": [
                    "intervalMs": ["integerValue": "1200"],
                    "formatMode": ["stringValue": "code_only"],
                    "delimiter": ["stringValue": "|"],
                    "qrSize": ["integerValue": "280"],
                ]
            ]
        ]

        let autoClickProfile: [String: Any] = [
            "mapValue": [
                "fields": [
                    "screenWidth": ["integerValue": "1080"],
                    "screenHeight": ["integerValue": "2400"],
                    "syncWithQr": ["booleanValue": true],
                    "customIntervalMs": ["integerValue": "1200"],
                    "customTotalClicks": ["integerValue": "10"],
                    "startDelayMs": ["integerValue": "3000"],
                    "offsetAfterQrMs": ["integerValue": "200"],
                    "randomJitterPx": ["integerValue": "0"],
                    "points": ["arrayValue": ["values": [defaultPoint]]],
                ]
            ]
        ]

        let workspaceFields: [String: Any] = [
            "syncChannelId": ["stringValue": channelId],
            "apkRepo": ["stringValue": apkRepo],
            "items": ["arrayValue": ["values": []]],
            "rowStep": ["integerValue": "1"],
            "qtyStep": ["integerValue": "1"],
            "repeatByQuantity": ["booleanValue": true],
            "runnerConfig": runnerConfig,
            "autoClickProfile": autoClickProfile,
        ]

        let channelFields: [String: Any] = [
            "ownerUid": ["stringValue": uid],
            "apkRepo": ["stringValue": apkRepo],
            "items": ["arrayValue": ["values": []]],
            "rowStep": ["integerValue": "1"],
            "qtyStep": ["integerValue": "1"],
            "repeatByQuantity": ["booleanValue": true],
            "runnerConfig": runnerConfig,
            "autoClickProfile": autoClickProfile,
        ]

        let timeTransform: [[String: Any]] = [
            ["fieldPath": "updatedAt", "setToServerValue": "REQUEST_TIME"]
        ]

        let writes: [[String: Any]] = [
            [
                "update": [
                    "name": "projects/\(projectId)/databases/\(databaseId)/documents/workspaces/\(uid)",
                    "fields": workspaceFields,
                ],
                "updateTransforms": timeTransform,
            ],
            [
                "update": [
                    "name": "projects/\(projectId)/databases/\(databaseId)/documents/syncChannels/\(channelId)",
                    "fields": channelFields,
                ],
                "updateTransforms": timeTransform,
            ],
        ]

        var req = URLRequest(url: commitUrl)
        req.httpMethod = "POST"
        req.timeoutInterval = 10
        req.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        req.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONSerialization.data(withJSONObject: ["writes": writes])

        URLSession.shared.dataTask(with: req) { _, response, error in
            if let error = error {
                DispatchQueue.main.async {
                    completion(EmailAuthResult(success: false, channelId: "", apkRepo: apkRepo, email: email, message: "Lỗi tạo kênh đồng bộ: \(error.localizedDescription)"))
                }
                return
            }
            let code = (response as? HTTPURLResponse)?.statusCode ?? 0
            if (200...299).contains(code) {
                DispatchQueue.main.async {
                    completion(EmailAuthResult(success: true, channelId: channelId, apkRepo: apkRepo, email: email, message: "Tạo tài khoản và kênh đồng bộ thành công!"))
                }
            } else {
                DispatchQueue.main.async {
                    completion(EmailAuthResult(success: false, channelId: "", apkRepo: apkRepo, email: email, message: "Không thể khởi tạo kênh đồng bộ (HTTP \(code))."))
                }
            }
        }.resume()
    }

    // MARK: Approve Web QR Login Session
    static func approveWebQrLogin(
        sessionId: String,
        accountLabel: String,
        apkRepo: String,
        completion: @escaping (Bool, String) -> Void
    ) {
        let store = BarcodeSharedStore.shared
        let channelId = store.getChannelId()
        guard store.isValidChannelId(channelId) else {
            DispatchQueue.main.async {
                completion(false, "Ứng dụng chưa có mã kênh đồng bộ hợp lệ.")
            }
            return
        }

        let encodedDb = databaseId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? databaseId
        let encodedKey = apiKey.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? apiKey
        let urlStr = "https://firestore.googleapis.com/v1/projects/\(projectId)/databases/\(encodedDb)/documents:commit?key=\(encodedKey)"

        guard let url = URL(string: urlStr) else {
            DispatchQueue.main.async { completion(false, "URL không hợp lệ.") }
            return
        }

        let cleanLabel = accountLabel.trimmingCharacters(in: .whitespacesAndNewlines)
        let safeLabel = cleanLabel.isEmpty ? "QRBatch iPhone" : String(cleanLabel.prefix(80))
        let safeRepo = String(apkRepo.trimmingCharacters(in: .whitespacesAndNewlines).prefix(120))

        let writeObj: [String: Any] = [
            "update": [
                "name": "projects/\(projectId)/databases/\(databaseId)/documents/qrLoginSessions/\(sessionId)",
                "fields": [
                    "channelId": ["stringValue": channelId],
                    "accountLabel": ["stringValue": safeLabel],
                    "apkRepo": ["stringValue": safeRepo],
                    "status": ["stringValue": "approved"],
                ],
            ],
            "updateTransforms": [
                ["fieldPath": "createdAt", "setToServerValue": "REQUEST_TIME"]
            ],
            "currentDocument": ["exists": false],
        ]

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.timeoutInterval = 10
        req.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONSerialization.data(withJSONObject: ["writes": [writeObj]])

        URLSession.shared.dataTask(with: req) { _, response, error in
            if let error = error {
                DispatchQueue.main.async {
                    completion(false, "Lỗi kết nối mạng: \(error.localizedDescription)")
                }
                return
            }
            let code = (response as? HTTPURLResponse)?.statusCode ?? 0
            DispatchQueue.main.async {
                if (200...299).contains(code) {
                    completion(true, "Đã xác nhận đăng nhập trên Web QRBatch thành công!")
                } else if code == 400 || code == 409 {
                    completion(false, "Mã QR trên Web đã được dùng hoặc hết hạn. Hãy tạo mã mới trên Web.")
                } else if code == 403 {
                    completion(false, "Kênh đồng bộ chưa tồn tại trên Firebase.")
                } else {
                    completion(false, "Không thể phê duyệt đăng nhập Web (HTTP \(code)).")
                }
            }
        }.resume()
    }

    // MARK: Cross-Device Live Check Progress (/syncChannels/{channelId}/live/progress)
    struct RemoteCheckProgress {
        let cursorIndex: Int
        let totalSteps: Int
        let status: String
        let lastCode: String
        let updatedByLabel: String
        let updatedBySource: String
    }

    static func pushCheckProgress(
        cursorIndex: Int,
        totalSteps: Int,
        status: String,
        lastCode: String = ""
    ) {
        let store = BarcodeSharedStore.shared
        let channelId = store.getChannelId().trimmingCharacters(in: .whitespacesAndNewlines)
        guard store.isValidChannelId(channelId) else { return }

        let encodedDb = databaseId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? databaseId
        let encodedKey = apiKey.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? apiKey
        let urlStr = "https://firestore.googleapis.com/v1/projects/\(projectId)/databases/\(encodedDb)/documents:commit?key=\(encodedKey)"
        guard let url = URL(string: urlStr) else { return }

        let rawLabel = store.getAccountLabel().trimmingCharacters(in: .whitespacesAndNewlines)
        let safeLabel = rawLabel.isEmpty ? "iPhone" : String(rawLabel.prefix(80))
        let safeStatus: String
        switch status {
        case "idle", "running", "paused", "completed":
            safeStatus = status
        default:
            safeStatus = "paused"
        }
        let safeCursor = min(max(0, cursorIndex), 100000)
        let safeTotal = min(max(0, totalSteps), 100000)
        let safeCode = String(lastCode.trimmingCharacters(in: .whitespacesAndNewlines).prefix(200))

        let writeObj: [String: Any] = [
            "update": [
                "name": "projects/\(projectId)/databases/\(databaseId)/documents/syncChannels/\(channelId)/live/progress",
                "fields": [
                    "cursorIndex": ["integerValue": String(safeCursor)],
                    "totalSteps": ["integerValue": String(safeTotal)],
                    "status": ["stringValue": safeStatus],
                    "lastCode": ["stringValue": safeCode],
                    "updatedByLabel": ["stringValue": safeLabel],
                    "updatedBySource": ["stringValue": "ios"],
                ],
            ],
            "updateTransforms": [
                ["fieldPath": "updatedAt", "setToServerValue": "REQUEST_TIME"]
            ],
        ]

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.timeoutInterval = 4
        req.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONSerialization.data(withJSONObject: ["writes": [writeObj]])
        URLSession.shared.dataTask(with: req) { _, _, _ in }.resume()
    }

    static func fetchCheckProgress(completion: @escaping (RemoteCheckProgress?) -> Void) {
        let store = BarcodeSharedStore.shared
        let channelId = store.getChannelId().trimmingCharacters(in: .whitespacesAndNewlines)
        guard store.isValidChannelId(channelId) else {
            DispatchQueue.main.async { completion(nil) }
            return
        }

        let encodedDb = databaseId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? databaseId
        let encodedCh = channelId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? channelId
        let encodedKey = apiKey.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? apiKey
        let urlStr = "https://firestore.googleapis.com/v1/projects/\(projectId)/databases/\(encodedDb)/documents/syncChannels/\(encodedCh)/live/progress?key=\(encodedKey)"
        guard let url = URL(string: urlStr) else {
            DispatchQueue.main.async { completion(nil) }
            return
        }

        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.timeoutInterval = 4
        req.setValue("application/json", forHTTPHeaderField: "Accept")

        URLSession.shared.dataTask(with: req) { data, response, _ in
            let code = (response as? HTTPURLResponse)?.statusCode ?? 0
            guard (200...299).contains(code),
                  let data = data,
                  let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let fields = root["fields"] as? [String: Any] else {
                DispatchQueue.main.async { completion(nil) }
                return
            }
            let progress = RemoteCheckProgress(
                cursorIndex: max(0, readInt(fields, "cursorIndex", 0)),
                totalSteps: max(0, readInt(fields, "totalSteps", 0)),
                status: readString(fields, "status", "paused"),
                lastCode: readString(fields, "lastCode", ""),
                updatedByLabel: readString(fields, "updatedByLabel", "Thiết bị khác"),
                updatedBySource: readString(fields, "updatedBySource", "web")
            )
            DispatchQueue.main.async { completion(progress) }
        }.resume()
    }

    private static func generateRandomChannelId() -> String {
        let chars = Array("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789")
        var result = "qrb_"
        for _ in 0..<24 {
            result.append(chars[Int.random(in: 0..<chars.count)])
        }
        return result
    }

    private static func mapFirebaseAuthError(_ rawCode: String, isSignUp: Bool) -> String {
        let code = rawCode.uppercased()
        if code.contains("INVALID_LOGIN_CREDENTIALS") || code.contains("EMAIL_NOT_FOUND") || code.contains("INVALID_PASSWORD") {
            return "Email hoặc mật khẩu không chính xác."
        }
        if code.contains("EMAIL_EXISTS") {
            return "Email này đã được đăng ký. Hãy chuyển sang tab Đăng nhập."
        }
        if code.contains("WEAK_PASSWORD") {
            return "Mật khẩu quá yếu. Vui lòng nhập tối thiểu 6 ký tự."
        }
        if code.contains("INVALID_EMAIL") {
            return "Địa chỉ email không hợp lệ."
        }
        if code.contains("TOO_MANY_ATTEMPTS") {
            return "Thử quá nhiều lần. Vui lòng đợi ít phút rồi thử lại."
        }
        if code.contains("USER_DISABLED") {
            return "Tài khoản này đã bị vô hiệu hóa."
        }
        if !rawCode.isEmpty {
            return (isSignUp ? "Đăng ký thất bại: " : "Đăng nhập thất bại: ") + rawCode
        }
        return isSignUp ? "Không thể tạo tài khoản. Vui lòng thử lại." : "Không thể đăng nhập. Vui lòng thử lại."
    }

    private static func readString(_ fields: [String: Any], _ key: String, _ fallback: String) -> String {
        guard let obj = fields[key] as? [String: Any],
              let val = obj["stringValue"] as? String, !val.isEmpty else {
            return fallback
        }
        return val
    }

    private static func readInt(_ fields: [String: Any], _ key: String, _ fallback: Int) -> Int {
        guard let obj = fields[key] as? [String: Any] else { return fallback }
        if let str = obj["integerValue"] as? String, let parsed = Int(str) {
            return parsed
        }
        if let num = obj["integerValue"] as? Int {
            return num
        }
        if let dbl = obj["doubleValue"] as? Double {
            return Int(dbl)
        }
        return fallback
    }

    private static func readBool(_ fields: [String: Any], _ key: String, _ fallback: Bool) -> Bool {
        guard let obj = fields[key] as? [String: Any],
              let val = obj["booleanValue"] as? Bool else {
            return fallback
        }
        return val
    }
}
