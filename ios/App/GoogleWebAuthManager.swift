import AuthenticationServices
import UIKit

final class GoogleWebAuthManager: NSObject, ASWebAuthenticationPresentationContextProviding {
    static let shared = GoogleWebAuthManager()
    private var activeSession: ASWebAuthenticationSession?

    func startGoogleSignIn(completion: @escaping (Result<QrAccountPayload, Error>) -> Void) {
        let base = BarcodeSharedStore.defaultWebAppUrl.trimmingCharacters(in: CharacterSet(charactersIn: "/ "))
        guard let authUrl = URL(string: "\(base)/?mobile_auth=google") else {
            completion(.failure(NSError(domain: "QRBatchAuth", code: 1, userInfo: [NSLocalizedDescriptionKey: "Liên kết đăng nhập Google không hợp lệ."])))
            return
        }

        let session = ASWebAuthenticationSession(url: authUrl, callbackURLScheme: "qrbatch") { [weak self] callbackURL, error in
            self?.activeSession = nil
            if let error = error {
                let nsErr = error as NSError
                if nsErr.domain == ASWebAuthenticationSessionErrorDomain && nsErr.code == ASWebAuthenticationSessionError.canceledLogin.rawValue {
                    completion(.failure(NSError(domain: "QRBatchAuth", code: 0, userInfo: [NSLocalizedDescriptionKey: "Đã hủy đăng nhập Google."])))
                } else {
                    completion(.failure(error))
                }
                return
            }

            guard let callbackURL = callbackURL,
                  let payload = BarcodeSharedStore.shared.parseQrPayload(from: callbackURL.absoluteString) else {
                completion(.failure(NSError(domain: "QRBatchAuth", code: 2, userInfo: [NSLocalizedDescriptionKey: "Không nhận được mã kênh đồng bộ từ Google."])))
                return
            }

            completion(.success(payload))
        }

        session.presentationContextProvider = self
        session.prefersEphemeralWebBrowserSession = false
        activeSession = session
        session.start()
    }

    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        if let keyWindow = scenes.flatMap({ $0.windows }).first(where: { $0.isKeyWindow }) {
            return keyWindow
        }
        if let firstWindow = scenes.first?.windows.first {
            return firstWindow
        }
        return ASPresentationAnchor()
    }
}
