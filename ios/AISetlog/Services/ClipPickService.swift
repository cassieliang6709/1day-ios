import Foundation

struct ClipPickInput: Encodable, Sendable {
    var id: String
    var day: String
    var time: String
    var seconds: Int
    var faces: Int
    var labels: [String]
}

struct ClipPick: Equatable, Sendable {
    var ids: [String]
    var title: String?
}

enum ClipPickError: Error, Equatable {
    case rateLimited
    case unauthorized
    case unavailable
}

struct RemoteClipPicker: Sendable {
    // 字面量地址，格式固定，解析不会失败。
    // swift-format-ignore: NeverForceUnwrap
    static let defaultEndpoint = URL(string: "https://oneday-api.liangyue.site/api/pick-clips")!
    static let timeout: TimeInterval = 8

    var session: URLSession = .shared
    var endpoint: URL = RemoteClipPicker.defaultEndpoint
    var deviceID: String = DeviceIdentity.installID
    var sessionToken: @Sendable () async -> String? = { try? await OneDayAPI.shared.token() }
    var refreshSessionToken: @Sendable () async -> String? = { await OneDayAPI.shared.refreshToken() }

    func pick(_ clips: [ClipPickInput], targetSeconds: Int, language: AppLanguage) async throws -> ClipPick {
        let initialToken = await sessionToken()
        var (data, status) = try await send(
            clips: clips, targetSeconds: targetSeconds, language: language, token: initialToken)
        if status == 401 {
            if let initialToken,
                let refreshed = await refreshSessionToken(),
                !refreshed.isEmpty, refreshed != initialToken
            {
                (data, status) = try await send(
                    clips: clips, targetSeconds: targetSeconds, language: language, token: refreshed)
            }
            if status == 401 { throw ClipPickError.unauthorized }
        }
        if status == 429 { throw ClipPickError.rateLimited }
        guard status == 200, let decoded = try? JSONDecoder().decode(Response.self, from: data) else {
            throw ClipPickError.unavailable
        }
        let known = Set(clips.map(\.id))
        let ids = decoded.ids.filter(known.contains)
        guard !ids.isEmpty else { throw ClipPickError.unavailable }
        let title = decoded.title?.trimmingCharacters(in: .whitespacesAndNewlines)
        return ClipPick(ids: ids, title: title.flatMap { $0.isEmpty ? nil : String($0.prefix(40)) })
    }

    private func send(
        clips: [ClipPickInput], targetSeconds: Int, language: AppLanguage, token: String?
    ) async throws -> (Data, Int) {
        var request = URLRequest(url: endpoint)
        request.httpMethod = "POST"
        request.timeoutInterval = Self.timeout
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let token, !token.isEmpty {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "authorization")
        }
        request.httpBody = try? JSONEncoder().encode(
            Request(
                clips: clips,
                targetSeconds: targetSeconds,
                language: language.resolved == .chinese ? "zh" : "en",
                device: deviceID))

        do {
            let (data, response) = try await session.data(for: request)
            return (data, (response as? HTTPURLResponse)?.statusCode ?? 0)
        } catch {
            throw ClipPickError.unavailable
        }
    }

    private struct Request: Encodable {
        var clips: [ClipPickInput]
        var targetSeconds: Int
        var language: String
        var device: String
    }

    private struct Response: Decodable {
        var ids: [String]
        var title: String?
    }
}
