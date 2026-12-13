import Foundation
import UIKit

struct IosReleaseUpdateInfo: Equatable {
    let tagName: String
    let versionName: String
    let ipaDownloadUrl: String
    let assetName: String
    let assetSizeBytes: Int64
    let releaseNotes: String
    let htmlUrl: String
    let isNewer: Bool
}

enum IosAppUpdater {
    static func checkForUpdate(completion: @escaping (Result<IosReleaseUpdateInfo, Error>) -> Void) {
        let repo = BarcodeSharedStore.shared.getGithubRepo()
        guard let url = URL(string: "https://api.github.com/repos/\(repo)/releases/latest") else {
            DispatchQueue.main.async {
                completion(.failure(NSError(domain: "QRBatchUpdater", code: 1, userInfo: [NSLocalizedDescriptionKey: "Tên kho GitHub không hợp lệ."])))
            }
            return
        }

        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.timeoutInterval = 10
        req.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        req.setValue("QRBatch-iOS-App", forHTTPHeaderField: "User-Agent")

        URLSession.shared.dataTask(with: req) { data, response, error in
            if let error = error {
                DispatchQueue.main.async { completion(.failure(error)) }
                return
            }

            let statusCode = (response as? HTTPURLResponse)?.statusCode ?? 0
            guard (200...299).contains(statusCode),
                  let data = data,
                  let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
                let err = NSError(domain: "QRBatchUpdater", code: statusCode, userInfo: [NSLocalizedDescriptionKey: "Không thể kiểm tra bản phát hành mới (HTTP \(statusCode))."])
                DispatchQueue.main.async { completion(.failure(err)) }
                return
            }

            let tagName = (root["tag_name"] as? String) ?? "v\(BarcodeSharedStore.currentVersionName)"
            let versionName = cleanVersion(tagName)
            let htmlUrl = (root["html_url"] as? String) ?? "https://github.com/\(repo)/releases/latest"
            let releaseNotes = ((root["body"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)

            let assets = (root["assets"] as? [[String: Any]]) ?? []
            let ipaAsset = assets.first { asset in
                guard let name = asset["name"] as? String,
                      let dl = asset["browser_download_url"] as? String else { return false }
                let size = (asset["size"] as? NSNumber)?.int64Value ?? 0
                return name.lowercased().hasSuffix(".ipa") && dl.hasPrefix("https://") && size > 10_000
            }

            let isNewer = compareSemver(versionName, BarcodeSharedStore.currentVersionName) > 0
            guard let validIpaAsset = ipaAsset,
                  let ipaUrl = validIpaAsset["browser_download_url"] as? String else {
                let msg = isNewer
                    ? "Bản \(tagName) đang được GitHub Actions biên dịch file .IPA (~2-3 phút). Vui lòng bấm kiểm tra lại sau ít phút."
                    : "Bản phát hành \(tagName) chưa có file .IPA."
                let err = NSError(domain: "QRBatchUpdater", code: 202, userInfo: [NSLocalizedDescriptionKey: msg])
                DispatchQueue.main.async { completion(.failure(err)) }
                return
            }

            let assetName = (validIpaAsset["name"] as? String) ?? "QRBatch-iOS-Keyboard.ipa"
            let sizeBytes = (validIpaAsset["size"] as? NSNumber)?.int64Value ?? 0

            let info = IosReleaseUpdateInfo(
                tagName: tagName,
                versionName: versionName,
                ipaDownloadUrl: ipaUrl,
                assetName: assetName,
                assetSizeBytes: sizeBytes,
                releaseNotes: releaseNotes,
                htmlUrl: htmlUrl,
                isNewer: isNewer
            )
            DispatchQueue.main.async { completion(.success(info)) }
        }.resume()
    }

    static func cleanVersion(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.lowercased().hasPrefix("v") {
            return String(trimmed.dropFirst())
        }
        return trimmed
    }

    static func compareSemver(_ a: String, _ b: String) -> Int {
        let pa = cleanVersion(a).split(separator: ".").map { Int($0.filter { $0.isNumber }) ?? 0 }
        let pb = cleanVersion(b).split(separator: ".").map { Int($0.filter { $0.isNumber }) ?? 0 }
        let count = max(pa.count, pb.count, 3)
        for i in 0..<count {
            let va = i < pa.count ? pa[i] : 0
            let vb = i < pb.count ? pb[i] : 0
            if va > vb { return 1 }
            if va < vb { return -1 }
        }
        return 0
    }

    static func formatBytes(_ bytes: Int64) -> String {
        guard bytes > 0 else { return "" }
        let mb = Double(bytes) / (1024.0 * 1024.0)
        if mb >= 1.0 {
            return String(format: "%.1f MB", mb)
        }
        return "\(max(1, bytes / 1024)) KB"
    }

    static func isInstalledViaTrollStore() -> Bool {
        let containerUrl = Bundle.main.bundleURL.deletingLastPathComponent()
        let markers = ["_TrollStore", "_TrollStoreLite"]
        for marker in markers {
            if FileManager.default.fileExists(atPath: containerUrl.appendingPathComponent(marker).path) {
                return true
            }
        }
        return false
    }

    static func preferredOneTapInstaller(for ipaUrl: String) -> (name: String, url: URL, isTrollStore: Bool)? {
        var allowed = CharacterSet.urlQueryAllowed
        allowed.remove(charactersIn: "&=?+#%")
        guard let encoded = ipaUrl.addingPercentEncoding(withAllowedCharacters: allowed) else {
            return nil
        }

        // Only offer TrollStore's apple-magnifier:// scheme when this app was genuinely installed via TrollStore.
        // On stock iOS, Apple's built-in Magnifier ("Kính lúp") always registers apple-magnifier:// and would open instead!
        if isInstalledViaTrollStore(),
           let tsUrl = URL(string: "apple-magnifier://install?url=\(encoded)"),
           UIApplication.shared.canOpenURL(tsUrl) {
            return ("TrollStore", tsUrl, true)
        }

        let candidates: [(String, String)] = [
            ("SideStore", "sidestore://install?url=\(encoded)"),
            ("AltStore", "altstore://install?url=\(encoded)"),
        ]
        for (name, str) in candidates {
            if let url = URL(string: str), UIApplication.shared.canOpenURL(url) {
                return (name, url, false)
            }
        }
        return nil
    }

    static func downloadIpaToTemp(from ipaUrl: String, fileName: String, completion: @escaping (Result<URL, Error>) -> Void) {
        guard let url = URL(string: ipaUrl) else {
            DispatchQueue.main.async {
                completion(.failure(NSError(domain: "QRBatchUpdater", code: 10, userInfo: [NSLocalizedDescriptionKey: "Liên kết file .IPA không hợp lệ."])))
            }
            return
        }

        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.timeoutInterval = 60
        req.cachePolicy = .reloadIgnoringLocalCacheData
        req.setValue("QRBatch-iOS-App", forHTTPHeaderField: "User-Agent")

        URLSession.shared.downloadTask(with: req) { tempUrl, response, error in
            if let error = error {
                DispatchQueue.main.async { completion(.failure(error)) }
                return
            }
            let statusCode = (response as? HTTPURLResponse)?.statusCode ?? 0
            guard (200...299).contains(statusCode), let tempUrl = tempUrl else {
                let err = NSError(domain: "QRBatchUpdater", code: statusCode, userInfo: [NSLocalizedDescriptionKey: "Không tải được file .IPA (HTTP \(statusCode))."])
                DispatchQueue.main.async { completion(.failure(err)) }
                return
            }

            let trimmed = fileName.trimmingCharacters(in: .whitespacesAndNewlines)
            let safeName = trimmed.isEmpty ? "QRBatch-iOS-Keyboard.ipa" : trimmed
            let destUrl = FileManager.default.temporaryDirectory.appendingPathComponent(safeName)
            do {
                if FileManager.default.fileExists(atPath: destUrl.path) {
                    try FileManager.default.removeItem(at: destUrl)
                }
                try FileManager.default.copyItem(at: tempUrl, to: destUrl)
                DispatchQueue.main.async { completion(.success(destUrl)) }
            } catch {
                DispatchQueue.main.async { completion(.failure(error)) }
            }
        }.resume()
    }
}
