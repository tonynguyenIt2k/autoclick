import Foundation

struct FirebaseSyncResult {
    let success: Bool
    let productCount: Int
    let queueCount: Int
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
