import Foundation
import Security

struct AuthService {
    enum Provider: String {
        case apple, google
    }

    struct Session: Codable, Equatable {
        let token: String
        let userId: String
        let expiresAt: Date
    }

    enum Failure: Error, Equatable {
        case rejected
        case unavailable
    }

    // 字面量地址，格式固定，解析不会失败。
    // swift-format-ignore: NeverForceUnwrap
    static let productionBaseURL = URL(string: "https://auth.liangyue.site")!

    // Debug 包可以用环境变量指到本机的 `wrangler dev`，不碰线上数据库就能走完登录流程。
    static let defaultBaseURL: URL = {
        #if DEBUG
        if let override = ProcessInfo.processInfo.environment["ONEDAY_API_BASE_URL"],
            let url = URL(string: override)
        {
            return url
        }
        #endif
        return productionBaseURL
    }()
    static let timeout: TimeInterval = 10

    var session: URLSession = .shared
    var baseURL: URL = AuthService.defaultBaseURL

    func exchange(_ identityToken: String, from provider: Provider) async throws -> Session {
        var request = URLRequest(
            url: baseURL.appending(path: "auth/\(provider.rawValue)"),
            timeoutInterval: Self.timeout)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "content-type")
        request.httpBody = try JSONEncoder().encode(["identityToken": identityToken])

        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: request)
        } catch {
            throw Failure.unavailable
        }
        switch (response as? HTTPURLResponse)?.statusCode {
        case 200:
            break
        case 401:
            throw Failure.rejected
        default:
            throw Failure.unavailable
        }

        return try Self.session(from: data)
    }

    static func session(from data: Data) throws -> Session {
        struct Body: Decodable {
            let token: String
            let userId: String
            let expiresAt: TimeInterval
        }
        guard let body = try? JSONDecoder().decode(Body.self, from: data),
            !body.token.isEmpty, !body.userId.isEmpty
        else { throw Failure.unavailable }
        return Session(
            token: body.token,
            userId: body.userId,
            expiresAt: Date(timeIntervalSince1970: body.expiresAt))
    }
}

struct SessionKeychain {
    static let standard = SessionKeychain(service: "com.cassie.oneday.session")

    let service: String
    private let account = "session"

    private var query: [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
    }

    func save(_ session: AuthService.Session) {
        guard let data = try? JSONEncoder().encode(session) else { return }
        delete()
        var item = query
        item[kSecValueData as String] = data
        item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(item as CFDictionary, nil)
    }

    func load() -> AuthService.Session? {
        var lookup = query
        lookup[kSecReturnData as String] = true
        lookup[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: AnyObject?
        guard SecItemCopyMatching(lookup as CFDictionary, &result) == errSecSuccess,
            let data = result as? Data
        else { return nil }
        return try? JSONDecoder().decode(AuthService.Session.self, from: data)
    }

    func delete() {
        SecItemDelete(query as CFDictionary)
    }
}
