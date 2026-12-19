import Foundation

struct RoomChatPage: Equatable, Sendable {
    var messages: [RoomChatMessage]
    var deletedIDs: Set<UUID> = []
    var serverTime: Int64? = nil
    var isIncremental: Bool = false
}

@MainActor
protocol RoomChatTransport {
    func fetch(roomCode: String) async throws -> [RoomChatMessage]
    func fetchPage(roomCode: String, since: Int64?) async throws -> RoomChatPage
    func send(_ message: RoomChatMessage) async throws
    func delete(_ message: RoomChatMessage, accountID: String) async throws
    func confirmedMissing(_ ids: Set<UUID>, roomCode: String) async throws -> Set<UUID>
}

extension RoomChatTransport {
    func fetchPage(roomCode: String, since: Int64?) async throws -> RoomChatPage {
        RoomChatPage(
            messages: try await fetch(roomCode: roomCode),
            deletedIDs: [],
            serverTime: nil,
            isIncremental: false)
    }
}

struct CloudRoomChatTransport: RoomChatTransport {
    enum TransportError: Error { case incompletePage, malformedRecord, missingAcknowledgement, notAuthor }
    var api: OneDayAPI = .shared

    func fetch(roomCode: String) async throws -> [RoomChatMessage] {
        try await fetchPage(roomCode: roomCode, since: nil).messages
    }

    func fetchPage(roomCode: String, since: Int64?) async throws -> RoomChatPage {
        struct Body: Decodable {
            let comments: [Lossy<RoomAPIClient.CommentBody>]
            let deletedCommentIDs: [String]?
            let serverTime: Int64?
        }
        let query = since.map { [URLQueryItem(name: "since", value: String($0))] } ?? []
        let body = try await api.get(Body.self, ["rooms", roomCode, "comments"], query: query)
        let deleted = Set((body.deletedCommentIDs ?? []).compactMap(UUID.init(uuidString:)))
        return RoomChatPage(
            messages: Self.decodeMatches(body.comments.map(\.value), roomCode: roomCode),
            deletedIDs: deleted,
            serverTime: body.serverTime,
            isIncremental: since != nil)
    }

    static func decodeMatches(_ rows: [RoomAPIClient.CommentBody?], roomCode: String) -> [RoomChatMessage] {
        rows.compactMap { row in
            guard let row else {
                Log.sync.info("chat: skipped an unreadable row in \(String(describing: roomCode))")
                return nil
            }
            do {
                return try RoomChatRecordCodec.decode(row, roomCode: roomCode)
            } catch {
                Log.sync.info(
                    "chat: skipped record \(String(describing: row.id)) in \(String(describing: roomCode)): \(String(describing: error))"
                )
                return nil
            }
        }
    }

    func confirmedMissing(_ ids: Set<UUID>, roomCode: String) async throws -> Set<UUID> {
        struct Request: Encodable { let ids: [String] }
        struct Response: Decodable {
            let missing: [String]
            let elsewhere: [String]
        }
        var missing: Set<UUID> = []
        let values = Array(ids)
        for offset in stride(from: 0, to: values.count, by: 500) {
            try Task.checkCancellation()
            let batch = values[offset..<min(offset + 500, values.count)].map(\.uuidString)
            let data = try await api.send(
                "POST", ["rooms", roomCode, "comments", "missing"], json: Request(ids: batch))
            let response = try api.decode(Response.self, from: data)
            guard response.elsewhere.isEmpty else { throw TransportError.malformedRecord }
            missing.formUnion(response.missing.compactMap(UUID.init(uuidString:)))
        }
        return missing
    }

    func delete(_ message: RoomChatMessage, accountID: String) async throws {
        guard message.authorID == accountID else { throw TransportError.notAuthor }
        do {
            try await api.send("DELETE", ["comments", message.id.uuidString])
        } catch OneDayAPI.Failure.forbidden {
            throw TransportError.notAuthor
        }
    }

    func send(_ message: RoomChatMessage) async throws {
        try await api.send("PUT", ["comments", message.id.uuidString], json: RoomChatRecordCodec.encode(message))
    }
}
