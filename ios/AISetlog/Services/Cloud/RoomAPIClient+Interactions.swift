import Foundation

extension RoomAPIClient {
    struct RemoteReaction: Codable {
        let day: Int
        let emoji: String
        let authorID: String
        let authorName: String
        let targetAuthorID: String
        let createdAt: Date
    }

    struct RemoteComment: Codable {
        let id: String
        let day: Int
        let text: String
        let authorID: String
        let authorName: String
        let targetAuthorID: String
        let createdAt: Date
    }

    static func reactionRecordName(code: String, targetAuthorID: String, authorID: String, day: Int, emoji: String)
        -> String
    {
        "\(code)_\(targetAuthorID)_day\(day)_\(authorID)_\(emoji.unicodeScalars.map { String($0.value) }.joined(separator: "-"))"
    }

    private struct ReactionWrite: Encodable {
        let roomCode: String
        let day: Int
        let emoji: String
        let authorName: String
        let targetAuthorID: String
    }

    static func setReaction(
        code: String, day: Int, authorID: String, authorName: String, targetAuthorID: String,
        emoji: String, on: Bool
    ) async throws {
        let id = reactionRecordName(
            code: code, targetAuthorID: targetAuthorID, authorID: authorID, day: day, emoji: emoji)
        try await mapped(.networkUnavailable) {
            if on {
                try await api.send(
                    "PUT", ["reactions", id],
                    json: ReactionWrite(
                        roomCode: code, day: day, emoji: emoji,
                        authorName: authorName, targetAuthorID: targetAuthorID))
            } else {
                try await api.send("DELETE", ["reactions", id])
            }
        }
    }

    struct CommentWrite: Encodable {
        let roomCode: String
        let day: Int?
        let text: String
        let authorName: String
        let targetAuthorID: String?
        let createdAt: Int64?
    }

    static func postComment(
        code: String, day: Int, id: String,
        text: String, authorID: String, authorName: String, targetAuthorID: String
    ) async throws {
        try await mapped(.networkUnavailable) {
            try await api.send(
                "PUT", ["comments", id],
                json: CommentWrite(
                    roomCode: code, day: day, text: text, authorName: authorName,
                    targetAuthorID: targetAuthorID, createdAt: nil))
        }
    }

    static func deleteComment(id: String) async throws {
        try await mapped(.networkUnavailable) {
            try await api.send("DELETE", ["comments", id])
        }
    }

    private struct ReactionBody: Decodable {
        let day: Int
        let emoji: String
        let authorID: String
        let authorName: String
        let targetAuthorID: String
        let createdAt: Int64
    }

    struct CommentBody: Decodable {
        let id: String
        let roomCode: String
        let day: Int?
        let text: String
        let authorID: String
        let authorName: String
        let targetAuthorID: String?
        let createdAt: Int64
    }

    static func fetchInteractions(code: String) async throws -> (reactions: [RemoteReaction], comments: [RemoteComment])
    {
        struct Body: Decodable {
            let reactions: [ReactionBody]
            let comments: [CommentBody]
        }
        let body = try await mapped(.networkUnavailable) {
            try await api.get(Body.self, ["rooms", code, "interactions"])
        }
        return (
            body.reactions.map {
                RemoteReaction(
                    day: $0.day, emoji: $0.emoji, authorID: $0.authorID,
                    authorName: $0.authorName, targetAuthorID: $0.targetAuthorID,
                    createdAt: Date(apiMillis: $0.createdAt))
            },
            body.comments.map {
                RemoteComment(
                    id: $0.id, day: $0.day ?? 0, text: $0.text, authorID: $0.authorID,
                    authorName: $0.authorName, targetAuthorID: $0.targetAuthorID ?? "",
                    createdAt: Date(apiMillis: $0.createdAt))
            }
        )
    }
}
