import Foundation

extension RoomAPIClient {
    static func memberRecordName(code: String, authorID: String) -> String {
        "\(code)_\(authorID)"
    }

    private struct MemberWrite: Encodable {
        var displayName: String? = nil
        var joinedAt: Int64? = nil
        var avatarKey: String? = nil
        var moodKind: String? = nil
        var moodDay: Int64? = nil
        var roomTitle: String? = nil
        var roomTitleAt: Int64? = nil
    }

    private static func writeMember(code: String, _ write: MemberWrite) async throws {
        try await mapped(.networkUnavailable) {
            try await api.send("PUT", ["rooms", code, "members", "me"], json: write)
        }
    }

    static func saveMember(
        code: String, authorID: String, displayName: String, joinedAt: Date
    ) async throws {
        try await writeMember(
            code: code,
            MemberWrite(
                displayName: displayName.isEmpty ? nil : displayName, joinedAt: joinedAt.apiMillis))
        Log.sync.info("room: saved member code=\(String(describing: code))")
    }

    struct MemberProfileWrite: Equatable {
        let code: String
        let authorID: String
        let displayName: String
        let avatarURL: URL?
        let moodKind: String?
        let moodDay: Date?
    }

    struct RemoteMember: Equatable, Sendable {
        let userID: String
        let displayName: String
        let avatarURL: URL?
        let moodKind: String?
        let moodDay: Date?
        var roomTitle: String? = nil
        var roomTitleAt: Date? = nil
    }

    struct MembersPage: Equatable, Sendable {
        let members: [RemoteMember]
        var deletedMemberIDs: [String] = []
        var serverTime: Int64? = nil
        var isIncremental: Bool = false
    }

    static func saveMemberProfile(_ write: MemberProfileWrite) async throws {
        var body = MemberWrite(displayName: write.displayName.isEmpty ? nil : write.displayName)
        if let avatarURL = write.avatarURL {
            body.avatarKey = try await mapped(.networkUnavailable) {
                try await api.upload(avatarURL, contentType: "image/png")
            }
        }
        if let mood = write.moodKind, let day = write.moodDay {
            body.moodKind = mood
            body.moodDay = day.apiMillis
        }
        try await writeMember(code: write.code, body)
        Log.sync.info("room: saved member profile code=\(String(describing: write.code))")
    }

    static func saveRoomTitle(
        code: String, authorID: String, displayName: String, title: String, at: Date
    ) async throws {
        try await writeMember(
            code: code,
            MemberWrite(
                displayName: displayName.isEmpty ? nil : displayName,
                roomTitle: title, roomTitleAt: at.apiMillis))
        Log.sync.info("room: saved room title code=\(String(describing: code))")
    }

    private struct MemberBody: Decodable {
        let userID: String
        let displayName: String
        let avatarKey: String?
        let moodKind: String?
        let moodDay: Int64?
        let roomTitle: String?
        let roomTitleAt: Int64?
    }

    static func fetchMembers(code: String, into cacheDir: URL) async throws -> [RemoteMember] {
        try await fetchMembersPage(code: code, since: nil, into: cacheDir).members
    }

    static func fetchMembersPage(
        code: String, since: Int64?, into cacheDir: URL
    ) async throws -> MembersPage {
        try Task.checkCancellation()
        struct Body: Decodable {
            let members: [MemberBody]
            let deletedMemberIDs: [String]?
            let serverTime: Int64?
        }
        let query = since.map { [URLQueryItem(name: "since", value: String($0))] } ?? []
        let body = try await mapped(.networkUnavailable) {
            try await api.get(Body.self, ["rooms", code, "members"], query: query)
        }
        let members = body.members
        try Task.checkCancellation()
        let fm = FileManager.default
        try? fm.createDirectory(at: cacheDir, withIntermediateDirectories: true)
        // Avatars download in parallel; one slow avatar used to hold up the whole room.
        let avatars = await withTaskGroup(of: (String, URL?).self) { group in
            for m in members {
                guard let key = m.avatarKey else { continue }
                group.addTask {
                    let dst = cacheDir.appendingPathComponent(memberAvatarFileName(userID: m.userID))
                    let marker = dst.appendingPathExtension("key")
                    let fm = FileManager.default
                    if (try? String(contentsOf: marker, encoding: .utf8)) == key, fm.fileExists(atPath: dst.path) {
                        return (m.userID, dst)
                    }
                    guard (try? await api.download(key: key, to: dst)) != nil else { return (m.userID, nil) }
                    try? key.write(to: marker, atomically: true, encoding: .utf8)
                    return (m.userID, dst)
                }
            }
            var result: [String: URL] = [:]
            for await (id, url) in group { if let url { result[id] = url } }
            return result
        }
        let out = members.map { m in
            RemoteMember(
                userID: m.userID,
                displayName: m.displayName,
                avatarURL: avatars[m.userID],
                moodKind: m.moodKind,
                moodDay: m.moodDay.map(Date.init(apiMillis:)),
                roomTitle: m.roomTitle,
                roomTitleAt: m.roomTitleAt.map(Date.init(apiMillis:)))
        }
        return MembersPage(
            members: out,
            deletedMemberIDs: body.deletedMemberIDs ?? [],
            serverTime: body.serverTime,
            isIncremental: since != nil)
    }

    static func memberAvatarFileName(userID: String) -> String {
        let safe = userID.map { $0.isLetter || $0.isNumber ? String($0) : "_" }.joined()
        return "avatar_\(safe).png"
    }
}
