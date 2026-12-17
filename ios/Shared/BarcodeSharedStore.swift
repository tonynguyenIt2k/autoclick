import Foundation
import Security

struct ProductBarcodeItem: Codable, Equatable {
    let code: String
    let quantity: Int
    let name: String
}

struct ScanStepEntry: Equatable {
    let code: String
    let rawCode: String
    let name: String
    let seq: Int
    let totalForProduct: Int
}

struct QrAccountPayload: Equatable {
    let channelId: String
    let githubRepo: String
    let accountLabel: String
    let provider: String
    let ownerSecret: String
}

struct SessionJoinPayload: Equatable {
    let channelId: String
    let sessionId: String
    let sessionName: String
    let ownerName: String
    let githubRepo: String
}

private struct SharedBridgeSnapshot: Codable {
    var updatedAt: Double
    var channelId: String
    var itemsJson: String
    var itemsTruncated: Bool
    var rowStep: Int
    var qtyStep: Int
    var repeatByQty: Bool
    var formatMode: String
    var delimiter: String
    var signature: String
    var cursor: Int
    var intervalMs: Int
    var submitMode: String
    var themeMode: String
    var lastSyncTime: String
    var loggedIn: Bool
    var accountLabel: String
    var authProvider: String
    var githubRepo: String
    var joinedSessionActive: Bool
    var joinedSessionId: String
    var joinedSessionName: String
    var joinedSessionOwner: String
    var autoFireResumeUntil: Double
}

enum BarcodeSubmitMode: String, CaseIterable {
    case enter = "enter"
    case tab = "tab"
    case none = "none"

    var shortLabel: String {
        switch self {
        case .enter: return "Enter"
        case .tab: return "Tab"
        case .none: return "Enter"
        }
    }

    var isActive: Bool {
        return self != .none
    }

    var descriptionText: String {
        switch self {
        case .enter: return "Chế độ gửi: Tự động kèm Enter (\n)"
        case .tab: return "Chế độ gửi: Tự động kèm Tab (\t)"
        case .none: return "Chế độ gửi: Chỉ dán mã (tắt Enter)"
        }
    }
}

enum KeyboardThemeMode: String, CaseIterable {
    case system = "system"
    case light = "light"
    case dark = "dark"

    var label: String {
        switch self {
        case .system: return "Hệ thống"
        case .light: return "Sáng"
        case .dark: return "Tối"
        }
    }

    var symbolName: String {
        switch self {
        case .system: return "circle.lefthalf.filled"
        case .light: return "sun.max.fill"
        case .dark: return "moon.fill"
        }
    }

    var statusLabel: String {
        switch self {
        case .system: return "Giao diện: Tự động theo hệ thống"
        case .light: return "Giao diện: Chế độ Sáng"
        case .dark: return "Giao diện: Chế độ Tối"
        }
    }

    func next() -> KeyboardThemeMode {
        switch self {
        case .system: return .light
        case .light: return .dark
        case .dark: return .system
        }
    }
}

final class BarcodeSharedStore {
    static let shared = BarcodeSharedStore()

    static let appGroupId = "group.com.qrbatch.keyboard"
    static let defaultChannelId = ""
    static let defaultGithubRepo = "tonynguyenit2k/autoclick"
    static let defaultWebAppUrl = "https://ais-pre-fcsmxjaum4qqcebmo3hzva-816846408329.asia-southeast1.run.app"
    static let currentVersionName = "1.10.15"

    private let keyChannelId = "qrbatch_channel_id"
    private let keyItemsJson = "qrbatch_items_json"
    private let keyRowStep = "qrbatch_row_step"
    private let keyQtyStep = "qrbatch_qty_step"
    private let keyRepeatByQty = "qrbatch_repeat_by_qty"
    private let keyFormatMode = "qrbatch_format_mode"
    private let keyDelimiter = "qrbatch_delimiter"
    private let keySignature = "qrbatch_queue_signature"
    private let keyCursor = "qrbatch_cursor_index"
    private let keyIntervalMs = "qrbatch_fire_interval_ms"
    private let keySubmitMode = "qrbatch_submit_mode"
    private let keyThemeMode = "qrbatch_theme_mode"
    private let keyLastSyncTime = "qrbatch_last_sync_time"
    private let keyBridgeUpdatedAt = "qrbatch_bridge_updated_at"

    // Account & onboarding keys
    private let keyLoggedIn = "qrbatch_logged_in"
    private let keyAccountLabel = "qrbatch_account_label"
    private let keyAuthProvider = "qrbatch_auth_provider"
    private let keyGithubRepo = "qrbatch_github_repo"
    private let keyHasSeenWelcome = "qrbatch_has_seen_welcome"
    private let keyOwnerSecret = "qrbatch_owner_secret"

    // Joined shared check session keys
    private let keyPersonalChannelId = "qrbatch_personal_channel_id"
    private let keyPersonalGithubRepo = "qrbatch_personal_github_repo"
    private let keyJoinedSessionActive = "qrbatch_joined_session_active"
    private let keyJoinedSessionId = "qrbatch_joined_session_id"
    private let keyJoinedSessionName = "qrbatch_joined_session_name"
    private let keyJoinedSessionOwner = "qrbatch_joined_session_owner"

    private let keyAutoFireResumeUntil = "qrbatch_autofire_resume_until"

    private let keychainService = "com.qrbatch.keyboard.bridge"
    private let keychainAccount = "shared_state_v1"
    private let bridgeFileName = "qrbatch_shared_bridge_v1.json"
    private let localItemsFileName = "qrbatch_local_items_v1.json"

    private let resolvedAppGroupId: String?
    private let resolvedContainerURL: URL?
    private let keychainAccessGroups: [String]
    private var keychainBridgeWorking: Bool = false
    private let itemsLock = NSLock()
    private var cachedItems: [ProductBarcodeItem]? = nil

