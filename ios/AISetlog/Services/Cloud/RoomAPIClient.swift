import Foundation

enum RoomAPIClient {
    static var api: OneDayAPI { OneDayAPI.shared }

    enum CKServiceError: LocalizedError {
        case notSignedIn
        case roomNotFound
        case networkUnavailable
        case roomCreateFailed
        case roomJoinFailed
        case roomFull

        var errorDescription: String? {
            switch self {
            case .notSignedIn:
                return Strings.errorSignedOut
            case .roomNotFound:
                return Strings.errorNoRoom
            case .networkUnavailable:
                return Strings.errorNetwork
            case .roomCreateFailed:
                return Strings.errorRoomCreateFailed
            case .roomJoinFailed:
                return Strings.errorRoomJoinFailed
            case .roomFull:
                return Strings.errorRoomFull
            }
        }
    }

    static func serviceError(from error: Error, fallback: CKServiceError) -> Error {
        if error is CancellationError { return error }
        switch error as? OneDayAPI.Failure {
        case .notSignedIn: return CKServiceError.notSignedIn
        case .notFound: return CKServiceError.roomNotFound
        case .unavailable: return CKServiceError.networkUnavailable
        default: return error is CKServiceError ? error : fallback
        }
    }

    @discardableResult
    static func mapped<T>(_ fallback: CKServiceError, _ body: () async throws -> T) async throws -> T {
        do {
            return try await body()
        } catch {
            throw serviceError(from: error, fallback: fallback)
        }
    }

    struct RemoteRoom {
        let code: String
        let title: String
        let startDate: Date
        let ownerID: String
        let ownerName: String
        let mode: Challenge.Mode
        let clipLength: Challenge.ClipLength
        let orientation: Challenge.Orientation
        let cameraStyle: CameraStyle?
        let templateName: String?
        let momentTitles: [String]?
    }

    struct RoomBody: Codable {
        let code: String
        let title: String
        var startDate: Int64? = nil
        var ownerID: String? = nil
        let ownerName: String
        let mode: String
        let clipLength: String
        let orientation: String
        var cameraStyle: String? = nil
        var templateName: String? = nil
        var momentTitles: String? = nil

        var room: RemoteRoom {
            RemoteRoom(
                code: code,
                title: title,
                startDate: startDate.map(Date.init(apiMillis:)) ?? .now,
                ownerID: ownerID ?? "",
                ownerName: ownerName,
                mode: Challenge.Mode(rawValue: mode) ?? .sevenDay,
                clipLength: Challenge.ClipLength(rawValue: clipLength) ?? .tiny,
                orientation: Challenge.Orientation(rawValue: orientation) ?? .portrait,
                cameraStyle: cameraStyle.flatMap(CameraStyle.init),
                templateName: templateName,
                momentTitles: momentTitles?
                    .split(separator: "\n", omittingEmptySubsequences: false)
                    .map(String.init))
        }
    }

    static func createRoom(
        title: String,
        ownerID: String,
        ownerName: String,
        mode: Challenge.Mode = .sevenDay,
        clipLength: Challenge.ClipLength = .tiny,
        orientation: Challenge.Orientation = .portrait,
        cameraStyle: CameraStyle? = nil,
        templateName: String? = nil,
        momentTitles: [String]? = nil
    ) async throws -> RemoteRoom {
        for _ in 0..<5 {
            let body = RoomBody(
                code: InviteCode.make(), title: title, ownerName: ownerName,
                mode: mode.rawValue, clipLength: clipLength.rawValue,
                orientation: orientation.rawValue, cameraStyle: cameraStyle?.rawValue,
                templateName: templateName)
            do {
                let data = try await api.send("POST", ["rooms"], json: body)
                let room = try api.decode(RoomBody.self, from: data).room
                Log.sync.info("room: created room code=\(String(describing: room.code))")
                return room
            } catch OneDayAPI.Failure.conflict {
                continue
            } catch {
                Log.sync.error("room: create room failed: \(String(describing: error))")
                throw serviceError(from: error, fallback: .roomCreateFailed)
            }
        }
        throw CKServiceError.roomCreateFailed
    }

    static func fetchRoom(code: String) async throws -> RemoteRoom {
        try await mapped(.roomJoinFailed) {
            try await api.get(RoomBody.self, ["rooms", code]).room
        }
    }

    struct MyRooms {
        var memberCodes: [String]
        var owned: [RemoteRoom]
        var displayName: String? = nil
        var avatarFile: URL? = nil
    }

    static func myRooms(userID: String) async throws -> MyRooms {
        struct Body: Decodable {
            let memberCodes: [String]
            let owned: [RoomBody]
            let displayName: String?
            let avatarKey: String?
        }
        let body = try await mapped(.networkUnavailable) {
            try await api.get(Body.self, ["me", "rooms"])
        }
        var avatar: URL?
        if let key = body.avatarKey {
            let dst = FileManager.default.temporaryDirectory
                .appendingPathComponent("my-avatar-\(UUID().uuidString).png")
            if (try? await api.download(key: key, to: dst)) != nil { avatar = dst }
        }
        return MyRooms(
            memberCodes: body.memberCodes,
            owned: body.owned.map(\.room),
            displayName: body.displayName.flatMap { $0.isEmpty ? nil : $0 },
            avatarFile: avatar)
    }

    static func deleteRecordsConfirmingEachOne(_ names: Set<String>) async throws -> Set<String> {
        guard !names.isEmpty else { return [] }
        struct Request: Encodable { let names: [String] }
        struct Response: Decodable { let confirmed: [String] }
        var confirmed: Set<String> = []
        let sorted = names.sorted()
        for start in stride(from: 0, to: sorted.count, by: 500) {
            let chunk = Array(sorted[start..<min(start + 500, sorted.count)])
            let data = try await mapped(.networkUnavailable) {
                try await api.send("POST", ["records", "delete"], json: Request(names: chunk))
            }
            confirmed.formUnion(try api.decode(Response.self, from: data).confirmed)
        }
        return confirmed
    }

    static func myRecordNames(inRoom code: String, authorID: String) async throws -> Set<String> {
        struct Body: Decodable { let names: [String] }
        let names = try await mapped(.networkUnavailable) {
            try await api.get(Body.self, ["rooms", code, "mine"]).names
        }
        return Set(names).union([memberRecordName(code: code, authorID: authorID)])
    }

    static func deletePrivateData() async throws {
        try await api.send("DELETE", ["me", "private"])
    }

    static func anonymizeOwnedRoom(code: String) async throws {
        struct Body: Encodable { let ownerName: String }
        do {
            try await api.send("PATCH", ["rooms", code], json: Body(ownerName: Strings.deletedMemberName))
        } catch OneDayAPI.Failure.forbidden {
            return
        } catch OneDayAPI.Failure.notFound {
            return
        }
    }
}
