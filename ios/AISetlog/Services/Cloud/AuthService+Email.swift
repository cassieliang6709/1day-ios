import Foundation

extension AuthService {
    enum EmailFailure: Error, Equatable {
        case badEmail
        case tooSoon(retryAfter: Int)
        case tooMany
        case wrongCode(attemptsLeft: Int?)
        case expired
        case unavailable
    }

    func startEmailSignIn(_ email: String, language: AppLanguage) async throws {
        let payload = ["email": email, "language": language == .chinese ? "zh" : "en"]
        _ = try await postEmail("auth/email/start", payload)
    }

    func verifyEmailCode(_ code: String, for email: String) async throws -> Session {
        let data = try await postEmail("auth/email/verify", ["email": email, "code": code])
        do {
            return try Self.session(from: data)
        } catch {
            throw EmailFailure.unavailable
        }
    }

    private func postEmail(_ path: String, _ payload: [String: String]) async throws -> Data {
        var request = URLRequest(url: baseURL.appending(path: path), timeoutInterval: Self.timeout)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "content-type")
        request.httpBody = try JSONEncoder().encode(payload)

        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: request)
        } catch {
            throw EmailFailure.unavailable
        }
        let status = (response as? HTTPURLResponse)?.statusCode
        if status == 200 { return data }
        throw Self.emailFailure(status: status, body: data)
    }

    static func emailFailure(status: Int?, body: Data) -> EmailFailure {
        struct Body: Decodable {
            let error: String?
            let retryAfter: Int?
            let attemptsLeft: Int?
        }
        let body = try? JSONDecoder().decode(Body.self, from: body)
        switch (status, body?.error) {
        case (400, "bad_email"): return .badEmail
        case (429, "too_soon"): return .tooSoon(retryAfter: max(body?.retryAfter ?? 60, 1))
        case (429, _): return .tooMany
        case (401, "code_expired"): return .expired
        case (401, _): return .wrongCode(attemptsLeft: body?.attemptsLeft)
        default: return .unavailable
        }
    }
}