    private init() {
        let entitlements = Self.parseEmbeddedProvisioningEntitlements()
        let baseBundleId = Self.resolveBaseBundleId()

        // Discover Team ID from embedded.mobileprovision OR via Keychain default access group probe
        var teamPrefix = ""
        if let teamId = entitlements?["com.apple.developer.team-identifier"] as? String, !teamId.isEmpty {
            teamPrefix = teamId + "."
        } else if let appId = entitlements?["application-identifier"] as? String,
                  let dotIdx = appId.firstIndex(of: ".") {
            teamPrefix = String(appId[...dotIdx])
        }
        if teamPrefix.isEmpty, let probedPrefix = Self.probeKeychainTeamPrefix() {
            teamPrefix = probedPrefix
        }
        let cleanTeamId = teamPrefix.hasSuffix(".") ? String(teamPrefix.dropLast()) : teamPrefix

        // 1. Discover valid App Group container dynamically (supports AltStore, SideStore, ESign, Sideloadly, Xcode)
        var groupCandidates: [String] = []
        if let profileGroups = entitlements?["com.apple.security.application-groups"] as? [String] {
            for g in profileGroups where !g.isEmpty && !groupCandidates.contains(g) {
                groupCandidates.append(g)
            }
        }
        let derivedGroup = "group." + baseBundleId
        if !groupCandidates.contains(derivedGroup) {
            groupCandidates.append(derivedGroup)
        }
        if !cleanTeamId.isEmpty {
            let altGroup1 = "group." + baseBundleId + "." + cleanTeamId
            let altGroup2 = Self.appGroupId + "." + cleanTeamId
            if !groupCandidates.contains(altGroup1) { groupCandidates.append(altGroup1) }
            if !groupCandidates.contains(altGroup2) { groupCandidates.append(altGroup2) }
        }
        if !groupCandidates.contains(Self.appGroupId) {
            groupCandidates.append(Self.appGroupId)
        }

        var foundGroupId: String? = nil
        var foundContainerURL: URL? = nil
        for candidate in groupCandidates {
            if let url = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: candidate) {
                foundGroupId = candidate
                foundContainerURL = url
                break
            }
        }
        self.resolvedAppGroupId = foundGroupId
        self.resolvedContainerURL = foundContainerURL

        // 2. Discover shared Keychain Access Groups (works on signers that strip App Groups)
        var kcCandidates: [String] = []
        if let kcGroups = entitlements?["keychain-access-groups"] as? [String] {
            for entry in kcGroups {
                let clean = entry.trimmingCharacters(in: .whitespacesAndNewlines)
                if clean.hasSuffix(".*") {
                    let prefix = String(clean.dropLast())
                    let shared1 = prefix + "qrbatch.shared"
                    let shared2 = prefix + baseBundleId
                    if !kcCandidates.contains(shared1) { kcCandidates.append(shared1) }
                    if !kcCandidates.contains(shared2) { kcCandidates.append(shared2) }
                } else if !clean.isEmpty && !kcCandidates.contains(clean) {
                    kcCandidates.append(clean)
                }
            }
        }
        if !teamPrefix.isEmpty {
            let fallback1 = teamPrefix + "qrbatch.shared"
            let fallback2 = teamPrefix + baseBundleId
            if !kcCandidates.contains(fallback1) { kcCandidates.append(fallback1) }
            if !kcCandidates.contains(fallback2) { kcCandidates.append(fallback2) }
        }
        self.keychainAccessGroups = kcCandidates

        pullSharedBridge()
    }

    private static func probeKeychainTeamPrefix() -> String? {
        let probeService = "com.qrbatch.keyboard.teamprobe"
        let probeAccount = "probe"
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: probeService,
            kSecAttrAccount as String: probeAccount,
            kSecReturnAttributes as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: CFTypeRef?
        var status = SecItemCopyMatching(query as CFDictionary, &result)
        if status == errSecItemNotFound {
            let addQuery: [String: Any] = [
                kSecClass as String: kSecClassGenericPassword,
                kSecAttrService as String: probeService,
                kSecAttrAccount as String: probeAccount,
                kSecValueData as String: Data("1".utf8),
                kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlock,
                kSecReturnAttributes as String: true
            ]
            status = SecItemAdd(addQuery as CFDictionary, &result)
        }
        guard status == errSecSuccess,
              let attrs = result as? [String: Any],
              let accessGroup = attrs[kSecAttrAccessGroup as String] as? String,
              let dotIdx = accessGroup.firstIndex(of: ".") else {
            return nil
        }
        let prefix = String(accessGroup[...dotIdx])
        return prefix.count >= 6 ? prefix : nil
    }

    private static func resolveBaseBundleId() -> String {
        let rawId = Bundle.main.bundleIdentifier ?? "com.qrbatch.keyboard"
        if Bundle.main.bundleURL.pathExtension.lowercased() == "appex" {
            let parts = rawId.split(separator: ".")
            if parts.count > 1 {
                return parts.dropLast().joined(separator: ".")
            }
        }
        return rawId
    }

    private static func parseEmbeddedProvisioningEntitlements() -> [String: Any]? {
        guard let url = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision"),
              let data = try? Data(contentsOf: url),
              let startToken = "<plist".data(using: .utf8),
              let endToken = "</plist>".data(using: .utf8),
              let startRange = data.range(of: startToken),
              let endRange = data.range(of: endToken, options: [], in: startRange.lowerBound..<data.endIndex) else {
            return nil
        }
        let plistData = data.subdata(in: startRange.lowerBound..<endRange.upperBound)
        guard let root = try? PropertyListSerialization.propertyList(from: plistData, options: [], format: nil) as? [String: Any],
              let entitlements = root["Entitlements"] as? [String: Any] else {
            return nil
        }
        return entitlements
    }

    private func localItemsFileURL() -> URL? {
        guard let dir = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first else {
            return nil
        }
        return dir.appendingPathComponent(localItemsFileName)
    }

    func hasSharedContainer() -> Bool {
        return resolvedContainerURL != nil
    }

    func hasSharedBridge() -> Bool {
        return resolvedContainerURL != nil || keychainBridgeWorking
    }

    private var stores: [UserDefaults] {
        var list: [UserDefaults] = []
        if let activeGroup = resolvedAppGroupId,
           resolvedContainerURL != nil,
           let groupDefaults = UserDefaults(suiteName: activeGroup) {
            list.append(groupDefaults)
        }
        list.append(UserDefaults.standard)
        return list
    }

    private func readString(_ key: String) -> String? {
        for store in stores {
            if let value = store.string(forKey: key), !value.isEmpty {
                return value
            }
        }
        return nil
    }

    private func readBool(_ key: String) -> Bool {
        for store in stores {
            if store.object(forKey: key) != nil {
                return store.bool(forKey: key)
            }
        }
        return false
    }

    private func readInt(_ key: String, defaultValue: Int) -> Int {
        for store in stores {
            if store.object(forKey: key) != nil {
                return store.integer(forKey: key)
            }
        }
        return defaultValue
    }

    private func readDouble(_ key: String) -> Double {
        for store in stores {
            if store.object(forKey: key) != nil {
                return store.double(forKey: key)
            }
        }
        return 0
    }

    private func writeToAll(syncBridge: Bool = true, _ block: (UserDefaults) -> Void) {
        let nowTs = Date().timeIntervalSince1970
        for store in stores {
            block(store)
            if syncBridge {
                store.set(nowTs, forKey: keyBridgeUpdatedAt)
            }
            store.synchronize()
        }
        if syncBridge {
            pushSharedBridge(timestamp: nowTs)
        }
    }

    private func buildSnapshot(timestamp: Double, forKeychain: Bool) -> SharedBridgeSnapshot {
        let rawItems = readString(keyItemsJson) ?? ""
        let truncate = forKeychain && rawItems.utf8.count > 42000
        return SharedBridgeSnapshot(
            updatedAt: timestamp,
            channelId: readString(keyChannelId) ?? "",
            itemsJson: truncate ? "" : rawItems,
            itemsTruncated: truncate,
            rowStep: max(1, readInt(keyRowStep, defaultValue: 1)),
            qtyStep: max(1, readInt(keyQtyStep, defaultValue: 1)),
            repeatByQty: stores.first?.object(forKey: keyRepeatByQty) as? Bool ?? true,
            formatMode: readString(keyFormatMode) ?? "code_only",
            delimiter: readString(keyDelimiter) ?? "|",
            signature: readString(keySignature) ?? "",
            cursor: max(0, readInt(keyCursor, defaultValue: 0)),
            intervalMs: getFireIntervalMs(),
            submitMode: getSubmitMode().rawValue,
            themeMode: getThemeMode().rawValue,
            lastSyncTime: readString(keyLastSyncTime) ?? "",
            loggedIn: readBool(keyLoggedIn),
            accountLabel: readString(keyAccountLabel) ?? "",
            authProvider: readString(keyAuthProvider) ?? "qr",
            githubRepo: readString(keyGithubRepo) ?? "",
            joinedSessionActive: readBool(keyJoinedSessionActive),
            joinedSessionId: readString(keyJoinedSessionId) ?? "",
            joinedSessionName: readString(keyJoinedSessionName) ?? "",
            joinedSessionOwner: readString(keyJoinedSessionOwner) ?? "",
            autoFireResumeUntil: readDouble(keyAutoFireResumeUntil)
        )
    }

    func pushSharedBridge(timestamp: Double = Date().timeIntervalSince1970) {
        if let container = resolvedContainerURL {
            let fullSnapshot = buildSnapshot(timestamp: timestamp, forKeychain: false)
            if let data = try? JSONEncoder().encode(fullSnapshot) {
                let fileUrl = container.appendingPathComponent(bridgeFileName)
                try? data.write(to: fileUrl, options: [.atomic])
            }
        }
        if !keychainAccessGroups.isEmpty {
            let kcSnapshot = buildSnapshot(timestamp: timestamp, forKeychain: true)
            if let data = try? JSONEncoder().encode(kcSnapshot) {
                writeKeychainBridge(data)
            }
        }
    }

    func pullSharedBridge() {
        var candidates: [SharedBridgeSnapshot] = []
        if let container = resolvedContainerURL {
            let fileUrl = container.appendingPathComponent(bridgeFileName)
            if let data = try? Data(contentsOf: fileUrl),
               let snap = try? JSONDecoder().decode(SharedBridgeSnapshot.self, from: data) {
                candidates.append(snap)
            }
        }
        if !keychainAccessGroups.isEmpty,
           let data = readKeychainBridge(),
           let snap = try? JSONDecoder().decode(SharedBridgeSnapshot.self, from: data) {
            candidates.append(snap)
        }
        guard let best = candidates.max(by: { $0.updatedAt < $1.updatedAt }) else {
            return
        }

        let localTs = readDouble(keyBridgeUpdatedAt)
        let localChannel = readString(keyChannelId) ?? ""
        let localItems = readString(keyItemsJson) ?? ""
        let localSig = readString(keySignature) ?? ""

        let shouldHydrate =
            best.updatedAt > localTs + 0.001 ||
            (localChannel.isEmpty && !best.channelId.isEmpty) ||
            (localItems.isEmpty && !best.itemsJson.isEmpty)

        guard shouldHydrate else { return }

        if !best.itemsTruncated {
            if !best.itemsJson.isEmpty,
               let rawData = best.itemsJson.data(using: .utf8),
               let decoded = try? JSONDecoder().decode([ProductBarcodeItem].self, from: rawData) {
                itemsLock.lock()
                cachedItems = decoded
                itemsLock.unlock()
                if let fileUrl = localItemsFileURL() {
                    try? rawData.write(to: fileUrl, options: [.atomic])
                }
            } else {
                itemsLock.lock()
                cachedItems = []
                itemsLock.unlock()
                if let fileUrl = localItemsFileURL() {
                    try? FileManager.default.removeItem(at: fileUrl)
                }
            }
        } else if best.channelId != localChannel || (!best.signature.isEmpty && best.signature != localSig) {
            itemsLock.lock()
            cachedItems = []
            itemsLock.unlock()
            if let fileUrl = localItemsFileURL() {
                try? FileManager.default.removeItem(at: fileUrl)
            }
        }

        writeToAll(syncBridge: false) { store in
            store.set(best.updatedAt, forKey: keyBridgeUpdatedAt)
            if !best.channelId.isEmpty {
                store.set(best.channelId, forKey: keyChannelId)
            } else if !best.loggedIn {
                store.removeObject(forKey: keyChannelId)
            }

            if !best.itemsTruncated {
                if !best.itemsJson.isEmpty {
                    store.set(best.itemsJson, forKey: keyItemsJson)
                } else {
                    store.removeObject(forKey: keyItemsJson)
                }
            } else if best.channelId != localChannel || (!best.signature.isEmpty && best.signature != localSig) {
                store.removeObject(forKey: keyItemsJson)
            }

            store.set(max(1, best.rowStep), forKey: keyRowStep)
            store.set(max(1, best.qtyStep), forKey: keyQtyStep)
            store.set(best.repeatByQty, forKey: keyRepeatByQty)
            store.set(best.formatMode.isEmpty ? "code_only" : best.formatMode, forKey: keyFormatMode)
            store.set(best.delimiter.isEmpty ? "|" : best.delimiter, forKey: keyDelimiter)
            if !best.signature.isEmpty {
                store.set(best.signature, forKey: keySignature)
            } else if !best.itemsTruncated {
                store.removeObject(forKey: keySignature)
            }
            store.set(max(0, best.cursor), forKey: keyCursor)
            if best.intervalMs >= 150 {
                store.set(min(10000, best.intervalMs), forKey: keyIntervalMs)
            }
            if !best.submitMode.isEmpty {
                store.set(best.submitMode, forKey: keySubmitMode)
            }
            if !best.themeMode.isEmpty {
                store.set(best.themeMode, forKey: keyThemeMode)
            }
            if !best.lastSyncTime.isEmpty {
                store.set(best.lastSyncTime, forKey: keyLastSyncTime)
            }
            store.set(best.loggedIn, forKey: keyLoggedIn)
            if !best.accountLabel.isEmpty {
                store.set(best.accountLabel, forKey: keyAccountLabel)
            } else if !best.loggedIn {
                store.removeObject(forKey: keyAccountLabel)
            }
            if !best.authProvider.isEmpty {
                store.set(best.authProvider, forKey: keyAuthProvider)
            }
            if best.githubRepo.contains("/") {
                store.set(best.githubRepo, forKey: keyGithubRepo)
            }
            store.set(best.joinedSessionActive, forKey: keyJoinedSessionActive)
            if !best.joinedSessionId.isEmpty {
                store.set(best.joinedSessionId, forKey: keyJoinedSessionId)
            } else {
                store.removeObject(forKey: keyJoinedSessionId)
            }
            if !best.joinedSessionName.isEmpty {
                store.set(best.joinedSessionName, forKey: keyJoinedSessionName)
            } else {
                store.removeObject(forKey: keyJoinedSessionName)
            }
            if !best.joinedSessionOwner.isEmpty {
                store.set(best.joinedSessionOwner, forKey: keyJoinedSessionOwner)
            } else {
                store.removeObject(forKey: keyJoinedSessionOwner)
            }
            store.set(best.autoFireResumeUntil, forKey: keyAutoFireResumeUntil)
        }
    }

    private func writeKeychainBridge(_ data: Data) {
        for group in keychainAccessGroups {
            let baseQuery: [String: Any] = [
                kSecClass as String: kSecClassGenericPassword,
                kSecAttrService as String: keychainService,
                kSecAttrAccount as String: keychainAccount,
                kSecAttrAccessGroup as String: group
            ]
            var addQuery = baseQuery
            addQuery[kSecValueData as String] = data
            addQuery[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlock

            var status = SecItemAdd(addQuery as CFDictionary, nil)
            if status == errSecDuplicateItem {
                let attrs: [String: Any] = [
                    kSecValueData as String: data,
                    kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlock
                ]
                status = SecItemUpdate(baseQuery as CFDictionary, attrs as CFDictionary)
            }
            if status == errSecSuccess {
                keychainBridgeWorking = true
                return
            }
        }
    }

    private func readKeychainBridge() -> Data? {
        for group in keychainAccessGroups {
            let query: [String: Any] = [
                kSecClass as String: kSecClassGenericPassword,
                kSecAttrService as String: keychainService,
                kSecAttrAccount as String: keychainAccount,
                kSecAttrAccessGroup as String: group,
                kSecReturnData as String: true,
                kSecMatchLimit as String: kSecMatchLimitOne
            ]
            var item: CFTypeRef?
            let status = SecItemCopyMatching(query as CFDictionary, &item)
            if status == errSecSuccess {
                keychainBridgeWorking = true
                if let data = item as? Data {
                    return data
                }
            } else if status == errSecItemNotFound {
                keychainBridgeWorking = true
            }
        }
        return nil
    }

    private func cleanQueryText(_ raw: String?) -> String {
        return (raw ?? "")
            .replacingOccurrences(of: "+", with: " ")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    func isValidChannelId(_ raw: String) -> Bool {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= 16, trimmed.count <= 64 else { return false }
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-")
        return trimmed.unicodeScalars.allSatisfy { allowed.contains($0) }
    }

    func isValidWebSessionId(_ raw: String) -> Bool {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.hasPrefix("qrs_"), trimmed.count >= 24, trimmed.count <= 64 else { return false }
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-")
        return trimmed.unicodeScalars.allSatisfy { allowed.contains($0) }
    }

    func isValidOwnerSecret(_ raw: String) -> Bool {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.hasPrefix("own_"), trimmed.count >= 28, trimmed.count <= 64 else { return false }
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-")
        return trimmed.unicodeScalars.allSatisfy { allowed.contains($0) }
    }

    func isValidCheckSessionId(_ raw: String) -> Bool {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.hasPrefix("chk_"), trimmed.count >= 22, trimmed.count <= 52 else { return false }
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-")
        return trimmed.unicodeScalars.allSatisfy { allowed.contains($0) }
    }

    func generateOwnerSecret() -> String {
        let chars = Array("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789")
        var out = "own_"
        for _ in 0..<32 {
            out.append(chars[Int.random(in: 0..<chars.count)])
        }
        return out
    }

    func getOwnerSecret() -> String {
        let saved = (readString(keyOwnerSecret) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return isValidOwnerSecret(saved) ? saved : ""
    }

    func getOrCreateOwnerSecret() -> String {
        let existing = getOwnerSecret()
        if isValidOwnerSecret(existing) { return existing }
        let fresh = generateOwnerSecret()
        writeToAll { $0.set(fresh, forKey: keyOwnerSecret) }
        return fresh
    }

    func getJoinedSessionId() -> String {
        let saved = (readString(keyJoinedSessionId) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return isValidCheckSessionId(saved) ? saved : ""
    }

    func parseSessionJoinPayload(from raw: String) -> SessionJoinPayload? {
        let text = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty, text.lowercased().hasPrefix("qrbatch://join") else { return nil }
        guard let comps = URLComponents(string: text), let items = comps.queryItems else { return nil }
        var foundChannel: String?
        for name in ["c", "channel", "channelId"] {
            if let val = items.first(where: { $0.name == name })?.value?.trimmingCharacters(in: .whitespacesAndNewlines),
               isValidChannelId(val) {
                foundChannel = val
                break
            }
        }
        guard let ch = foundChannel else { return nil }
        let rawSid = items.first(where: { $0.name == "sid" })?.value?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let sid = isValidCheckSessionId(rawSid) ? rawSid : ""
        let rawName = cleanQueryText(items.first(where: { $0.name == "s" })?.value)
        let sessionName = rawName.isEmpty ? "Phiên kiểm chung" : String(rawName.prefix(60))
        let ownerName = String(cleanQueryText(items.first(where: { $0.name == "o" })?.value).prefix(60))
        let repo = items.first(where: { $0.name == "r" })?.value?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return SessionJoinPayload(channelId: ch, sessionId: sid, sessionName: sessionName, ownerName: ownerName, githubRepo: repo)
    }

    func parseWebLoginSessionId(from raw: String) -> String? {
        let text = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return nil }
        if isValidWebSessionId(text) { return text }
        if text.hasPrefix("qrbatch://weblogin") || text.contains("weblogin") {
            if let comps = URLComponents(string: text), let items = comps.queryItems {
                for name in ["s", "session"] {
                    if let val = items.first(where: { $0.name == name })?.value?.trimmingCharacters(in: .whitespacesAndNewlines),
                       isValidWebSessionId(val) {
                        return val
                    }
                }
            }
        }
        return nil
    }

    func parseQrPayload(from raw: String) -> QrAccountPayload? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }

        if isValidChannelId(trimmed) {
            return QrAccountPayload(channelId: trimmed, githubRepo: "", accountLabel: "", provider: "qr", ownerSecret: "")
        }

        if let comps = URLComponents(string: trimmed), let items = comps.queryItems {
            var foundChannel: String?
            for name in ["c", "channel", "channelId"] {
                if let val = items.first(where: { $0.name == name })?.value?.trimmingCharacters(in: .whitespacesAndNewlines),
                   isValidChannelId(val) {
                    foundChannel = val
                    break
                }
            }
            if let ch = foundChannel {
                let repo = items.first(where: { $0.name == "r" })?.value?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                let label = cleanQueryText(items.first(where: { $0.name == "n" })?.value)
                let rawProv = (items.first(where: { $0.name == "provider" })?.value ?? "qr").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                let prov = (rawProv == "google") ? "google" : "qr"
                let rawKey = (items.first(where: { $0.name == "k" })?.value ?? items.first(where: { $0.name == "ownerSecret" })?.value ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let secret = isValidOwnerSecret(rawKey) ? rawKey : ""
                return QrAccountPayload(channelId: ch, githubRepo: repo, accountLabel: String(label.prefix(80)), provider: prov, ownerSecret: secret)
            }
        }

        if trimmed.hasPrefix("{"), let data = trimmed.data(using: .utf8),
           let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
            var foundChannel: String?
            for key in ["c", "channelId", "syncChannelId"] {
                if let val = obj[key] as? String, isValidChannelId(val) {
                    foundChannel = val.trimmingCharacters(in: .whitespacesAndNewlines)
                    break
                }
            }
            if let ch = foundChannel {
                let repo = ((obj["r"] as? String) ?? (obj["apkRepo"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let label = ((obj["n"] as? String) ?? (obj["accountLabel"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let rawProv = ((obj["provider"] as? String) ?? "qr").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                let prov = (rawProv == "google") ? "google" : "qr"
                let rawKey = ((obj["k"] as? String) ?? (obj["ownerSecret"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let secret = isValidOwnerSecret(rawKey) ? rawKey : ""
                return QrAccountPayload(channelId: ch, githubRepo: repo, accountLabel: String(label.prefix(80)), provider: prov, ownerSecret: secret)
            }
        }

        if let range = trimmed.range(of: "qrb_[A-Za-z0-9_-]{12,60}", options: .regularExpression) {
            let match = String(trimmed[range])
            if isValidChannelId(match) {
                return QrAccountPayload(channelId: match, githubRepo: "", accountLabel: "", provider: "qr", ownerSecret: "")
            }
        }
        return nil
    }

    func extractChannelId(from raw: String) -> String? {
        if let join = parseSessionJoinPayload(from: raw) {
            return join.channelId
        }
        return parseQrPayload(from: raw)?.channelId
    }

    // MARK: Account & Onboarding State
    func hasSeenWelcome() -> Bool {
        return readBool(keyHasSeenWelcome)
    }

    func setHasSeenWelcome(_ seen: Bool) {
        writeToAll { $0.set(seen, forKey: keyHasSeenWelcome) }
    }

    func isLoggedIn() -> Bool {
        let flag = readBool(keyLoggedIn)
        let ch = getChannelId()
        return flag && isValidChannelId(ch)
    }

    func clearSyncedQueue(syncBridge: Bool = true) {
        itemsLock.lock()
        cachedItems = []
        itemsLock.unlock()
        if let url = localItemsFileURL() {
            try? FileManager.default.removeItem(at: url)
        }
        writeToAll(syncBridge: syncBridge) { store in
            store.removeObject(forKey: keyItemsJson)
            store.removeObject(forKey: keySignature)
            store.set(0, forKey: keyCursor)
            store.removeObject(forKey: keyLastSyncTime)
        }
    }

    func saveAccount(
        channelId: String,
        accountLabel: String,
        provider: String,
        githubRepo: String = "",
        ownerSecret: String = ""
    ) {
        let cleanCh = channelId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard isValidChannelId(cleanCh) else { return }
        let previousCh = getChannelId().trimmingCharacters(in: .whitespacesAndNewlines)
        if previousCh != cleanCh {
            clearSyncedQueue(syncBridge: false)
        }
        let cleanLabel = accountLabel.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedLabel = cleanLabel.isEmpty ? "Tài khoản QRBatch (\(cleanCh.prefix(10)))" : String(cleanLabel.prefix(80))
        let normalizedProv: String
        switch provider.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
        case "google": normalizedProv = "google"
        case "password": normalizedProv = "password"
        default: normalizedProv = "qr"
        }
        let cleanRepo = githubRepo.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanSecret = ownerSecret.trimmingCharacters(in: .whitespacesAndNewlines)

        writeToAll { store in
            store.set(cleanCh, forKey: keyChannelId)
            store.set(true, forKey: keyLoggedIn)
            store.set(resolvedLabel, forKey: keyAccountLabel)
            store.set(normalizedProv, forKey: keyAuthProvider)
            store.set(true, forKey: keyHasSeenWelcome)
            store.set(false, forKey: keyJoinedSessionActive)
            store.removeObject(forKey: keyJoinedSessionId)
            store.removeObject(forKey: keyJoinedSessionName)
            store.removeObject(forKey: keyJoinedSessionOwner)
            store.removeObject(forKey: keyPersonalChannelId)
            store.removeObject(forKey: keyPersonalGithubRepo)
            if isValidOwnerSecret(cleanSecret) {
                store.set(cleanSecret, forKey: keyOwnerSecret)
            } else if previousCh != cleanCh {
                store.removeObject(forKey: keyOwnerSecret)
            }
            if cleanRepo.contains("/") {
                store.set(cleanRepo, forKey: keyGithubRepo)
            }
        }
    }

    func enterJoinedSession(_ payload: SessionJoinPayload) {
        let cleanCh = payload.channelId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard isValidChannelId(cleanCh) else { return }
        let alreadyJoined = isInJoinedSession()
        let currentChannel = getChannelId().trimmingCharacters(in: .whitespacesAndNewlines)
        if currentChannel != cleanCh {
            clearSyncedQueue(syncBridge: false)
        }
        let currentRepo = getGithubRepo()
        let existingLabel = readString(keyAccountLabel) ?? ""
        let cleanRepo = payload.githubRepo.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanSid = payload.sessionId.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanName = cleanQueryText(payload.sessionName)
        let cleanOwner = cleanQueryText(payload.ownerName)

        writeToAll { store in
            if !alreadyJoined && isValidChannelId(currentChannel) && currentChannel != cleanCh {
                store.set(currentChannel, forKey: keyPersonalChannelId)
                store.set(currentRepo, forKey: keyPersonalGithubRepo)
            }
            if existingLabel.isEmpty {
                store.set("Thành viên (iPhone)", forKey: keyAccountLabel)
                store.set("qr", forKey: keyAuthProvider)
            }
            store.set(cleanCh, forKey: keyChannelId)
            store.set(true, forKey: keyLoggedIn)
            store.set(true, forKey: keyHasSeenWelcome)
            store.set(true, forKey: keyJoinedSessionActive)
            if isValidCheckSessionId(cleanSid) {
                store.set(cleanSid, forKey: keyJoinedSessionId)
            } else {
                store.removeObject(forKey: keyJoinedSessionId)
            }
            store.set(cleanName.isEmpty ? "Phiên kiểm chung" : cleanName, forKey: keyJoinedSessionName)
            store.set(cleanOwner, forKey: keyJoinedSessionOwner)
            if cleanRepo.contains("/") {
                store.set(cleanRepo, forKey: keyGithubRepo)
            }
        }
    }

    func leaveJoinedSession() -> Bool {
        clearSyncedQueue(syncBridge: false)
        let personalChannel = (readString(keyPersonalChannelId) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        let personalRepo = (readString(keyPersonalGithubRepo) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)

        if isValidChannelId(personalChannel) {
            writeToAll { store in
                store.set(personalChannel, forKey: keyChannelId)
                if personalRepo.contains("/") {
                    store.set(personalRepo, forKey: keyGithubRepo)
                }
                store.set(false, forKey: keyJoinedSessionActive)
                store.removeObject(forKey: keyJoinedSessionId)
                store.removeObject(forKey: keyJoinedSessionName)
                store.removeObject(forKey: keyJoinedSessionOwner)
                store.removeObject(forKey: keyPersonalChannelId)
                store.removeObject(forKey: keyPersonalGithubRepo)
            }
            return true
        } else {
            clearAccount()
            return false
        }
    }

    func isInJoinedSession() -> Bool {
        return readBool(keyJoinedSessionActive) && isValidChannelId(getChannelId())
    }

    func getPersonalChannelId() -> String {
        if isInJoinedSession() {
            let saved = (readString(keyPersonalChannelId) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            return isValidChannelId(saved) ? saved : ""
        }
        let ch = getChannelId()
        return isValidChannelId(ch) ? ch : ""
    }

    func getJoinedSessionName() -> String {
        let saved = cleanQueryText(readString(keyJoinedSessionName))
        return saved.isEmpty ? "Phiên kiểm chung" : saved
    }

    func getJoinedSessionOwner() -> String {
        return cleanQueryText(readString(keyJoinedSessionOwner))
    }

    func clearAccount() {
        clearSyncedQueue(syncBridge: false)
        writeToAll { store in
            store.set(false, forKey: keyLoggedIn)
            store.set(false, forKey: keyJoinedSessionActive)
            store.removeObject(forKey: keyAccountLabel)
            store.removeObject(forKey: keyAuthProvider)
            store.removeObject(forKey: keyChannelId)
            store.removeObject(forKey: keyOwnerSecret)
            store.removeObject(forKey: keyJoinedSessionId)
            store.removeObject(forKey: keyJoinedSessionName)
            store.removeObject(forKey: keyJoinedSessionOwner)
            store.removeObject(forKey: keyPersonalChannelId)
            store.removeObject(forKey: keyPersonalGithubRepo)
        }
    }

    func getAccountLabel() -> String {
        if let saved = readString(keyAccountLabel) {
            return saved
        }
        let ch = getChannelId()
        return isValidChannelId(ch) ? "Phiên đồng bộ (\(ch.prefix(10)))" : "Chưa đăng nhập"
    }

    func getAuthProvider() -> String {
        return readString(keyAuthProvider) ?? "qr"
    }

    func getAuthProviderDisplay() -> String {
        switch getAuthProvider() {
        case "google": return "Google"
        case "password": return "Email / Mật khẩu"
        default: return "Ghép nối QR"
        }
    }

    func getGithubRepo() -> String {
        if let saved = readString(keyGithubRepo), saved.contains("/") {
            return saved
        }
        return Self.defaultGithubRepo
    }

    func saveGithubRepo(_ repo: String) {
        let clean = repo.trimmingCharacters(in: .whitespacesAndNewlines)
        if clean.contains("/") {
            writeToAll { $0.set(clean, forKey: keyGithubRepo) }
        }
    }

    func getChannelId() -> String {
        if let saved = readString(keyChannelId), isValidChannelId(saved) {
            return saved
        }
        if readBool(keyLoggedIn), isValidChannelId(Self.defaultChannelId) {
            return Self.defaultChannelId
        }
        return ""
    }

    func saveChannelId(_ raw: String) {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        let prev = getChannelId().trimmingCharacters(in: .whitespacesAndNewlines)
        if prev != trimmed {
            clearSyncedQueue(syncBridge: false)
        }
        writeToAll { $0.set(trimmed, forKey: keyChannelId) }
    }

    func getLastSyncLabel() -> String {
        return readString(keyLastSyncTime) ?? "Chưa đồng bộ"
    }

    func saveSyncedItems(
        items: [ProductBarcodeItem],
        rowStep: Int = 1,
        qtyStep: Int = 1,
        repeatByQuantity: Bool = true,
        formatMode: String = "code_only",
        delimiter: String = "|"
    ) {
        let cleaned = items.compactMap { item -> ProductBarcodeItem? in
            let code = item.code.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !code.isEmpty else { return nil }
            return ProductBarcodeItem(
                code: code,
                quantity: max(1, item.quantity),
                name: item.name.trimmingCharacters(in: .whitespacesAndNewlines)
            )
        }
        guard let encoded = try? JSONEncoder().encode(cleaned),
              let jsonStr = String(data: encoded, encoding: .utf8) else {
            return
        }

        itemsLock.lock()
        cachedItems = cleaned
        itemsLock.unlock()
        if let fileUrl = localItemsFileURL() {
            try? encoded.write(to: fileUrl, options: [.atomic])
        }

        let safeRow = max(1, rowStep)
        let safeQty = max(1, qtyStep)
        let safeFormat = formatMode.isEmpty ? "code_only" : formatMode
        let safeDelim = delimiter.isEmpty ? "|" : delimiter
        let newSig = "\(safeRow)|\(safeQty)|\(repeatByQuantity)|\(safeFormat)|\(safeDelim)|\(jsonStr)"
        let prevSig = readString(keySignature) ?? ""

        let formatter = DateFormatter()
        formatter.dateFormat = "HH:mm:ss"
        let timeLabel = formatter.string(from: Date())

        writeToAll { store in
            store.set(jsonStr, forKey: keyItemsJson)
            store.set(safeRow, forKey: keyRowStep)
            store.set(safeQty, forKey: keyQtyStep)
            store.set(repeatByQuantity, forKey: keyRepeatByQty)
            store.set(safeFormat, forKey: keyFormatMode)
            store.set(safeDelim, forKey: keyDelimiter)
            store.set(newSig, forKey: keySignature)
            store.set(timeLabel, forKey: keyLastSyncTime)
            if prevSig != newSig {
                store.set(0, forKey: keyCursor)
            }
        }
    }

    func loadRawItems() -> [ProductBarcodeItem] {
        if let raw = readString(keyItemsJson),
           let data = raw.data(using: .utf8),
           let decoded = try? JSONDecoder().decode([ProductBarcodeItem].self, from: data) {
            itemsLock.lock()
            cachedItems = decoded
            itemsLock.unlock()
            return decoded
        }
        itemsLock.lock()
        let mem = cachedItems
        itemsLock.unlock()
        if let mem = mem, !mem.isEmpty {
            return mem
        }
        if let fileUrl = localItemsFileURL(),
           let data = try? Data(contentsOf: fileUrl),
           let decoded = try? JSONDecoder().decode([ProductBarcodeItem].self, from: data) {
            itemsLock.lock()
            cachedItems = decoded
            itemsLock.unlock()
            return decoded
        }
        return []
    }

    func getProductCount() -> Int {
        return loadRawItems().count
    }

    func loadExpandedQueue() -> [ScanStepEntry] {
        let items = loadRawItems()
        guard !items.isEmpty else { return [] }

        let primary = stores.first ?? UserDefaults.standard
        let rowStep = max(1, primary.integer(forKey: keyRowStep) == 0 ? 1 : primary.integer(forKey: keyRowStep))
        let qtyStep = max(1, primary.integer(forKey: keyQtyStep) == 0 ? 1 : primary.integer(forKey: keyQtyStep))
        let repeatByQty = primary.object(forKey: keyRepeatByQty) as? Bool ?? true
        let formatMode = readString(keyFormatMode) ?? "code_only"
        let delimiter = readString(keyDelimiter) ?? "|"

        var out: [ScanStepEntry] = []
        var idx = 0
        while idx < items.count {
            let item = items[idx]
            let ticks: Int
            if repeatByQty {
                ticks = max(1, Int(ceil(Double(item.quantity) / Double(qtyStep))))
            } else {
                ticks = 1
            }
            for t in 0..<ticks {
                let seq = t + 1
                let formatted: String
                switch formatMode {
                case "code_qty":
                    formatted = "\(item.code)\(delimiter)\(item.quantity)"
                case "code_seq":
                    formatted = "\(item.code)\(delimiter)\(seq)/\(ticks)"
                default:
                    formatted = item.code
                }
                out.append(
                    ScanStepEntry(
                        code: formatted,
                        rawCode: item.code,
                        name: item.name,
                        seq: seq,
                        totalForProduct: ticks
                    )
                )
            }
            idx += rowStep
        }
        return out
    }

    func getCursor() -> Int {
        for store in stores {
            if store.object(forKey: keyCursor) != nil {
                return max(0, store.integer(forKey: keyCursor))
            }
        }
        return 0
    }

    func setCursor(_ index: Int) {
        let safe = max(0, index)
        writeToAll { $0.set(safe, forKey: keyCursor) }
    }

    func getFireIntervalMs() -> Int {
        for store in stores {
            let v = store.integer(forKey: keyIntervalMs)
            if v >= 150 {
                return min(10000, v)
            }
        }
        return 1000
    }

    func setFireIntervalMs(_ ms: Int) {
        let safe = max(150, min(10000, ms))
        writeToAll { $0.set(safe, forKey: keyIntervalMs) }
    }

    func getSubmitMode() -> BarcodeSubmitMode {
        if let raw = readString(keySubmitMode), let mode = BarcodeSubmitMode(rawValue: raw) {
            return mode
        }
        return .enter
    }

    func setSubmitMode(_ mode: BarcodeSubmitMode) {
        writeToAll { $0.set(mode.rawValue, forKey: keySubmitMode) }
    }

    func toggleEnterMode() -> BarcodeSubmitMode {
        let next: BarcodeSubmitMode = (getSubmitMode() == .none) ? .enter : .none
        setSubmitMode(next)
        return next
    }

    func getThemeMode() -> KeyboardThemeMode {
        if let raw = readString(keyThemeMode), let mode = KeyboardThemeMode(rawValue: raw) {
            return mode
        }
        return .system
    }

    func setThemeMode(_ mode: KeyboardThemeMode) {
        writeToAll { $0.set(mode.rawValue, forKey: keyThemeMode) }
    }

    func cycleThemeMode() -> KeyboardThemeMode {
        let next = getThemeMode().next()
        setThemeMode(next)
        return next
    }

    func setAutoFireResumeActive(_ active: Bool, windowSec: TimeInterval = 20.0) {
        let value = active ? (Date().timeIntervalSince1970 + windowSec) : 0
        writeToAll { $0.set(value, forKey: keyAutoFireResumeUntil) }
    }

    func shouldAutoResumeAutoFire() -> Bool {
        let now = Date().timeIntervalSince1970
        for store in stores {
            let until = store.double(forKey: keyAutoFireResumeUntil)
            if until > now {
                return true
            }
        }
        return false
    }
}
